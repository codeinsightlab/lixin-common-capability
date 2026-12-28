package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static com.lixin.capability.digiwin.e10.E10Exception.Outcome.*;
import static com.lixin.capability.digiwin.e10.E10Exception.Reason.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real HTTP on 127.0.0.1 ephemeral ports only. No ERP addresses, credentials or opt-in live paths. */
class E10OapiClientTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String OK = "{\"std_data\":{\"execution\":{\"code\":\"0\",\"sql_code\":\"\","
            + "\"description\":\"执行成功\",\"token_id\":\"fixture-id\"},\"parameter\":{\"rows\":[]}}}";
    private HttpServer server;
    private ExecutorService serverThreads;
    private final List<E10OapiClient> clients = new ArrayList<>();
    private final BlockingQueue<Recorded> requests = new LinkedBlockingQueue<>();
    private volatile Handler reply;
    private String endpoint;

    @BeforeEach void setup() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serverThreads = Executors.newCachedThreadPool();
        server.setExecutor(serverThreads);
        reply = exchange -> send(exchange, 200, OK);
        server.createContext("/", exchange -> {
            try {
                requests.add(new Recorded(exchange));
                reply.handle(exchange);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();
        endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/External?route=fixture";
    }

    @AfterEach void teardown() {
        for (E10OapiClient client : clients) client.close();
        server.stop(0);
        serverThreads.shutdownNow();
    }

    private E10OapiClient.Builder builder(String account) {
        return E10OapiClient.builder().endpoint(endpoint)
                .host(new E10Host("5.7", "fixture-caller", "+8", "caller-label", "", "zh_CN", account))
                .service(new E10Service("E10", "logical.service.identifier", "final-service-id"));
    }
    private E10OapiClient keep(E10OapiClient.Builder builder) {
        E10OapiClient client = builder.build(); clients.add(client); return client;
    }
    private JsonNode parameter() { return JSON.createObjectNode().put("pageNo", 1); }
    private Recorded take() throws InterruptedException {
        Recorded result = requests.poll(3, TimeUnit.SECONDS); assertNotNull(result); return result;
    }
    private E10Exception failed(E10OapiClient client, E10Exception.Reason reason) {
        E10Exception e = assertThrows(E10Exception.class, () -> client.execute("fixture.query", parameter()));
        assertEquals(reason, e.getReason()); return e;
    }

    @Test void postsExactEndpointWithHeaderIdentityAndDigest() throws Exception {
        Clock fixed = Clock.fixed(Instant.parse("2026-10-17T02:30:00.123Z"), ZoneOffset.UTC);
        keep(builder("fixture-account").clock(fixed)).execute("e10.oapi.fixture.query", parameter());
        Recorded r = take();
        assertEquals("POST", r.method);
        assertEquals("/External?route=fixture", r.target);
        assertEquals("application/json", r.headers.getFirst("Content-Type"));
        assertEquals("sync", r.headers.getFirst("digi-type"));
        assertEquals("1.0", r.headers.getFirst("digi-data-exchange-protocol"));
        String h = r.headers.getFirst("digi-host"), s = r.headers.getFirst("digi-service");
        assertEquals(JSON.readTree("{\"ver\":\"5.7\",\"prod\":\"fixture-caller\",\"timezone\":\"+8\","
                + "\"ip\":\"caller-label\",\"id\":\"\",\"lang\":\"zh_CN\",\"acct\":\"fixture-account\","
                + "\"timestamp\":\"20261017103000123\"}"), JSON.readTree(h));
        assertEquals(JSON.readTree("{\"prod\":\"E10\",\"ip\":\"logical.service.identifier\","
                + "\"name\":\"e10.oapi.fixture.query\",\"id\":\"final-service-id\"}"), JSON.readTree(s));
        byte[] md5 = MessageDigest.getInstance("MD5").digest((h + s).getBytes(StandardCharsets.UTF_8));
        StringBuilder expected = new StringBuilder();
        for (byte b : md5) expected.append(String.format("%02X", b & 255));
        assertEquals(expected.toString(), r.headers.getFirst("digi-key"));
        assertNull(r.headers.getFirst("Authorization"));
        assertNull(r.headers.getFirst("X-Request-Id"));
        assertEquals(parameter(), JSON.readTree(r.body).path("std_data").path("parameter"));
    }

    @Test void preservesArraysNumbersNullEmptyStringsChineseAndNames() throws Exception {
        JsonNode input = JSON.readTree("{\"Mixed_Name\":\"中文\\n内容\",\"empty\":\"\",\"nil\":null,"
                + "\"array\":[],\"nested\":[{\"Qty\":12.5,\"active\":true}],\"long\":9223372036854775807}");
        keep(builder("fixture")).execute("fixture", input);
        assertEquals(input, JSON.readTree(take().body).path("std_data").path("parameter"));
        assertTrue(input.has("nil"));
    }

    @Test void acceptsArrayParameterWithoutInferringAnOperation() throws Exception {
        JsonNode array = JSON.readTree("[1,null,\"\",[],{\"x\":\"中文\"}]");
        keep(builder("fixture")).execute("fixture", array);
        assertEquals(array, JSON.readTree(take().body).path("std_data").path("parameter"));
    }

    @Test void escapesNonAsciiHeaderValuesWithoutLosingTheirIdentity() throws Exception {
        E10OapiClient client = keep(builder("测试账号"));
        client.execute("fixture", parameter());
        Recorded r = take();
        String h = r.headers.getFirst("digi-host");
        assertTrue(h.contains("\\u"));
        assertEquals("测试账号", JSON.readTree(h).get("acct").asText());
        String s = r.headers.getFirst("digi-service");
        byte[] digest = MessageDigest.getInstance("MD5").digest((h + s).getBytes(StandardCharsets.UTF_8));
        StringBuilder key = new StringBuilder();
        for (byte b : digest) key.append(String.format("%02X", b & 255));
        assertEquals(key.toString(), r.headers.getFirst("digi-key"));
    }

    @Test void obtainsFreshTimeOnEveryCallAndUsesConfiguredOffset() throws Exception {
        AtomicLong millis = new AtomicLong(Instant.parse("2026-10-17T00:00:00Z").toEpochMilli());
        Clock advancing = new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return Instant.ofEpochMilli(millis.getAndIncrement()); }
        };
        E10OapiClient client = keep(builder("fixture").clock(advancing));
        client.execute("fixture.first", parameter()); client.execute("fixture.second", parameter());
        JsonNode first = JSON.readTree(take().headers.getFirst("digi-host"));
        JsonNode second = JSON.readTree(take().headers.getFirst("digi-host"));
        assertEquals("20261017080000000", first.path("timestamp").asText());
        assertEquals("20261017080000001", second.path("timestamp").asText());
    }

    @Test void isolatesConcurrentClientsServicesAndMutableBuilders() throws Exception {
        E10OapiClient.Builder b = builder("account-a");
        E10OapiClient a = keep(b), other = keep(builder("account-b")
                .endpoint(endpoint.replace("/External?route=fixture", "/CROSS/RESTful")));
        b.host(new E10Host("1", "changed", "+0", "changed", "", "en", "changed"));
        ExecutorService workers = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                final int n = i;
                futures.add(workers.submit(() -> (n % 2 == 0 ? a : other).execute("fixture." + n,
                        JSON.createObjectNode().put("n", n))));
            }
            for (Future<?> future : futures) future.get(10, TimeUnit.SECONDS);
            for (int i = 0; i < 32; i++) {
                Recorded r = take();
                int n = JSON.readTree(r.body).path("std_data").path("parameter").path("n").asInt();
                assertEquals(n % 2 == 0 ? "/External?route=fixture" : "/CROSS/RESTful", r.target);
                assertEquals(n % 2 == 0 ? "account-a" : "account-b",
                        JSON.readTree(r.headers.getFirst("digi-host")).path("acct").asText());
                assertEquals("fixture." + n, JSON.readTree(r.headers.getFirst("digi-service")).path("name").asText());
            }
        } finally { workers.shutdownNow(); }
    }

    @Test void preservesExecutionAndRowsWithoutCountAndReturnsDetachedData() {
        E10Response r = keep(builder("fixture")).execute("fixture", parameter());
        assertTrue(r.isSuccess()); assertEquals(200, r.getHttpStatus());
        assertEquals("0", r.getExecution().getCode()); assertEquals("", r.getExecution().getSqlCode());
        assertEquals("执行成功", r.getExecution().getDescription());
        assertEquals("fixture-id", r.getExecution().getTokenId());
        assertFalse(r.getParameter().has("cnt")); assertTrue(r.getParameter().path("rows").isArray());
        ((ObjectNode) r.getParameter()).put("changed", true);
        assertFalse(r.getParameter().has("changed"));
        assertEquals(OK, r.getRawResponse()); assertNotNull(r.getCorrelationId());
    }

    @ParameterizedTest @ValueSource(strings = {"-1", "7", "unknown"})
    void rejectsEveryNonzeroExecutionCode(String code) {
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"" + code
                + "\"},\"parameter\":{\"opaque\":[null,\"\"]}}}");
        E10Exception e = failed(keep(builder("fixture")), EXECUTION);
        assertEquals(RESPONSE_RECEIVED, e.getOutcome());
        assertEquals(code, e.getResponse().getExecution().getCode());
        assertFalse(e.getResponse().isSuccess());
        assertTrue(e.getResponse().getParameter().path("opaque").isArray());
    }

    @Test void preservesDecimalPrecisionAndUnknownNestedResponseFields() {
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":"
                + "{\"custom\":{\"amount\":123456789.12345678901234567890,\"empty\":\"\",\"nil\":null}}}}");
        JsonNode p = keep(builder("fixture")).execute("fixture", parameter()).getParameter();
        assertEquals(new java.math.BigDecimal("123456789.12345678901234567890"), p.path("custom").path("amount").decimalValue());
        assertTrue(p.path("custom").path("nil").isNull());
        assertEquals("", p.path("custom").path("empty").textValue());
    }

    @Test void rejectsInvalidUtf8WithoutInventingRawText() {
        reply = e -> {
            byte[] invalid = {(byte) 0xC3, (byte) 0x28};
            e.sendResponseHeaders(200, invalid.length);
            e.getResponseBody().write(invalid);
        };
        E10Exception e = failed(keep(builder("fixture")), JSON_PARSE);
        assertNotNull(e.getCause()); assertNull(e.getRawResponse()); assertEquals(200, e.getHttpStatus());
    }

    @Test void emptyBatchErrorsWithSuccessAreAcceptedButMalformedErrorsAreNotIgnored() {
        E10OapiClient client = keep(builder("fixture"));
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"result\":{\"success\":[{}],\"error\":[]}}}}");
        assertTrue(client.execute("fixture", parameter()).isSuccess());
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"result\":{\"error\":{\"message\":\"rejected\"}}}}}");
        assertNotNull(failed(client, PROTOCOL).getRawResponse());
    }

    @Test void retainsUnknownParameterStructuresAndMissingParameter() {
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":[1,\"x\"]}}");
        E10OapiClient client = keep(builder("fixture"));
        assertTrue(client.execute("fixture", parameter()).getParameter().isArray());
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"}}}");
        assertTrue(client.execute("fixture", parameter()).getParameter().isMissingNode());
    }

    @Test void retainsBatchPartialSuccessAndNeverReturnsAllSuccess() {
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"result\":"
                + "{\"success\":[{\"docNo\":\"fixture-doc\"}],\"error\":[{\"message\":\"fixture rejected\",\"data\":[2]}]}}}}");
        E10Exception e = failed(keep(builder("fixture")), RESULT_ERROR);
        assertEquals(E10Response.Status.PARTIAL_SUCCESS, e.getResponse().getStatus());
        assertEquals("fixture-doc", e.getResponse().getParameter().path("result").path("success").get(0).path("docNo").asText());
        assertEquals(1, e.getResponse().getParameter().path("result").path("error").size());
        assertFalse(e.getMessage().contains("fixture rejected"));
    }

    @Test void rejectsBatchErrorsWithoutSuccess() {
        reply = e -> send(e, 200, "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":{\"result\":{\"error\":[{}]}}}}");
        E10Exception e = failed(keep(builder("fixture")), RESULT_ERROR);
        assertEquals(E10Response.Status.RESULT_ERROR, e.getResponse().getStatus());
    }

    @ParameterizedTest @ValueSource(strings = {"{}", "null", "", "{\"std_data\":{}}",
            "{\"std_data\":{\"execution\":{}}}", "{\"std_data\":{\"execution\":{\"code\":0}}}"})
    void rejectsMissingOrMalformedRequiredStructure(String body) {
        reply = e -> send(e, 200, body);
        E10Exception e = failed(keep(builder("fixture")), PROTOCOL);
        assertEquals(200, e.getHttpStatus()); assertEquals(body, e.getRawResponse());
    }

    @ParameterizedTest @ValueSource(strings = {"not json", "{broken", "{} {}", "{\"std_data\":1,\"std_data\":2}"})
    void reportsJsonParsingFailuresWithCause(String body) {
        reply = e -> send(e, 200, body);
        E10Exception e = failed(keep(builder("fixture")), JSON_PARSE);
        assertNotNull(e.getCause()); assertEquals(body, e.getRawResponse());
    }

    @ParameterizedTest @ValueSource(ints = {201, 202})
    void acceptsOther2xxStatusesWhenProtocolIsSuccessful(int status) {
        reply = e -> send(e, status, OK);
        assertEquals(status, keep(builder("fixture")).execute("fixture", parameter()).getHttpStatus());
    }

    @ParameterizedTest @ValueSource(ints = {204, 205})
    void empty2xxIsNotOapiSuccess(int status) {
        reply = e -> { e.sendResponseHeaders(status, -1); };
        E10Exception e = failed(keep(builder("fixture")), PROTOCOL);
        assertEquals(status, e.getHttpStatus());
    }

    @ParameterizedTest @ValueSource(ints = {301, 302, 303, 307, 308, 401, 403, 429, 500, 503})
    void neverRedirectsOrRetriesNon2xxEvenWithLocationAndRetryAfter(int status) throws Exception {
        reply = e -> {
            e.getResponseHeaders().set("Location", "/redirect-target");
            e.getResponseHeaders().set("Retry-After", "0");
            send(e, status, "fixture raw failure");
        };
        E10Exception e = failed(keep(builder("fixture")), HTTP_STATUS);
        assertEquals(status, e.getHttpStatus()); assertEquals("fixture raw failure", e.getRawResponse());
        assertTrue(e.getErrorMessage().contains("HTTP " + status));
        assertFalse(e.getErrorMessage().contains("fixture raw failure"));
        assertEquals(RESPONSE_RECEIVED, e.getOutcome()); take();
        assertNull(requests.poll(150, TimeUnit.MILLISECONDS));
    }

    @Test void neverRetriesAnAbruptlyDisconnectedRequest() throws Exception {
        reply = HttpExchange::close;
        E10Exception e = failed(keep(builder("fixture")), CONNECTION);
        assertNotNull(e.getCause()); assertEquals(UNKNOWN, e.getOutcome());
        take(); assertNull(requests.poll(150, TimeUnit.MILLISECONDS));
    }

    @Test void responseTimeoutAfterSendIsUnknownAndNotRetried() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        reply = e -> { release.await(3, TimeUnit.SECONDS); send(e, 200, OK); };
        try {
            E10Exception e = failed(keep(builder("fixture").responseTimeoutMillis(120)), TIMEOUT);
            assertTrue(e.getErrorMessage().contains("超时"));
            assertEquals(UNKNOWN, e.getOutcome()); assertNotNull(e.getCause());
            take(); assertNull(requests.poll(150, TimeUnit.MILLISECONDS));
        } finally { release.countDown(); }
    }

    @Test void overallDeadlineAbortsEvenWhenResponseTimeoutIsLonger() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        reply = e -> { release.await(3, TimeUnit.SECONDS); send(e, 200, OK); };
        try {
            long start = System.nanoTime();
            E10Exception e = failed(keep(builder("fixture").responseTimeoutMillis(5000).requestTimeoutMillis(150)), TIMEOUT);
            assertEquals(UNKNOWN, e.getOutcome());
            assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 2000);
            take(); assertNull(requests.poll(150, TimeUnit.MILLISECONDS));
        } finally { release.countDown(); }
    }

    @Test void errorMessageShowsBusinessTextWithoutRawDataOrSuccessfulDescription() throws Exception {
        String raw = "{\"std_data\":{\"execution\":{\"code\":\"0\",\"description\":\"执行成功\",\"token_id\":\"SECRET\"},"
                + "\"parameter\":{\"result\":{\"error\":[{\"message\":\"CE1805: 存货日期未开放\",\"stack\":\"SECRET\"},"
                + "{\"message\":\"token_id=SECRET\"},{\"message\":\"库存不足\",\"data\":{\"id\":\"SECRET\"}}]}}}}";
        reply = exchange -> send(exchange, 200, raw);
        E10Exception failure = failed(keep(builder("fixture")), RESULT_ERROR);
        assertEquals("CE1805: 存货日期未开放\n库存不足", failure.getErrorMessage());
        assertEquals(raw, failure.getRawResponse());
        assertFalse(failure.getMessage().contains("CE1805"));
        assertTrue(failure.getMessage().contains(failure.getCorrelationId()));
    }

    @Test void executionDescriptionUsedOnlyWhenSafe() throws Exception {
        for (String description : new String[]{"单据不存在", "password: SECRET", "System.DataException: SECRET"}) {
            reply = exchange -> send(exchange, 200, "{\"std_data\":{\"execution\":{\"code\":\"-1\",\"description\":\"" + description + "\"}}}");
            E10Exception failure = failed(keep(builder("fixture")), EXECUTION);
            assertEquals(description.contains("SECRET") ? "ERP 执行失败" : description, failure.getErrorMessage());
        }
    }

    @Test void connectionRefusalIsDistinctAndDefinitelyNotSent() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            port = socket.getLocalPort();
        }
        E10Exception e = failed(keep(builder("fixture").endpoint("http://127.0.0.1:" + port + "/External")), CONNECTION);
        assertTrue(e.getErrorMessage().contains("Connection refused"));
        assertFalse(e.getErrorMessage().contains("127.0.0.1"));
        assertEquals(NOT_SENT, e.getOutcome()); assertNotNull(e.getCause());
    }

    @Test void poolLeaseTimeoutDoesNotClaimTheRequestWasSent() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        reply = e -> { release.await(3, TimeUnit.SECONDS); send(e, 200, OK); };
        E10OapiClient client = keep(builder("fixture").maxConnections(1).connectionRequestTimeoutMillis(100));
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<E10Response> first = worker.submit(() -> client.execute("fixture", parameter()));
            take();
            E10Exception e = failed(client, TIMEOUT);
            assertEquals(NOT_SENT, e.getOutcome()); assertNull(requests.poll(100, TimeUnit.MILLISECONDS));
            release.countDown(); assertTrue(first.get(3, TimeUnit.SECONDS).isSuccess());
        } finally { release.countDown(); worker.shutdownNow(); }
    }

    @Test void responseLimitStopsUnboundedBodyWithoutPretendingTruncationIsRawResponse() {
        E10Exception e = failed(keep(builder("fixture").maxResponseBytes(16)), PROTOCOL);
        assertEquals(200, e.getHttpStatus()); assertNull(e.getRawResponse()); assertEquals(UNKNOWN, e.getOutcome());
    }

    @Test void releasesConnectionsForReuseAndClosesIdempotently() throws Exception {
        E10OapiClient client = keep(builder("fixture").maxConnections(1));
        Integer remotePort = null;
        for (int i = 0; i < 4; i++) {
            assertTrue(client.execute("fixture", parameter()).isSuccess());
            int next = take().remotePort;
            if (remotePort != null) assertEquals(remotePort.intValue(), next);
            remotePort = next;
        }
        client.close(); client.close();
        E10Exception e = failed(client, CLOSED);
        assertEquals(NOT_SENT, e.getOutcome());
        assertNull(requests.poll(100, TimeUnit.MILLISECONDS));
    }

    @Test void closeAbortsInFlightRequestAndRejectsFutureRequests() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        reply = e -> { release.await(3, TimeUnit.SECONDS); send(e, 200, OK); };
        E10OapiClient client = keep(builder("fixture"));
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<E10Response> running = worker.submit(() -> client.execute("fixture", parameter()));
            take(); client.close();
            ExecutionException cause = assertThrows(ExecutionException.class, () -> running.get(2, TimeUnit.SECONDS));
            assertTrue(cause.getCause() instanceof E10Exception);
            assertEquals(UNKNOWN, ((E10Exception) cause.getCause()).getOutcome());
            failed(client, CLOSED);
        } finally { release.countDown(); worker.shutdownNow(); }
    }

    @Test void rejectsInvalidConfigurationBeforeHttp() {
        assertEquals(CONFIGURATION, assertThrows(E10Exception.class, () -> E10OapiClient.builder().build()).getReason());
        for (String url : new String[]{"relative", "ftp://example.invalid/", "http://user:secret@example.invalid/", "http://example.invalid/#x"}) {
            E10Exception e = assertThrows(E10Exception.class, () -> builder("fixture").endpoint(url).build());
            assertEquals(CONFIGURATION, e.getReason()); assertFalse(e.getMessage().contains("secret"));
        }
        assertEquals(CONFIGURATION, assertThrows(E10Exception.class,
                () -> builder("fixture").requestTimeoutMillis(0).build()).getReason());
    }

    @Test void rejectsWrappedScalarNullAndInvalidServiceWithoutSending() {
        E10OapiClient client = keep(builder("fixture"));
        ObjectNode wrapped = JSON.createObjectNode(); wrapped.putObject("std_data").putObject("parameter");
        for (JsonNode p : new JsonNode[]{wrapped, JSON.nullNode(), JSON.getNodeFactory().textNode("secret"), null}) {
            E10Exception e = assertThrows(E10Exception.class, () -> client.execute("fixture", p));
            assertEquals(INVALID_REQUEST, e.getReason()); assertEquals(NOT_SENT, e.getOutcome());
        }
        assertEquals(INVALID_REQUEST, assertThrows(E10Exception.class,
                () -> client.execute("bad\r\nheader", parameter())).getReason());
        assertTrue(requests.isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"200,false", "200,true", "429,false", "429,true"})
    void p2OversizeAbortsSlowConnectionAndPreservesHealthyLeases(int status, boolean chunked) throws Exception {
        CountDownLatch headersSent = new CountDownLatch(1), sendPrefix = new CountDownLatch(1);
        CountDownLatch sendTail = new CountDownLatch(1), serverSawAbort = new CountDownLatch(1);
        CountDownLatch slowHandlerDone = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        final int total = 1024 * 1024, prefix = 8192;
        reply = e -> {
            if (calls.incrementAndGet() != 1) { send(e, 200, OK); return; }
            try {
                e.sendResponseHeaders(status, chunked ? 0 : total);
                headersSent.countDown();
                if (!sendPrefix.await(5, TimeUnit.SECONDS)) throw new AssertionError("prefix gate timed out");
                e.getResponseBody().write(new byte[prefix]);
                e.getResponseBody().flush();
                if (!sendTail.await(5, TimeUnit.SECONDS)) throw new AssertionError("tail gate timed out");
                byte[] block = new byte[8192];
                for (int sent = prefix; sent < total; sent += block.length) {
                    e.getResponseBody().write(block);
                    e.getResponseBody().flush();
                }
            } catch (IOException expectedAfterAbort) {
                serverSawAbort.countDown();
            } finally { slowHandlerDone.countDown(); }
        };
        E10OapiClient client = keep(builder("fixture").maxConnections(2).maxResponseBytes(256)
                .requestTimeoutMillis(8000).responseTimeoutMillis(8000));
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<E10Exception> slow = worker.submit(() -> assertThrows(E10Exception.class,
                    () -> client.execute("fixture.slow", parameter())));
            assertTrue(headersSent.await(3, TimeUnit.SECONDS));
            Recorded slowRequest = take();
            assertTrue(client.execute("fixture.parallel", parameter()).isSuccess());
            Recorded healthyRequest = take();
            assertNotEquals(slowRequest.remotePort, healthyRequest.remotePort);
            long start = System.nanoTime();
            sendPrefix.countDown();
            E10Exception failure = slow.get(1500, TimeUnit.MILLISECONDS);
            assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 1500);
            assertEquals(status == 200 ? PROTOCOL : HTTP_STATUS, failure.getReason());
            assertEquals(status, failure.getHttpStatus());
            assertNull(failure.getRawResponse());
            assertEquals(1L, sendTail.getCount(), "client must return before the rest is sent");
            // The independent lease survives, while the oversized response's connection is discarded.
            for (int i = 0; i < 3; i++) {
                assertTrue(client.execute("fixture.after", parameter()).isSuccess());
                assertEquals(healthyRequest.remotePort, take().remotePort);
            }
            sendTail.countDown();
            assertTrue(serverSawAbort.await(3, TimeUnit.SECONDS), "server must observe the discarded socket");
            assertTrue(slowHandlerDone.await(3, TimeUnit.SECONDS));
            assertEquals(5, calls.get(), "one slow request, one parallel request, three subsequent requests");
        } finally {
            sendPrefix.countDown(); sendTail.countDown(); client.close(); worker.shutdownNow();
            assertTrue(worker.awaitTermination(3, TimeUnit.SECONDS));
        }
    }

    @Test void p2OversizedResponseReleasesTheOnlyPoolSlotBeforeTailArrives() throws Exception {
        CountDownLatch releaseTail = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        reply = e -> {
            if (calls.incrementAndGet() != 1) { send(e, 200, OK); return; }
            try {
                e.sendResponseHeaders(200, 1024 * 1024);
                e.getResponseBody().write(new byte[8192]); e.getResponseBody().flush();
                releaseTail.await(5, TimeUnit.SECONDS);
            } finally { e.close(); }
        };
        E10OapiClient client = keep(builder("fixture").maxConnections(1).maxResponseBytes(256)
                .connectionRequestTimeoutMillis(300).requestTimeoutMillis(8000).responseTimeoutMillis(8000));
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<E10Exception> slow = worker.submit(() -> failed(client, PROTOCOL));
            Recorded discarded = take();
            assertNull(slow.get(1500, TimeUnit.MILLISECONDS).getRawResponse());
            assertEquals(1L, releaseTail.getCount());
            assertTrue(client.execute("fixture.recovery", parameter()).isSuccess());
            assertNotEquals(discarded.remotePort, take().remotePort);
            assertEquals(1L, releaseTail.getCount(), "pool slot must be usable before slow handler finishes");
        } finally {
            releaseTail.countDown(); client.close(); worker.shutdownNow();
            assertTrue(worker.awaitTermination(3, TimeUnit.SECONDS));
        }
    }

    @ParameterizedTest
    @CsvSource({"503,utf8", "500,json", "401,empty", "429,oversized"})
    void p2HttpFailureOutranksDiagnosticBodyFailures(int status, String kind) {
        reply = e -> {
            if ("utf8".equals(kind)) {
                byte[] invalid = {(byte) 0xC3, (byte) 0x28};
                e.sendResponseHeaders(status, invalid.length); e.getResponseBody().write(invalid);
            } else send(e, status, "json".equals(kind) ? "{invalid json" : "oversized".equals(kind)
                    ? new String(new char[1024]).replace('\0', 'x') : "");
        };
        E10Exception failure = failed(keep(builder("fixture").maxResponseBytes(256)), HTTP_STATUS);
        assertEquals(status, failure.getHttpStatus());
        if ("utf8".equals(kind) || "oversized".equals(kind)) {
            assertNull(failure.getRawResponse());
            assertTrue(failure.getCause() instanceof E10Exception);
            assertEquals("utf8".equals(kind) ? JSON_PARSE : PROTOCOL,
                    ((E10Exception) failure.getCause()).getReason());
        } else {
            assertEquals("json".equals(kind) ? "{invalid json" : "", failure.getRawResponse());
            assertNull(failure.getCause());
        }
        assertFalse(failure.getMessage().contains("fixture-account"));
    }

    @Test void p2KnownHttpFailureOutranksDiagnosticReadTimeout() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        reply = e -> {
            e.sendResponseHeaders(503, 1024);
            e.getResponseBody().write('x'); e.getResponseBody().flush();
            release.await(3, TimeUnit.SECONDS);
        };
        try {
            E10Exception failure = failed(keep(builder("fixture").responseTimeoutMillis(150)), HTTP_STATUS);
            assertEquals(503, failure.getHttpStatus()); assertEquals(UNKNOWN, failure.getOutcome());
            assertNotNull(failure.getCause()); assertNull(failure.getRawResponse());
            take(); assertNull(requests.poll(100, TimeUnit.MILLISECONDS));
        } finally { release.countDown(); }
    }

    @Test void p2Http200InvalidUtf8StillFailsStrictly() {
        reply = e -> {
            byte[] invalid = {(byte) 0xC3, (byte) 0x28};
            e.sendResponseHeaders(200, invalid.length); e.getResponseBody().write(invalid);
        };
        E10Exception failure = failed(keep(builder("fixture")), JSON_PARSE);
        assertEquals(200, failure.getHttpStatus()); assertNotNull(failure.getCause());
    }

    @ParameterizedTest
    @CsvSource({"0,true,true,SUCCESS,PARTIAL_SUCCESS,RESULT_ERROR",
            "-1,true,true,FAILURE,PARTIAL_SUCCESS,EXECUTION",
            "-1,false,true,FAILURE,ALL_FAILED,EXECUTION",
            "0,true,false,SUCCESS,ALL_SUCCESS,NONE",
            "7,true,true,UNKNOWN,PARTIAL_SUCCESS,EXECUTION",
            "7,true,false,UNKNOWN,ALL_SUCCESS,EXECUTION"})
    void p2ExecutionAndItemStatusesRemainIndependent(String code, boolean successes, boolean errors,
            E10Response.ExecutionStatus expectedExecution, E10Response.ItemStatus expectedItems, String reason) throws Exception {
        ObjectNode root = JSON.createObjectNode(), std = root.putObject("std_data");
        std.putObject("execution").put("code", code).put("description", "fixture description")
                .put("sql_code", "fixture-sql").put("token_id", "fixture-token");
        ObjectNode parameter = std.putObject("parameter"); parameter.put("unknown_field", "preserved");
        ObjectNode result = parameter.putObject("result");
        if (successes) result.putArray("success").addObject().put("id", "fixture-success");
        if (errors) result.putArray("error").addObject().put("message", "fixture-error");
        String raw = JSON.writeValueAsString(root);
        reply = e -> send(e, 200, raw);
        E10OapiClient client = keep(builder("fixture"));
        E10Response response;
        if ("NONE".equals(reason)) response = client.execute("fixture", parameter());
        else {
            E10Exception failure = failed(client, E10Exception.Reason.valueOf(reason));
            response = failure.getResponse(); assertNotNull(response);
            assertEquals(raw, failure.getRawResponse()); assertEquals(200, failure.getHttpStatus());
            if (errors) assertTrue(failure.getErrorMessage().contains("fixture-error"));
            if (successes && errors) assertTrue(failure.getErrorMessage().contains("部分成功"));
        }
        assertEquals(expectedExecution, response.getExecutionStatus());
        assertEquals(expectedItems, response.getItemStatus());
        assertEquals(parameter, response.getParameter()); assertEquals(raw, response.getRawResponse());
        assertEquals(code, response.getExecution().getCode());
        assertEquals("fixture description", response.getExecution().getDescription());
        assertEquals("fixture-sql", response.getExecution().getSqlCode());
        assertEquals("fixture-token", response.getExecution().getTokenId());
        assertEquals("NONE".equals(reason), response.isSuccess());
        if (!"0".equals(code)) assertEquals(E10Response.Status.EXECUTION_FAILURE, response.getStatus());
        else assertEquals(errors ? E10Response.Status.PARTIAL_SUCCESS : E10Response.Status.SUCCESS, response.getStatus());
    }

    @Test void p2QueriesWithoutResultAreNotApplicableToItems() {
        E10Response response = keep(builder("fixture")).execute("fixture.query", parameter());
        assertEquals(E10Response.ExecutionStatus.SUCCESS, response.getExecutionStatus());
        assertEquals(E10Response.ItemStatus.NOT_APPLICABLE, response.getItemStatus());
        assertTrue(response.isSuccess()); assertTrue(response.getParameter().has("rows"));
        assertFalse(response.getParameter().has("cnt"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "1", "\"text\"", "{}", "{\"success\":{}}",
            "{\"success\":[{}],\"error\":1}", "{\"success\":[],\"error\":[]}"})
    void p2MalformedOrUnclassifiedResultNeverBecomesSuccess(String malformed) {
        E10OapiClient client = keep(builder("fixture"));
        for (String code : new String[]{"0", "-1"}) {
            String raw = "{\"std_data\":{\"execution\":{\"code\":\"" + code
                    + "\"},\"parameter\":{\"result\":" + malformed + ",\"other\":[1,2]}}}";
            reply = e -> send(e, 200, raw);
            E10Exception failure = failed(client, PROTOCOL);
            E10Response response = failure.getResponse(); assertNotNull(response);
            assertEquals(E10Response.ItemStatus.UNKNOWN, response.getItemStatus());
            assertEquals("0".equals(code) ? E10Response.ExecutionStatus.SUCCESS : E10Response.ExecutionStatus.FAILURE,
                    response.getExecutionStatus());
            assertFalse(response.isSuccess()); assertEquals(E10Response.Status.PROTOCOL_FAILURE, response.getStatus());
            assertEquals(raw, response.getRawResponse()); assertEquals(code, response.getExecution().getCode());
            assertEquals(malformed, response.getParameter().path("result").toString());
            assertEquals(2, response.getParameter().path("other").size());
        }
    }

    private interface Handler { void handle(HttpExchange exchange) throws IOException, InterruptedException; }
    private static void send(HttpExchange e, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        e.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        e.getResponseBody().write(bytes);
    }
    private static class Recorded {
        final String method, target, body;
        final Headers headers;
        final int remotePort;
        Recorded(HttpExchange e) throws IOException {
            method = e.getRequestMethod(); target = e.getRequestURI().toString(); headers = new Headers();
            headers.putAll(e.getRequestHeaders()); remotePort = e.getRemoteAddress().getPort();
            try (InputStream input = e.getRequestBody(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024]; int count;
                while ((count = input.read(buffer)) != -1) out.write(buffer, 0, count);
                body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        }
    }
}
