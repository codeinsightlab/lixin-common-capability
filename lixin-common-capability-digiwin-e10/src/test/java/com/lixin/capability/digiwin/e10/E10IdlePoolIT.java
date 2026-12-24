package com.lixin.capability.digiwin.e10;

import com.lixin.capability.digiwin.e10.gateway.mo.MoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.sun.net.httpserver.HttpServer;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit local test of the actual Apache 30-second eviction timer. No ERP configuration. */
class E10IdlePoolIT {
    static Object field(Object object, String name) throws Exception {
        Field f = object.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(object);
    }

    static PoolingHttpClientConnectionManager pool(E10GatewayRegistry registry) throws Exception {
        return (PoolingHttpClientConnectionManager) field(field(field(registry, "client"), "http"), "connManager");
    }

    static E10OapiClient.Builder config(HttpServer server) {
        return E10OapiClient.builder().endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture"));
    }

    @Test void unattendedPoolReleasesExpiredAndIdleConnections() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] body = "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"rows\":[]}}}".getBytes(StandardCharsets.UTF_8);
        server.createContext("/", ex -> {
            try {
                while (ex.getRequestBody().read() != -1) { }
                if (ex.getRequestURI().getPath().equals("/expired"))
                    ex.getResponseHeaders().set("Keep-Alive", "timeout=1");
                ex.sendResponseHeaders(200, body.length);
                ex.getResponseBody().write(body);
            } finally { ex.close(); }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try (E10GatewayRegistry expired = config(server).endpoint(base + "/expired").buildRegistry();
             E10GatewayRegistry idle = config(server).buildRegistry()) {
            long start = System.nanoTime();
            for (E10GatewayRegistry r : new E10GatewayRegistry[]{expired, idle}) {
                r.get(MoGateway.class).query(E10QueryRequest.builder().build());
                assertEquals(1, pool(r).getTotalStats().getAvailable());
            }
            waitUntilEmpty(pool(expired), start, 40);
            waitUntilEmpty(pool(idle), start, 75);
        } finally { server.stop(0); }
    }

    private static void waitUntilEmpty(PoolingHttpClientConnectionManager pool, long start, int limit) throws Exception {
        while (pool.getTotalStats().getAvailable() > 0 && System.nanoTime() - start < TimeUnit.SECONDS.toNanos(limit))
            Thread.sleep(200);
        assertEquals(0, pool.getTotalStats().getAvailable());
        System.out.println("E10_POOL_EMPTY elapsedMs=" + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    }
}
