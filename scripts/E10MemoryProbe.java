import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.*;
import com.lixin.capability.digiwin.e10.*;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.lang.instrument.Instrumentation;
import java.lang.management.*;
import java.lang.reflect.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Supplier;

/** Java 8 standalone, synthetic loopback only. No dependency or agent in the production JAR. */
public final class E10MemoryProbe {
    private static Instrumentation agent;
    public static void premain(String args, Instrumentation inst) { agent = inst; }
    private static volatile byte[] body;
    private static final Set<Integer> ports = ConcurrentHashMap.newKeySet();
    private static final com.sun.management.ThreadMXBean threads =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
    private static long heap() { return memory.getHeapMemoryUsage().getUsed(); }
    private static long gc(boolean time) {
        long value = 0;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans())
            value += time ? b.getCollectionTime() : b.getCollectionCount();
        return value;
    }

    // Reachable graph including shared values, not exclusive retained heap. Count each identity once.
    private static long graph(Object root) throws Exception {
        IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
        Map<Class<?>, List<Field>> fields = new HashMap<>();
        Deque<Object> todo = new ArrayDeque<>();
        todo.push(root);
        long size = 0;
        while (!todo.isEmpty()) {
            Object o = todo.pop();
            if (seen.put(o, true) != null || o instanceof Class || o instanceof Enum) continue;
            size += agent.getObjectSize(o);
            Class<?> type = o.getClass();
            if (type.isArray()) {
                if (!type.getComponentType().isPrimitive())
                    for (Object v : (Object[]) o) if (v != null) todo.push(v);
            } else {
                if (!fields.containsKey(type)) {
                    List<Field> all = new ArrayList<>();
                    for (Class<?> c = type; c != null; c = c.getSuperclass())
                        for (Field f : c.getDeclaredFields())
                            if (!Modifier.isStatic(f.getModifiers()) && !f.getType().isPrimitive()) {
                                f.setAccessible(true);
                                all.add(f);
                            }
                    fields.put(type, all);
                }
                for (Field f : fields.get(type)) {
                    Object v = f.get(o);
                    if (v != null) todo.push(v);
                }
            }
        }
        return size;
    }

    private static byte[] sample(int count, boolean large) throws IOException {
        ObjectMapper json = new ObjectMapper();
        ObjectNode root = json.createObjectNode(), std = root.putObject("std_data");
        std.putObject("execution").put("code", "0");
        ArrayNode rows = std.putObject("parameter").put("cnt", count).putArray("rows");
        String pad = large ? String.join("", Collections.nCopies(217, "z")) : "x";
        for (int i = 0; i < count; i++) {
            ObjectNode row = rows.addObject().put("doc_no", "MO" + i).put("plan_qty", i);
            for (int k = 0; k < 18; k++) row.put("f" + k, pad + i);
        }
        byte[] b = json.writeValueAsBytes(root);
        if (b.length > 4194304 || large && b.length < 4000000) throw new AssertionError(b.length);
        return b;
    }

    private static void batch(ExecutorService pool, Supplier<?> call, int n, int rounds, long graph,
                              boolean report) throws Exception {
        CountDownLatch ready = new CountDownLatch(n), start = new CountDownLatch(1);
        AtomicLong allocated = new AtomicLong();
        long[] delays = new long[n * rounds];
        List<Future<?>> jobs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int index = i;
            jobs.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                long id = Thread.currentThread().getId(), before = threads.getThreadAllocatedBytes(id);
                for (int r = 0; r < rounds; r++) {
                    long t = System.nanoTime();
                    call.get();
                    delays[index * rounds + r] = System.nanoTime() - t;
                }
                allocated.addAndGet(threads.getThreadAllocatedBytes(id) - before);
                return null;
            }));
        }
        ready.await();
        if (report) System.gc();
        long base = heap(), g = gc(false), ms = gc(true);
        AtomicLong peak = new AtomicLong(base);
        ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor();
        try {
            sampler.scheduleAtFixedRate(() -> peak.accumulateAndGet(heap(), Math::max), 0, 1, TimeUnit.MILLISECONDS);
            long t = System.nanoTime();
            start.countDown();
            for (Future<?> f : jobs) f.get(90, TimeUnit.SECONDS);
            long elapsed = System.nanoTime() - t;
            long max = Math.max(heap(), peak.get()), cycles = gc(false)-g, pause = gc(true)-ms;
            if (report) {
                Arrays.sort(delays);
                int total = delays.length;
                System.out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d,%d,%d,%.2f,%.2f,%.2f%n",
                    body.length,n,total,allocated.get()/total,graph,base,max,cycles,pause,
                    delays[(total-1)/2]/1e6,delays[(int)Math.ceil(total*.95)-1]/1e6,total*1e9/elapsed);
            }
        } finally { sampler.shutdownNow(); }
    }

    private static Supplier<?> query(OapiMoGateway gateway, int count) {
        E10QueryRequest request = E10QueryRequest.builder().pageSize(count).getCount(true).build();
        return () -> {
            E10QueryBusinessResponse<MoQueryRow> r = gateway.mo().query(request);
            if (r.getRows().size() != count || r.getCnt().intValue() != count ||
                !"MO0".equals(r.getRows().get(0).getDocNo())) throw new AssertionError();
            return r;
        };
    }

    private static void checkpoint(String phase) {
        System.gc();
        System.err.println(phase+" heap_B="+heap());
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 64);
        ExecutorService workers = Executors.newFixedThreadPool(20), mock = Executors.newFixedThreadPool(20);
        server.setExecutor(mock);
        server.createContext("/", exchange -> {
            try {
                ports.add(exchange.getRemoteAddress().getPort());
                byte[] buffer = new byte[2048];
                while (exchange.getRequestBody().read(buffer) != -1) { }
                byte[] bytes = body;
                exchange.sendResponseHeaders(200, bytes.length);
                // Bound JDK HttpServer worker write buffers independently of page size.
                for (int off = 0; off < bytes.length; off += 8192)
                    exchange.getResponseBody().write(bytes, off, Math.min(8192, bytes.length - off));
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder().endpoint("http://127.0.0.1:"+server.getAddress().getPort()+"/")
                .host(new E10Host("5.7","probe","+8","127.0.0.1","","zh_CN","probe"))
                .service(new E10Service("probe","127.0.0.1","probe")).build()) {
            OapiMoGateway gateway = new OapiMoGateway(client);
            System.out.println("bytes,concurrency,calls,alloc_B,graph_B,base_B,peak_B,gcs,gc_ms,p50_ms,p95_ms,rps");
            if (args.length == 1 && "steady".equals(args[0])) {
                for (int count : new int[]{20,100}) {
                    body = sample(count,false);
                    Supplier<?> call = query(gateway,count);
                    long size = graph(call.get());
                    batch(workers,call,20,100,size,false);
                    batch(workers,call,20,250,size,true);
                }
                return;
            }
            for (int scale : new int[]{20,100,1000,4000}) {
                int count = Math.min(scale,1000);
                body = sample(count,scale==4000);
                Supplier<?> call = query(gateway,count);
                long size = graph(call.get());
                for (int n : new int[]{1,5,10,20}) {
                    batch(workers,call,n,scale==4000 ? 1 : 3,size,false);
                    batch(workers,call,n,scale==4000 ? 3 : 12,size,true);
                }
            }
            body = sample(100,false);
            ports.clear();
            Supplier<?> call = query(gateway,100);
            for (int i = 1; i <= 6; i++) {
                batch(workers,call,10,50,0,false);
                System.gc();
                System.err.println("sustained="+(500*i)+" heap_B="+heap()+" ports="+ports.size());
            }
        } finally {
            checkpoint("client_closed");
            workers.shutdownNow();
            if (!workers.awaitTermination(10,TimeUnit.SECONDS)) throw new AssertionError("workers");
            checkpoint("workers_stopped");
            server.stop(0);
            mock.shutdownNow();
            if (!workers.awaitTermination(10,TimeUnit.SECONDS) || !mock.awaitTermination(10,TimeUnit.SECONDS))
                throw new AssertionError("executor still active");
        }
        Thread.sleep(100);
        checkpoint("mock_stopped");
        long live = Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().equals("e10-oapi-deadline")).count();
        System.err.println("live_deadline_threads="+live);
        if (live != 0) throw new AssertionError();
    }
}
