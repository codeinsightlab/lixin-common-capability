package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.mo.*;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10BusinessResponse;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** MO Gateway -> DTO aliases -> real loopback HTTP -> response/exception.
 * All nested fixture_* fields are opaque synthetic payloads, NOT an ERP business schema.
 * The finite chains demonstrate caller composition, not a library-provided business workflow.
 */
class E10MoGatewayChainTest {
    private static final ObjectMapper JSON = new ObjectMapper().enable(com.fasterxml.jackson.databind.DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    @Test void typedWorkOrderCreateReadUsesDocumentStringsAndDifferentFlagRepresentations() throws Exception {
        String create = "{\"dataExchangeProjectID\":\"Create_0001\",\"datas\":[{\"item_no\":\"0007\","
                + "\"stock_in_application\":\"True\",\"plan_qty\":12.125,\"wo_product_info\":[{"
                + "\"output_type\":\"1\",\"plan_qty\":12.125}]}]}";
        String read = "{\"dataExchangeProjectID\":\"Read_0001\",\"data_keys\":[{\"DOC_NO\":\"00042\"}]}";
        try (Fixture f = new Fixture(
                ok("e10.oapi.wo.data.create", create, "{\"result\":{\"success\":[{\"doc_no\":\"00042\"}]}}"),
                ok("e10.oapi.wo.details.data.read.get", read, "{\"result\":{\"success\":[{\"item_no\":\"0007\","
                        + "\"stock_in_application\":\"True\",\"plan_qty\":\"12.125\"}]}}"))) {
            com.lixin.capability.digiwin.e10.gateway.mo.MoGateway gateway = new OapiMoGateway(f.client).mo();
            MoCreateRequest request = new MoCreateRequest();
            request.setItemNo("0007");
            request.setStockInApplication("True");
            request.setPlanQty(new java.math.BigDecimal("12.125"));
            MoCreateRequestMoProduct product = new MoCreateRequestMoProduct();
            product.setOutputType("1");
            product.setPlanQty(request.getPlanQty());
            request.setWoProductInfo(Arrays.asList(product));
            MoReadRequest key = new MoReadRequest();
            key.setDocNo(gateway.create(request).getRecords().get(0).getDocNo());
            com.lixin.capability.digiwin.e10.response.mo.MoReadResponseData row = gateway.read(key).getRecords().get(0);
            assertEquals("0007", row.getItemNo());
            assertEquals(Boolean.TRUE, row.getStockInApplication());
            assertEquals(request.getPlanQty(), row.getPlanQty());
            assertEquals("True", row.toJson().get("stock_in_application").textValue());
            f.verify();
        }
    }

    @Test void workOrderCreateReadConfirmUsesReturnedOpaqueKeysAndExactProtocol() throws Exception {
        try (Fixture f = new Fixture(
                ok("e10.oapi.wo.data.create", dataBody(), created()),
                ok("e10.oapi.wo.details.data.read.get", keysBody("Read"), "{\"fixture_detail\":{\"unknown\":[true,null]},\"result\":{\"success\":[{}],\"error\":[]}}"),
                ok("e10.oapi.wo.data.approve", keysBody("Confirm"), allSuccess()))) {
            OapiMoGateway gateway = new OapiMoGateway(f.client);
            E10BusinessResponse created = gateway.mo().create(dataRequest());
            assertEquals(E10Response.ItemStatus.ALL_SUCCESS, created.getItemStatus());
            JsonNode keys = returnedKeys(created);
            E10BusinessResponse detail = gateway.mo().read(JSON.treeToValue(keys, MoReadRequest.class));
            assertTrue(detail.getMetadata().path("fixture_detail").path("unknown").get(1).isNull());
            assertEquals("0", gateway.mo().confirm(JSON.treeToValue(keys, MoConfirmRequest.class)).getExecution().getCode());
            f.verify();
        }
    }

    @Test void receiptCreateReadConfirmStaysInReceiptServiceType() throws Exception {
        try (Fixture f = new Fixture(
                ok("e10.oapi.wo.receipt.data.create", nullableBody(), created()),
                ok("e10.oapi.wo.receipt.details.data.read.get", keysBody("Read"), "{\"fixture_detail\":{},\"result\":{\"success\":[{}],\"error\":[]}}"),
                ok("e10.oapi.wo.receipt.data.approve", keysBody("Confirm"), allSuccess()))) {
            OapiMoGateway gateway = new OapiMoGateway(f.client);
            MoReceiptCreateRequest data = new MoReceiptCreateRequest();
            data.setDocTypeNo(tree("null"));
            data.setDocDate("中文");
            JsonNode keys = returnedKeys(gateway.moReceipt().create(data));
            assertEquals("0", gateway.moReceipt().read(JSON.treeToValue(keys, MoReceiptReadRequest.class)).getExecution().getCode());
            assertEquals("0", gateway.moReceipt().confirm(JSON.treeToValue(keys, MoReceiptConfirmRequest.class)).getExecution().getCode());
            f.verify();
        }
    }

    @Test void issueReceiptCreateConfirmRetainsUtf8AndExplicitNull() throws Exception {
        try (Fixture f = new Fixture(
                ok("e10.oapi.picking.return.data.create", nullableBody(), created()),
                ok("e10.oapi.picking.return.data.approve", keysBody("Confirm"), allSuccess()))) {
            OapiMoGateway gateway = new OapiMoGateway(f.client);
            IssueReceiptCreateRequest data = new IssueReceiptCreateRequest();
            data.setDocTypeNo(tree("null"));
            data.setDocDate("中文");
            JsonNode keys = returnedKeys(gateway.issueReceipt().create(data));
            assertEquals("0", gateway.issueReceipt().confirm(JSON.treeToValue(keys, IssueReceiptConfirmRequest.class)).getExecution().getCode());
            f.verify();
        }
    }

    @Test void queryRetainsUnknownResponseAndDoesNotAutomaticallyFetchAnotherPage() throws Exception {
        String parameter = "{\"rows\":[{\"fixture_key\":\"opaque-key\"}],\"fixture_count\":200,\"extra\":null}";
        try (Fixture f = new Fixture(ok("e10.oapi.wo.list.data.query.get", queryBody(), parameter))) {
            E10BusinessResponse response = new OapiMoGateway(f.client).mo().query(queryRequest());
            ObjectNode expected = (ObjectNode) JSON.readTree(parameter);
            expected.remove("rows");
            assertEquals(expected, response.getMetadata());
            assertEquals(E10Response.ItemStatus.NOT_APPLICABLE, response.getItemStatus());
            assertEquals("0", response.getExecution().getCode());
            assertEquals(200, response.getHttpStatus());
            assertNotNull(response.getCorrelationId());
            f.verify();
        }
    }

    @Test void createPartialFailureRetainsBothDimensionsWithoutRetryOrFollowUp() throws Exception {
        // Bounded three-case matrix; synthetic item structure only, no ERP invocation.
        for (String code : Arrays.asList("0", "-1", "unrecognized")) {
            String parameter = "{\"result\":{\"success\":[{\"fixture_key\":\"ok\"}],"
                    + "\"error\":[{\"fixture_key\":\"failed\"}]},\"extra\":null}";
            String batch = "{\"datas\":[{\"plan_qty\":123456789.123456789123,\"doc_date\":\"2026-01-01\","
                    + "\"wo_detail\":[{\"item_no\":\"\"}]},{\"workstation_source_type_key\":null}],\"dataExchangeProjectID\":\"Create_0001\"}";
            MoCreateRequest first = new MoCreateRequest();
            first.setPlanQty(new java.math.BigDecimal("123456789.123456789123"));
            first.setDocDate("2026-01-01");
            MoCreateDetail detail = new MoCreateDetail();
            detail.setItemNo("");
            first.setWoDetail(Arrays.asList(detail));
            MoCreateRequest second = new MoCreateRequest();
            second.setDocDate(null);
            second.setWorkstationSourceTypeKey(tree("null"));
            Plan plan = new Plan("e10.oapi.wo.data.create", batch, 200, envelope(code, parameter));
            try (Fixture f = new Fixture(plan)) {
                E10Exception e = assertThrows(E10Exception.class,
                        () -> new OapiMoGateway(f.client).mo().create(Arrays.asList(first, second)));
                assertEquals("0".equals(code) ? E10Exception.Reason.RESULT_ERROR : E10Exception.Reason.EXECUTION, e.getReason());
                E10Response.ExecutionStatus overall = "0".equals(code) ? E10Response.ExecutionStatus.SUCCESS
                        : "-1".equals(code) ? E10Response.ExecutionStatus.FAILURE : E10Response.ExecutionStatus.UNKNOWN;
                assertEquals(overall, e.getResponse().getExecutionStatus());
                assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, e.getResponse().getItemStatus());
                assertEquals(JSON.readTree(parameter), e.getResponse().getParameter());
                assertEquals(code, e.getResponse().getExecution().getCode());
                assertEquals(plan.body, e.getRawResponse());
                assertFalse(e.getResponse().isSuccess());
                assertEquals(E10Exception.Outcome.RESPONSE_RECEIVED, e.getOutcome());
                f.verify();
            }
        }
    }

