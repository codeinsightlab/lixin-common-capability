package com.lixin.capability.digiwin.e10;

import com.lixin.capability.digiwin.e10.example.E10Configuration;
import com.lixin.capability.digiwin.e10.example.WarehouseService;
import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.gateway.po.PurchaseArrivalGateway;
import com.lixin.capability.digiwin.e10.request.po.PurchaseArrivalConfirmRequest;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocCreateRequest;
import com.lixin.capability.digiwin.e10.gateway.im.TransactionDocGateway;
import com.sun.net.httpserver.HttpServer;
import org.apache.http.HttpHost;
import org.apache.http.conn.routing.HttpRoute;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.lixin.capability.digiwin.e10.E10IdlePoolIT.*;
import static com.lixin.capability.digiwin.e10.E10GatewayRegistryTest.assertClosed;
import static org.junit.jupiter.api.Assertions.*;

class E10RegistryLifecycleTest {
    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private final Set<Integer> ports = ConcurrentHashMap.newKeySet();
    private final CountDownLatch received = new CountDownLatch(1), resume = new CountDownLatch(1);
    private Set<Thread> existing;

    @BeforeEach void start() throws Exception {
        existing = background();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            try {
                String service = ex.getRequestHeaders().getFirst("digi-service");
                while (ex.getRequestBody().read() != -1) { }
                ports.add(ex.getRemoteAddress().getPort());
                int n = calls.incrementAndGet();
                if (service.contains("transaction.doc.data.create")) {
                    received.countDown();
                    resume.await(8, TimeUnit.SECONDS);
                    return;
                }
                String parameter = service.contains("purchase.arrival.data.approve")
                        ? "{\"result\":{\"success\":[{\"doc_no\":\"fixture\"}]}}" : "{\"rows\":[]}";
                byte[] body = ("{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":" + parameter + "}}")
                        .getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(n % 50 == 0 ? 503 : 200, body.length);
                ex.getResponseBody().write(body);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            } finally { ex.close(); }
        });
        server.start();
    }

    private static Set<Thread> background() {
        Set<Thread> threads = new HashSet<>();
        for (Thread t : Thread.getAllStackTraces().keySet())
            if (t.getName().equals("Connection evictor") || t.getName().equals("e10-oapi-deadline")) threads.add(t);
        return threads;
    }

    @AfterEach void stop() throws Exception {
        resume.countDown();
        server.stop(0);
        Set<Thread> added = background();
        added.removeAll(existing);
        for (Thread thread : added) {
            thread.join(2000);
            assertFalse(thread.isAlive(), thread.getName());
        }
    }

    private static void released(PoolingHttpClientConnectionManager pool, ScheduledThreadPoolExecutor deadlines)
            throws Exception {
        assertTrue(deadlines.awaitTermination(2, TimeUnit.SECONDS));
        assertEquals(0, pool.getTotalStats().getLeased());
        assertEquals(0, pool.getTotalStats().getAvailable());
        assertThrows(IllegalStateException.class, () ->
                pool.requestConnection(new HttpRoute(new HttpHost("127.0.0.1")), null).get(1, TimeUnit.SECONDS));
    }

    @Test void repeatedRequestsAndFailuresReleaseTheOnlyPoolSlot() throws Exception {
        E10GatewayRegistry registry = config(server).maxConnections(1).buildRegistry();
        PoolingHttpClientConnectionManager pool = pool(registry);
        Object client = field(registry, "client");
        ScheduledThreadPoolExecutor deadlines = (ScheduledThreadPoolExecutor) field(client, "deadlines");
        E10QueryRequest request = E10QueryRequest.builder().build();
        MoGateway mo;
        try (E10GatewayRegistry owner = registry) {
            mo = owner.get(MoGateway.class);
            assertEquals(0, calls.get());
            for (int i = 1; i <= 1000; i++) {
                assertSame(mo, owner.get(MoGateway.class));
                if (i % 50 == 0) {
                    E10Exception e = assertThrows(E10Exception.class, () -> mo.query(request));
                    assertEquals(E10Exception.Reason.HTTP_STATUS, e.getReason());
                } else if (i % 2 == 0) {
                    assertEquals(200, owner.execute("fixture", request.toParameterNode()).getHttpStatus());
                } else assertTrue(mo.query(request).getRows().isEmpty());
                assertSame(client, field(owner, "client"));
                assertSame(pool, pool(owner));
                assertEquals(0, pool.getTotalStats().getLeased());
                assertEquals(0, pool.getTotalStats().getPending());
            }
            assertEquals(1, ((Map<?, ?>) field(owner, "cache")).size());
            assertTrue(((Set<?>) field(client, "active")).isEmpty());
            assertTrue(deadlines.getQueue().isEmpty());
            assertTrue(ports.size() < 50);
            System.out.println("E10_REUSE requests=" + calls.get() + " ports=" + ports.size() + " leased=0 pending=0");
        }
        released(pool, deadlines);
        assertClosed(() -> mo.query(request));
        assertEquals(1000, calls.get());
    }

    @Test void closeAbortsInFlightExchangeWithUnknownOutcomeAndNoReplay() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try (E10GatewayRegistry registry = config(server).buildRegistry()) {
            TransactionDocGateway gateway = registry.get(TransactionDocGateway.class);
            Future<?> task = worker.submit(() -> gateway.create(new TransactionDocCreateRequest()));
            assertTrue(received.await(3, TimeUnit.SECONDS));
            registry.close();
            ExecutionException failure = assertThrows(ExecutionException.class, () -> task.get(3, TimeUnit.SECONDS));
            E10Exception cause = (E10Exception) failure.getCause();
            assertEquals(E10Exception.Outcome.UNKNOWN, cause.getOutcome());
            assertTrue(cause.getReason() == E10Exception.Reason.CONNECTION || cause.getReason() == E10Exception.Reason.CLOSED);
            assertEquals("e10.oapi.transaction.doc.data.create", cause.getServiceName());
            assertClosed(() -> gateway.create(new TransactionDocCreateRequest()));
            assertEquals(1, calls.get());
        } finally { resume.countDown(); worker.shutdownNow(); }
    }

    static class SecondService {
        final E10GatewayRegistry registry;
        SecondService(E10GatewayRegistry registry) { this.registry = registry; }
    }

    @Test void isolatedSpringContextOwnsOneRegistryAndReleasesIt() throws Exception {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        Map<String, Object> props = new HashMap<>();
        props.put("lixin.e10.endpoint", "http://127.0.0.1:" + server.getAddress().getPort() + "/");
        for (String name : Arrays.asList("host.ver","host.prod","host.ip","host.id","host.lang","host.acct",
                "service.prod","service.ip","service.id")) props.put("lixin.e10." + name, "fixture");
        props.put("lixin.e10.host.timezone", "+8");
        ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("fixture", props));
        E10GatewayRegistry registry;
        PurchaseArrivalGateway held;
        PoolingHttpClientConnectionManager pool;
        ScheduledThreadPoolExecutor deadlines;
        try {
            ctx.register(E10Configuration.class, WarehouseService.class, SecondService.class);
            ctx.refresh();
            registry = ctx.getBean(E10GatewayRegistry.class);
            WarehouseService service = ctx.getBean(WarehouseService.class);
            assertSame(registry, field(service, "registry"));
            assertSame(registry, ctx.getBean(SecondService.class).registry);
            pool = pool(registry);
            deadlines = (ScheduledThreadPoolExecutor) field(field(registry,"client"),"deadlines");
            assertEquals(0, calls.get());
            held = registry.get(PurchaseArrivalGateway.class);
            assertEquals("fixture", service.confirmArrival(new PurchaseArrivalConfirmRequest())
                    .get(0).getDocNo());
            assertSame(held, ctx.getBean(SecondService.class).registry.get(PurchaseArrivalGateway.class));
            assertEquals(1, pool.getTotalStats().getAvailable());
            Set<Thread> active = background();
            active.removeAll(existing);
            assertTrue(active.stream().anyMatch(t -> t.getName().equals("Connection evictor")));
            assertTrue(active.stream().anyMatch(t -> t.getName().equals("e10-oapi-deadline")));
        } finally { ctx.close(); }
        released(pool, deadlines);
        assertClosed(() -> registry.get(PurchaseArrivalGateway.class));
        assertClosed(() -> held.confirm(new PurchaseArrivalConfirmRequest()));
        assertEquals(1, calls.get());
    }

    @Test void invalidConfigurationCreatesNoBackgroundResources() {
        assertEquals(E10Exception.Reason.CONFIGURATION, assertThrows(E10Exception.class,
                () -> config(server).maxConnections(0).buildRegistry()).getReason());
        assertEquals(0, calls.get());
        Set<Thread> active = background();
        active.removeAll(existing);
        assertTrue(active.isEmpty());
    }
}
