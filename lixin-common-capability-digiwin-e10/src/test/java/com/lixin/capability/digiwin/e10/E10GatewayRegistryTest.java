package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.gateway.po.PurchaseArrivalGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static com.lixin.capability.digiwin.e10.E10IdlePoolIT.*;
import static org.junit.jupiter.api.Assertions.*;

class E10GatewayRegistryTest {
    // Count completed factory calls at the real computeIfAbsent boundary, not just retained entries.
    private static final class Counts extends ConcurrentHashMap<Class<?>, E10Gateway> {
        final AtomicInteger created = new AtomicInteger();
        boolean failOnce;
        @Override public E10Gateway computeIfAbsent(Class<?> key, Function<? super Class<?>, ? extends E10Gateway> fn) {
            return super.computeIfAbsent(key, k -> {
                if (failOnce) {
                    failOnce = false;
                    throw new IllegalStateException("fixture construction failure");
                }
                E10Gateway gateway = fn.apply(k);
                created.incrementAndGet();
                return gateway;
            });
        }
    }

    private static Counts observe(E10GatewayRegistry registry) throws Exception {
        Field f = E10GatewayRegistry.class.getDeclaredField("cache");
        f.setAccessible(true);
        assertTrue(((Map<?, ?>) f.get(registry)).isEmpty());
        Counts counts = new Counts();
        f.set(registry, counts);
        return counts;
    }

    private static E10GatewayRegistry open() {
        return E10OapiClient.builder().endpoint("http://127.0.0.1:1/no-http")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).buildRegistry();
    }

    @Test void validationAndFailedConstructionLeaveNoEntries() throws Exception {
        assertEquals(E10Exception.Reason.CONFIGURATION, assertThrows(E10Exception.class,
                () -> E10OapiClient.builder().endpoint("invalid").buildRegistry()).getReason());
        try (E10GatewayRegistry registry = open()) {
            Counts counts = observe(registry);
            for (Class<?> invalid : new Class<?>[]{null, String.class, E10Gateway.class, E10OapiClient.class}) {
                E10Exception e = assertThrows(E10Exception.class, () -> registry.get(invalid));
                assertEquals(E10Exception.Reason.INVALID_REQUEST, e.getReason());
                assertEquals(E10Exception.Outcome.NOT_SENT, e.getOutcome());
            }
            counts.failOnce = true;
            assertThrows(IllegalStateException.class, () -> registry.get(MoGateway.class));
            assertTrue(counts.isEmpty());
            OapiMoGateway group = registry.get(OapiMoGateway.class);
            assertEquals(1, counts.created.get());
            assertSame(group.mo(), registry.get(MoGateway.class));
            assertEquals(2, counts.created.get());
        }
    }

    @Test void allCatalogClassesHaveOneClientOnePoolAndNoInstancePayload() throws Exception {
        try (E10GatewayRegistry registry = open()) {
            Counts counts = observe(registry);
            Set<Class<?>> types = new LinkedHashSet<>();
            JsonNode index = new ObjectMapper().readTree(E10GatewayCatalogTest.root()
                    .resolve("docs/contracts/digiwin-e10/index.json").toFile());
            for (JsonNode group : index.path("groups")) {
                Class<?> root = E10GatewayCatalogTest.gatewayClass(group.get("group").asText());
                types.add(root);
                for (Method accessor : root.getDeclaredMethods()) types.add(accessor.getReturnType());
            }
            assertEquals(229, types.size());
            Field clientField = E10Gateway.class.getDeclaredField("client");
            clientField.setAccessible(true);
            for (Field f : E10Gateway.class.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) {
                assertTrue(Modifier.isFinal(f.getModifiers()));
                assertTrue(f.getType() == String.class || f.getType() == E10OapiClient.class);
            }
            Set<Object> clients = Collections.newSetFromMap(new IdentityHashMap<>());
            Set<Object> pools = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Class<?> type : types) {
                for (Field f : type.getDeclaredFields()) assertTrue(Modifier.isStatic(f.getModifiers()));
                Object client = clientField.get(registry.get(type));
                clients.add(client);
                pools.add(field(field(client, "http"), "connManager"));
            }
            assertEquals(229, counts.size());
            assertEquals(229, counts.created.get());
            for (int i = 0; i < 100; i++) for (Class<?> type : types) assertSame(counts.get(type), registry.get(type));
            assertEquals(229, counts.created.get());
            assertEquals(229, counts.size());
            assertEquals(1, clients.size());
            assertEquals(1, pools.size());
            assertTrue(clients.contains(field(registry,"client")));
            PoolingHttpClientConnectionManager pool = pool(registry);
            assertEquals(20, pool.getMaxTotal());
            assertEquals(20, pool.getDefaultMaxPerRoute());
            System.out.printf("E10_REGISTRY classes=%d created=%d cached=%d clients=%d pools=%d%n",
                    types.size(), counts.created.get(), counts.size(), clients.size(), pools.size());
        }
    }

    @Test void concurrentAcquisitionConstructsEachGatewayOnce() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(16);
        try (E10GatewayRegistry registry = open()) {
            Counts counts = observe(registry);
            CyclicBarrier start = new CyclicBarrier(16);
            List<Future<MoGateway>> results = new ArrayList<>();
            for (int n = 0; n < 16; n++) {
                final int worker = n;
                results.add(executor.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    if (worker % 2 == 0) registry.get(PurchaseArrivalGateway.class);
                    MoGateway mo = registry.get(MoGateway.class);
                    for (int i = 0; i < 1000; i++) {
                        assertSame(mo, registry.get(OapiMoGateway.class).mo());
                        assertSame(mo, registry.get(MoGateway.class));
                    }
                    return mo;
                }));
            }
            MoGateway first = results.get(0).get(10, TimeUnit.SECONDS);
            for (Future<MoGateway> result : results) assertSame(first, result.get(10, TimeUnit.SECONDS));
            assertEquals(3, counts.created.get());
            assertEquals(3, counts.size());
        } finally { executor.shutdownNow(); }
    }

    @Test void concurrentCloseAndGetCannotRepopulateCache() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(12);
        try (E10GatewayRegistry registry = open()) {
            Counts counts = observe(registry);
            MoGateway held = registry.get(MoGateway.class);
            CyclicBarrier start = new CyclicBarrier(12);
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                final boolean closing = i % 3 == 0;
                results.add(executor.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    if (closing) registry.close();
                    else {
                        try { registry.get(PurchaseArrivalGateway.class); }
                        catch (E10Exception e) { assertEquals(E10Exception.Reason.CLOSED, e.getReason()); }
                    }
                    return null;
                }));
            }
            for (Future<?> f : results) f.get(10, TimeUnit.SECONDS);
            int created = counts.created.get();
            assertTrue(created == 1 || created == 2);
            assertNull(field(registry, "client"));
            for (int i = 0; i < 100; i++) assertClosed(() -> registry.get(MoGateway.class));
            assertClosed(() -> held.query(E10QueryRequest.builder().build()));
            assertClosed(() -> registry.execute("fixture", new ObjectMapper().createObjectNode()));
            assertEquals(created, counts.created.get());
            assertTrue(counts.isEmpty());
        } finally { executor.shutdownNow(); }
    }

    static void assertClosed(org.junit.jupiter.api.function.Executable call) {
        E10Exception e = assertThrows(E10Exception.class, call);
        assertEquals(E10Exception.Reason.CLOSED, e.getReason());
        assertEquals(E10Exception.Outcome.NOT_SENT, e.getOutcome());
    }
}