    @Test void confirmHttpFailureKeepsStatusAndDoesNotRetry() throws Exception {
        try (Fixture f = new Fixture(new Plan("e10.oapi.wo.data.approve", keysBody("Confirm"), 503, "not-json"))) {
            E10Exception e = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(f.client).mo().confirm(JSON.treeToValue(tree("{\"DOC_NO\":\"opaque-key\"}"), MoConfirmRequest.class)));
            assertEquals(E10Exception.Reason.HTTP_STATUS, e.getReason());
            assertEquals(Integer.valueOf(503), e.getHttpStatus());
            assertEquals("not-json", e.getRawResponse());
            assertFalse(e.getMessage().contains("not-json"));
            f.verify();
        }
    }

    @Test void malformedCreateResultIsNeverSuccess() throws Exception {
        try (Fixture f = new Fixture(ok("e10.oapi.wo.data.create", dataBody(), "{\"result\":[]}"))) {
            E10Exception e = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(f.client).mo().create(dataRequest()));
            assertEquals(E10Exception.Reason.PROTOCOL, e.getReason());
            assertEquals(E10Response.ItemStatus.UNKNOWN, e.getResponse().getItemStatus());
            assertFalse(e.getResponse().isSuccess());
            assertTrue(e.getResponse().getParameter().path("result").isArray());
            f.verify();
        }
    }

    @Test void createTimeoutIsUnknownAndPoolStillServesNextQueryWithoutReplay() throws Exception {
        Plan slow = ok("e10.oapi.wo.data.create", dataBody(), created());
        slow.release = new CountDownLatch(1);
        try (Fixture f = new Fixture(slow, ok("e10.oapi.wo.list.data.query.get", queryBody(), "{\"rows\":[]}"))) {
            OapiMoGateway gateway = new OapiMoGateway(f.client);
            E10Exception e = assertThrows(E10Exception.class, () -> gateway.mo().create(dataRequest()));
            assertEquals(E10Exception.Reason.TIMEOUT, e.getReason());
            assertEquals(E10Exception.Outcome.UNKNOWN, e.getOutcome());
            assertNull(e.getRawResponse());
            assertNull(e.getResponse());
            // Server received the complete create, but has not responded. A timeout cannot prove non-execution.
            assertEquals(1, f.captures.size());
            assertEquals(1, slow.release.getCount());
            assertEquals("0", gateway.mo().query(queryRequest()).getExecution().getCode());
            f.verify();
        }
    }

    private static MoCreateRequest dataRequest() {
        MoCreateRequest request = new MoCreateRequest();
        request.setDocTypeNo("001");
        request.setDocDate("中文");
        return request;
    }

    private static String dataBody() {
        return "{\"datas\":[{\"doc_type_no\":\"001\",\"doc_date\":\"中文\"}],\"dataExchangeProjectID\":\"Create_0001\"}";
    }

    private static String nullableBody() {
        return "{\"datas\":[{\"doc_type_no\":null,\"doc_date\":\"中文\"}],\"dataExchangeProjectID\":\"Create_0001\"}";
    }

    private static JsonNode returnedKeys(E10BusinessResponse response) {
        return response.getMetadata().path("fixture_keys").get(0);
    }

    private static String keysBody(String op) {
        return "{\"data_keys\":[{\"DOC_NO\":\"opaque-key\"}],\"dataExchangeProjectID\":\"" + op + "_0001\"}";
    }

    private static E10QueryRequest queryRequest() {
        return E10QueryRequest.builder().pageSize(5).build();
    }

    private static String queryBody() {
        return "{\"page_size\":5,\"page_no\":1,\"is_get_schema\":false,\"is_get_count\":false,\"conditions\":[],\"orders\":[]}";
    }

    private static String created() {
        return "{\"fixture_keys\":[{\"DOC_NO\":\"opaque-key\"}],\"result\":{\"success\":[{}],\"error\":[]}}";
    }

    private static String allSuccess() { return "{\"result\":{\"success\":[{}],\"error\":[]}}"; }
    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }
    private static Plan ok(String service, String parameter, String result) {
        return new Plan(service, parameter, 200, envelope("0", result));
    }
    private static JsonNode tree(String value) {
        try { return JSON.readTree(value); }
        catch (java.io.IOException e) { throw new AssertionError(e); }
    }

    /** Finite ordered HTTP script with only synthetic identities and loopback endpoints. */
    private static final class Fixture implements AutoCloseable {
        private final List<Plan> plans;
        private final List<Capture> captures = new CopyOnWriteArrayList<>();
        private final List<Throwable> handlerFailures = new CopyOnWriteArrayList<>();
        private final AtomicInteger hits = new AtomicInteger();
        private final ExecutorService handlers = Executors.newFixedThreadPool(2);
        private final HttpServer server;
        private final E10OapiClient client;

        private Fixture(Plan... plans) throws Exception {
            this.plans = Arrays.asList(plans);
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(handlers);
            server.createContext("/fixture", exchange -> {
                try {
                    int index = hits.getAndIncrement();
                    captures.add(new Capture(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                            exchange.getRequestHeaders(), JSON.readTree(exchange.getRequestBody())));
                    if (index >= this.plans.size()) throw new AssertionError("Unexpected retry/follow-up");
                    Plan plan = this.plans.get(index);
                    if (plan.release != null) {
                        if (!plan.release.await(5, TimeUnit.SECONDS)) throw new AssertionError("Fixture release deadline");
                        return; // Intentional client timeout: close without a response; no ignored write IOException.
                    }
                    byte[] bytes = plan.body.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(plan.status, bytes.length);
                    exchange.getResponseBody().write(bytes);
                } catch (Exception | AssertionError e) {
                    handlerFailures.add(e); // Propagated to the test thread in close(), never treated as success.
                } finally { exchange.close(); }
            });
            server.start();
            client = E10OapiClient.builder()
                    .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                    .host(new E10Host("5.7", "FIXTURE", "+8", "127.0.0.1", "", "zh_CN", "fixture-account"))
                    .service(new E10Service("E10", "fixture-logical-service", "fixture-final-id"))
                    .clock(Clock.fixed(Instant.parse("2026-10-17T00:00:00.123Z"), ZoneOffset.UTC))
                    .maxConnections(2).responseTimeoutMillis(1000).requestTimeoutMillis(3000).build();
        }

        /** Assert actual wire protocol independently of Gateway annotations or its mapper. */
        private void verify() throws Exception {
            assertEquals(plans.size(), hits.get());
            assertEquals(plans.size(), captures.size());
            for (int i = 0; i < plans.size(); i++) {
                Plan plan = plans.get(i);
                Capture sent = captures.get(i);
                assertEquals("POST", sent.method);
                assertEquals("/fixture", sent.uri);
                assertEquals(tree("{\"std_data\":{\"parameter\":" + plan.parameter + "}}"), sent.body);
                assertEquals("application/json", sent.headers.getFirst("Content-Type"));
                assertEquals("sync", sent.headers.getFirst("digi-type"));
                assertEquals("1.0", sent.headers.getFirst("digi-data-exchange-protocol"));
                assertNull(sent.headers.getFirst("Authorization"));
                String host = sent.headers.getFirst("digi-host");
                String service = sent.headers.getFirst("digi-service");
                assertEquals(tree("{\"ver\":\"5.7\",\"prod\":\"FIXTURE\",\"timezone\":\"+8\",\"ip\":\"127.0.0.1\","
                        + "\"id\":\"\",\"lang\":\"zh_CN\",\"acct\":\"fixture-account\",\"timestamp\":\"20261017080000123\"}"), tree(host));
                assertEquals(tree("{\"prod\":\"E10\",\"ip\":\"fixture-logical-service\",\"name\":\""
                        + plan.service + "\",\"id\":\"fixture-final-id\"}"), tree(service));
                byte[] digest = MessageDigest.getInstance("MD5").digest((host + service).getBytes(StandardCharsets.UTF_8));
                StringBuilder wanted = new StringBuilder();
                for (byte value : digest) wanted.append(String.format(Locale.ROOT, "%02X", value & 0xff));
                assertEquals(wanted.toString(), sent.headers.getFirst("digi-key"));
            }
        }

        @Override public void close() throws Exception {
            for (Plan plan : plans) if (plan.release != null) plan.release.countDown();
            client.close();
            server.stop(0);
            handlers.shutdown();
            if (!handlers.awaitTermination(5, TimeUnit.SECONDS)) {
                handlers.shutdownNow();
                fail("Fixture handlers did not terminate within budget");
            }
            assertTrue(handlerFailures.isEmpty(), "Fixture HTTP handler failed: " + handlerFailures);
        }
    }

    private static final class Plan {
        private final String service, parameter, body;
        private final int status;
        private CountDownLatch release;
        private Plan(String service, String parameter, int status, String body) {
            this.service = service; this.parameter = parameter; this.status = status; this.body = body;
        }
    }
    private static final class Capture {
        private final String method, uri;
        private final Headers headers;
        private final JsonNode body;
        private Capture(String method, String uri, Headers headers, JsonNode body) {
            this.method = method; this.uri = uri; this.headers = new Headers(); this.headers.putAll(headers); this.body = body;
        }
    }
}
