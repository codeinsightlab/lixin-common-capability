package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Public contract fixtures only. Fewer than 50 loopback requests, each with a 3-second deadline; no ERP. */
class E10CommonContractTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void queryDefaultsMatchObservedWireAliasesWithoutExtraEnvelopeOrProject() throws Exception {
        E10QueryRequest query = E10QueryRequest.builder().build();
        assertEquals(JSON.readTree("{\"page_size\":20,\"page_no\":1,\"is_get_schema\":false,"
                + "\"is_get_count\":false,\"conditions\":[],\"orders\":[]}"), query.toParameterNode());
        assertEquals(query.toParameterNode(), JSON.valueToTree(query));
        assertFalse(query.toParameterNode().has("std_data"));
        assertFalse(query.toParameterNode().has("queryProjectID"));
    }

    @Test void queryIsImmutableAcrossBuilderInputsAndParameterNodes() throws Exception {
        ArrayNode input = (ArrayNode) JSON.readTree("[{\"custom_operator\":\"not-an-enum\",\"value\":[\"001\",true,null]}]");
        JsonNode expected = input.deepCopy();
        E10QueryRequest.Builder builder = E10QueryRequest.builder().pageSize(71).pageNo(3)
                .getSchema(true).getCount(true).conditions(input).orders(input);
        input.removeAll();
        E10QueryRequest query = builder.build();
        builder.pageSize(2).conditions(JSON.createArrayNode());
        ((ArrayNode) query.toParameterNode().get("conditions")).removeAll();
        ((ObjectNode) query.toParameterNode()).put("page_size", 999);
        assertEquals(71, query.toParameterNode().get("page_size").intValue());
        assertEquals(3, query.toParameterNode().get("page_no").intValue());
        assertTrue(query.toParameterNode().get("is_get_schema").booleanValue()); assertTrue(query.toParameterNode().get("is_get_count").booleanValue());
        assertEquals(expected, query.toParameterNode().get("conditions"));
        assertEquals(expected, query.toParameterNode().get("orders"));
    }

    @Test void queryRejectsNonpositiveLocalPaginationAndJavaNullWithoutClaimingErpLimits() {
        for (int invalid : new int[]{0, -1}) {
            assertEquals(E10Exception.Outcome.NOT_SENT, assertThrows(E10Exception.class,
                    () -> E10QueryRequest.builder().pageSize(invalid).build()).getOutcome());
            assertEquals(E10Exception.Reason.INVALID_REQUEST, assertThrows(E10Exception.class,
                    () -> E10QueryRequest.builder().pageNo(invalid).build()).getReason());
        }
        assertThrows(E10Exception.class, () -> E10QueryRequest.builder().conditions(null).build());
        assertEquals(Integer.MAX_VALUE, E10QueryRequest.builder().pageSize(Integer.MAX_VALUE).build().toParameterNode().get("page_size").intValue());
    }

    @Test void typedMappingAndCountNeverCopyTheEntireRowsArray() {
        ArrayNode rows = new ArrayNode(JSON.getNodeFactory()) {
            @Override public ArrayNode deepCopy() { throw new AssertionError("unexpected full page copy"); }
        };
        rows.addObject().put("doc_no", "fixture");
        ObjectNode parameter = JSON.createObjectNode();
        parameter.set("rows", rows);
        parameter.putObject("cnt").put("value", 1);
        E10Response source = new E10Response(200, new E10Execution("0", null, null, null),
                parameter, null, "fixture", E10Response.ExecutionStatus.SUCCESS, E10Response.ItemStatus.NOT_APPLICABLE);
        E10QueryBusinessResponse<String> result =
                new E10QueryBusinessResponse<>(source,
                        row -> ((ObjectNode) row).remove("doc_no").textValue());
        assertEquals("fixture", result.getRows().get(0));
        assertEquals("fixture", rows.get(0).get("doc_no").textValue());
        ((ObjectNode) result.getCnt()).removeAll();
        assertEquals(1, result.getCnt().get("value").intValue());
    }

    @Test void mappingFailureRetainsOriginalResponseAndZeroBasedIndex() throws Exception {
        E10Response source = received(envelope("0", "{\"rows\":[{},{}]}"));
        AtomicInteger calls = new AtomicInteger();
        E10Exception failure = assertThrows(E10Exception.class, () ->
                E10QueryResult.from(source).mapRows(row -> calls.incrementAndGet() == 1 ? "ok" : null));
        assertSame(source, failure.getResponse());
        assertEquals(E10Exception.Reason.PROTOCOL, failure.getReason());
        assertTrue(failure.getCause().getMessage().contains("rows[1]"));
    }

    @Test void realDerivedQueryFixturePreservesRowsUnknownFieldsAndMissingCount() throws Exception {
        String raw = fixture("query-success-redacted.json");
        E10Response response = received(raw);
        E10QueryResult result = E10QueryResult.from(response);
        assertSame(response, result.getResponse());
        assertEquals(JSON.readTree(raw).path("std_data").path("parameter").path("rows"), result.getRows());
        assertTrue(result.getCnt().isMissingNode());
        ((ArrayNode) result.getRows()).removeAll();
        assertEquals(1, result.getRows().size());
        assertEquals("0", result.getResponse().getExecution().getCode());
    }

    @Test void queryCountAndValuesAreNotCoercedOrInvented() throws Exception {
        String parameter = "{\"rows\":[{\"date\":\"1900-01-01\",\"qty\":\"001\",\"flag\":\"False\",\"number\":123}],"
                + "\"cnt\":20000000000,\"unknown\":{\"nested\":[null,true]}}";
        E10QueryResult result = E10QueryResult.from(received(envelope("0", parameter)));
        assertEquals(JSON.readTree(parameter), result.getParameter());
        assertEquals(20000000000L, result.getCnt().longValue());
        assertTrue(result.getRows().get(0).get("qty").isTextual());
        assertEquals("False", result.getRows().get(0).get("flag").textValue());
        assertTrue(E10QueryResult.from(received(envelope("0", "{\"rows\":[],\"cnt\":null}"))).getCnt().isNull());
        assertEquals(0, E10QueryResult.from(received(envelope("0", "{\"rows\":[]}"))).getRows().size());
    }

    @Test void queryMissingNullAndWrongTypeRowsFailExplicitlyAndKeepOriginalNode() throws Exception {
        for (String parameter : new String[]{"{}", "{\"rows\":null}", "{\"rows\":{}}"}) {
            E10Response response = received(envelope("0", parameter));
            E10Exception failure = assertThrows(E10Exception.class, () -> E10QueryResult.from(response));
            assertEquals(E10Exception.Reason.PROTOCOL, failure.getReason());
            assertSame(response, failure.getResponse());
            assertEquals(JSON.readTree(parameter).path("rows"), failure.getResponse().getParameter().path("rows"));
        }
    }

    @Test void realDerivedOperationFailureParsesFromClientExceptionAndRetainsNestedStrings() throws Exception {
        String raw = fixture("operation-failure-redacted.json");
        E10Response response = received(raw); // Actual Client raised RESULT_ERROR; helper requires its getResponse.
        E10OperationResult result = E10OperationResult.from(response);
        assertEquals(E10Response.ExecutionStatus.SUCCESS, result.getExecutionStatus());
        assertEquals(E10Response.ItemStatus.ALL_FAILED, result.getItemStatus());
        assertFalse(result.isSuccess());
        assertEquals(0, result.getSuccess().size());
        E10ItemError error = result.getErrors().get().get(0);
        assertEquals("传入的工厂不存在、或未生效！", error.getMessage().textValue());
        assertEquals("False", error.getData().path("is_emergency").textValue());
        assertEquals("0", error.getData().path("plan_qty").textValue());
        assertTrue(error.getData().path("wo_detail").isArray());
        assertEquals("False", error.getData().path("wo_demand_info").get(0).path("is_lock").textValue());
        assertEquals(JSON.readTree(raw).path("std_data").path("parameter"), result.getParameter());
        assertEquals("[REDACTED server diagnostic]", error.getStack().textValue());
        assertThrows(UnsupportedOperationException.class, () -> result.getErrors().get().clear());
        ((ObjectNode) error.getData()).put("plan_qty", "changed");
        assertEquals("0", error.getData().path("plan_qty").textValue());
        assertEquals(raw, result.getResponse().getRawResponse());
    }

    @Test void operationSuccessFailurePartialAndUnknownRetainAuthoritativeClientStatuses() throws Exception {
        String[] parameters = {
                "{\"result\":{\"success\":[{\"arbitrary\":null}],\"error\":[]}}",
                "{\"result\":{\"success\":[],\"error\":[{}]}}",
                "{\"result\":{\"success\":[{}],\"error\":[{},{}]}}",
                "{\"result\":{\"success\":[],\"error\":[]}}"};
        E10Response.ItemStatus[] expected = {E10Response.ItemStatus.ALL_SUCCESS, E10Response.ItemStatus.ALL_FAILED,
                E10Response.ItemStatus.PARTIAL_SUCCESS, E10Response.ItemStatus.UNKNOWN};
        for (int i = 0; i < parameters.length; i++) {
            E10OperationResult result = E10OperationResult.from(received(envelope("0", parameters[i])));
            assertEquals(expected[i], result.getItemStatus());
            assertEquals(i == 0, result.isSuccess());
            assertEquals(JSON.readTree(parameters[i]), result.getParameter());
        }
        E10OperationResult failed = E10OperationResult.from(received(envelope("-1", parameters[2])));
        assertEquals(E10Response.ExecutionStatus.FAILURE, failed.getExecutionStatus());
        assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, failed.getItemStatus());
        assertEquals(2, failed.getErrors().get().size());
        assertFalse(failed.isSuccess());
    }

    @Test void operationUnknownFieldsAndAbsentErrorAreNotReplacedByEmptyArrays() throws Exception {
        E10OperationResult result = E10OperationResult.from(received(envelope("0",
                "{\"parameter_extra\":[true],\"result\":{\"success\":[{}],\"result_extra\":null}}")));
        assertTrue(result.getErrorNode().isMissingNode());
        assertFalse(result.getErrors().isPresent());
        assertTrue(result.getResult().path("result_extra").isNull());
        assertTrue(result.getParameter().path("parameter_extra").get(0).booleanValue());
        assertTrue(result.isSuccess());
        E10OperationResult nullError = E10OperationResult.from(received(envelope("0", "{\"result\":{\"error\":null}}")));
        assertTrue(nullError.getErrorNode().isNull());
        assertTrue(nullError.getSuccess().isMissingNode());
        assertEquals(E10Response.ItemStatus.UNKNOWN, nullError.getItemStatus());
        assertFalse(nullError.isSuccess());
    }

    @Test void operationRejectsMissingNullOrMalformedResultAndItemShapes() throws Exception {
        for (String parameter : new String[]{"{}", "{\"result\":null}", "{\"result\":[]}",
                "{\"result\":{\"success\":{}}}", "{\"result\":{\"error\":[12]}}",
                "{\"result\":{\"error\":[{\"message\":12}]}}", "{\"result\":{\"error\":[{\"stack\":[]}]}}"}) {
            E10Response response = received(envelope("0", parameter));
            E10Exception failure = assertThrows(E10Exception.class, () -> E10OperationResult.from(response));
            assertEquals(E10Exception.Reason.PROTOCOL, failure.getReason());
            assertSame(response, failure.getResponse());
            assertEquals(JSON.readTree(parameter), failure.getResponse().getParameter());
        }
    }

    @Test void errorsKeepMissingNullAllItemsUnknownFieldsAndSensitiveTextWithoutDefaultLeakage() throws Exception {
        JsonNode node = JSON.readTree("{\"message\":\"PRIVATE_MESSAGE\",\"data\":{\"secret\":\"PRIVATE_DATA\"},"
                + "\"stack\":\"PRIVATE_STACK\",\"unknown\":[true,null]}");
        E10ItemError error = E10ItemError.from(node);
        ((ObjectNode) node).put("message", "mutated");
        ((ObjectNode) error.getSource()).removeAll();
        assertEquals("PRIVATE_MESSAGE", error.getMessage().textValue());
        assertEquals("PRIVATE_DATA", error.getData().path("secret").textValue());
        assertTrue(error.getSource().path("unknown").get(1).isNull());
        for (String sensitive : new String[]{"PRIVATE_MESSAGE", "PRIVATE_DATA", "PRIVATE_STACK"})
            assertFalse(error.toString().contains(sensitive));
        E10ItemError absent = E10ItemError.from(JSON.readTree("{}"));
        assertTrue(absent.getMessage().isMissingNode()); assertTrue(absent.getStack().isMissingNode());
        E10ItemError explicitNull = E10ItemError.from(JSON.readTree("{\"message\":null,\"stack\":null,\"data\":null}"));
        assertTrue(explicitNull.getMessage().isNull()); assertTrue(explicitNull.getStack().isNull());
        E10Response response = received(envelope("0", "{\"result\":{\"error\":[" + error.getSource() + ",{}]}}"));
        E10OperationResult result = E10OperationResult.from(response);
        assertEquals(2, result.getErrors().get().size());
        assertFalse(result.toString().contains("PRIVATE_STACK"));
        assertFalse(result.toString().contains("PRIVATE_DATA"));
    }

    /** One request, no fallback: pure extraction must not trigger a second HTTP request. */
    private static E10Response received(String raw) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/fixture", exchange -> {
            try {
                calls.incrementAndGet();
                byte[] buffer = new byte[1024];
                while (exchange.getRequestBody().read(buffer) != -1) { }
                byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).requestTimeoutMillis(3000).build()) {
            E10Response result;
            try { result = client.execute("fixture.contract", E10QueryRequest.builder().build().toParameterNode()); }
            catch (E10Exception e) {
                if (e.getResponse() == null) throw e;
                assertTrue(e.getReason() == E10Exception.Reason.PROTOCOL || e.getReason() == E10Exception.Reason.EXECUTION
                        || e.getReason() == E10Exception.Reason.RESULT_ERROR);
                result = e.getResponse();
            }
            assertEquals(1, calls.get());
            return result;
        } finally { server.stop(0); }
    }
    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }
    private static String fixture(String name) throws Exception {
        try (InputStream input = E10CommonContractTest.class.getResourceAsStream("/e10/" + name)) {
            assertNotNull(input);
            return JSON.readTree(input).toString();
        }
    }
}
