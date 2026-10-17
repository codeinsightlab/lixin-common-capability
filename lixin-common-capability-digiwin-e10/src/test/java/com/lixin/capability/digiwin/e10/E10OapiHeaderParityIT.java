package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Explicit opt-in with supplied identity. Sends ONLY to loopback; logs no header values/digests. */
@EnabledIfEnvironmentVariable(named = "E10_IT_ENABLED", matches = "true")
class E10OapiHeaderParityIT {
    @ParameterizedTest
    @ValueSource(strings = {"e10.oapi.picking.return.list.data.query.get", "e10.oapi.item.list.data.query.get"})
    void capturesExactGeneratedHeaderStringsAndVerifiesMd5(String serviceName) throws Exception {
        Map<String, String> env = System.getenv();
        ObjectMapper json = new ObjectMapper();
        AtomicReference<Map<String, String>> captured = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/header-check", exchange -> {
            try {
                Map<String, String> values = new HashMap<>();
                for (String key : new String[]{"Content-Type", "digi-type", "digi-data-exchange-protocol",
                        "digi-host", "digi-service", "digi-key"}) {
                    values.put(key, exchange.getRequestHeaders().getFirst(key));
                }
                captured.set(values);
                json.readTree(exchange.getRequestBody());
                byte[] bytes = "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"rows\":[]}}}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        Clock clock = Clock.fixed(Instant.now(), ZoneOffset.UTC);
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/header-check")
                .host(new E10Host(value(env, "HOST_VER"), value(env, "HOST_PROD"), value(env, "HOST_TIMEZONE"),
                        value(env, "HOST_IP"), value(env, "HOST_ID"), value(env, "HOST_LANG"), value(env, "HOST_ACCT")))
                .service(new E10Service(value(env, "SERVICE_PROD"), value(env, "SERVICE_IP"), value(env, "SERVICE_ID")))
                .clock(clock).maxConnections(1).requestTimeoutMillis(3000).build()) {
            client.execute(serviceName, E10OapiLiveReadIT.candidateParameter());
            Map<String, String> headers = captured.get();
            assertTrue(headers != null, "Headers were not captured");
            ObjectNode host = json.createObjectNode();
            for (String field : new String[]{"ver", "prod", "timezone", "ip", "id", "lang", "acct"})
                host.put(field, value(env, "HOST_" + field.toUpperCase(Locale.ROOT)));
            String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS").format(
                    LocalDateTime.ofInstant(clock.instant(), ZoneOffset.of(value(env, "HOST_TIMEZONE"))));
            host.put("timestamp", timestamp);
            ObjectNode service = json.createObjectNode();
            service.put("prod", value(env, "SERVICE_PROD")).put("ip", value(env, "SERVICE_IP"))
                    .put("name", serviceName).put("id", value(env, "SERVICE_ID"));
            // Boolean assertions deliberately avoid JUnit displaying expected/actual identity strings.
            assertTrue(host.equals(json.readTree(headers.get("digi-host"))), "Host field mismatch");
            assertTrue(service.equals(json.readTree(headers.get("digi-service"))), "Service field mismatch");
            assertTrue(json.writeValueAsString(host).equals(headers.get("digi-host")), "Host raw string mismatch");
            assertTrue(json.writeValueAsString(service).equals(headers.get("digi-service")), "Service raw string mismatch");
            StringBuilder digest = new StringBuilder();
            byte[] bytes = MessageDigest.getInstance("MD5").digest(
                    (headers.get("digi-host") + headers.get("digi-service")).getBytes(StandardCharsets.UTF_8));
            for (byte b : bytes) digest.append(String.format(Locale.ROOT, "%02X", b & 255));
            assertTrue(digest.toString().equals(headers.get("digi-key")), "Actual wire MD5 mismatch");
            assertTrue("application/json".equals(headers.get("Content-Type")), "Content type mismatch");
            assertTrue("sync".equals(headers.get("digi-type")), "Type mismatch");
            assertTrue("1.0".equals(headers.get("digi-data-exchange-protocol")), "Protocol mismatch");
            assertTrue(timestamp.matches("[0-9]{17}"), "Timestamp format mismatch");
            System.out.println("E10_HEADER_PARITY target=LOOPBACK service=" + serviceName
                    + " hostFieldsMatch=true serviceFieldsMatch=true rawJsonMatches=true"
                    + " md5OfActualHeaderBytesMatches=true timestamp17Digits=true");
        } finally { server.stop(0); }
    }

    private static String value(Map<String, String> env, String suffix) {
        String value = env.get("E10_IT_" + suffix);
        assertTrue(value != null, "Missing header parity configuration");
        return value;
    }
}
