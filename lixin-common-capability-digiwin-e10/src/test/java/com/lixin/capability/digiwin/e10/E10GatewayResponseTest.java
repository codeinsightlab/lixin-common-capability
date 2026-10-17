package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiImGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10Item;
import com.lixin.capability.digiwin.e10.response.E10ItemQueryResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Synthetic loopback evidence only; no business values or ERP requests. */
class E10GatewayResponseTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void mapsEveryObservedItemFieldWithExactAliasAndType() throws Exception {
        JsonNode schema = JSON.readTree(E10GatewayCatalogTest.root().resolve("scripts/e10-item-response-fields.json").toFile());
        ObjectNode row = JSON.createObjectNode();
        Set<String> aliases = new HashSet<>();
        for (JsonNode field : schema.path("fields")) {
            String alias = field.get(0).asText();
            aliases.add(alias);
            switch (field.get(1).asText()) {
                case "String": row.put(alias, "fixture中文"); break;
                case "Boolean": row.put(alias, false); break;
                case "BigInteger": row.put(alias, new BigInteger("999999999999999999999999999")); break;
                default: fail("Unreviewed field kind");
            }
        }
        E10Item item = JSON.treeToValue(row, E10Item.class);
        assertEquals(row, JSON.valueToTree(item));
        Set<String> declared = new HashSet<>();
        for (Field field : E10Item.class.getDeclaredFields()) {
            JsonProperty property = field.getAnnotation(JsonProperty.class);
            if (property != null) {
                assertTrue(field.getName().matches("[a-z][A-Za-z0-9]*"));
                declared.add(property.value());
            }
        }
        assertEquals(aliases, declared);
        assertEquals("fixture中文", item.getProductLifeCycleName());
        assertEquals("fixture中文", item.getSysMainId());
        assertEquals(Boolean.FALSE, item.getIsInventory());
        assertEquals(new BigInteger("999999999999999999999999999"), item.getLotWaitDays());
    }

    @Test void retainsUnknownFieldsExplicitNullDatesAndImmutableSnapshots() throws Exception {
        ObjectNode row = (ObjectNode) JSON.readTree("{\"item_no\":\"fixture\",\"approve_date\":\"2020-01-01 01:02:03\","
                + "\"item_name\":null,\"extra\":{\"nested\":[true,null]}}");
        E10Item item = E10Item.from(row);
        row.put("item_no", "mutated");
        ((ObjectNode) item.getSource()).put("item_no", "mutated-again");
        assertEquals("fixture", item.getItemNo());
        assertNull(item.getItemName());
        assertTrue(item.getSource().path("item_name").isNull());
        assertTrue(item.getSource().path("extra").path("nested").get(1).isNull());
        assertEquals("2020-01-01 01:02:03", item.getApproveDate());
        local(200, envelope("0", "{\"rows\":[{\"item_no\":\"fixture\"}],\"unknown\":null}"), client -> {
            E10ItemQueryResponse response = new OapiImGateway(client).item().query(new E10QueryRequest());
            assertTrue(response.isSuccess());
            assertEquals(1, response.getRows().size());
            assertThrows(UnsupportedOperationException.class, () -> response.getRows().clear());
            assertTrue(response.getParameter().path("unknown").isNull());
            assertEquals(response.getTransportResponse().getRawResponse(), response.getRawResponse());
        });
    }

    @Test void rejectsMalformedTypedRowsWithoutLosingReceivedResponse() {
        for (String parameter : new String[]{"{}", "{\"rows\":{}}", "{\"rows\":[1]}",
                "{\"rows\":[{\"item_no\":12}]}", "{\"rows\":[{\"is_inventory\":\"false\"}]}",
                "{\"rows\":[{\"lot_wait_days\":1.5}]}"}) {
            String raw = envelope("0", parameter);
            local(200, raw, client -> {
                E10Exception e = assertThrows(E10Exception.class,
                        () -> new OapiImGateway(client).item().query(new E10QueryRequest()));
                assertEquals(E10Exception.Reason.PROTOCOL, e.getReason());
                assertEquals(E10Exception.Outcome.RESPONSE_RECEIVED, e.getOutcome());
                assertEquals(Integer.valueOf(200), e.getHttpStatus());
                assertEquals(raw, e.getRawResponse());
                assertNotNull(e.getResponse());
                assertEquals("0", e.getResponse().getExecution().getCode());
                assertNotNull(e.getCorrelationId());
            });
        }
    }

    @Test void moGatewayRetainsOverallAndPartialItemFailuresWithoutRetry() {
        String parameter = "{\"result\":{\"success\":[{\"fixture_key\":1}],\"error\":[{\"fixture_key\":2}]},\"extra\":null}";
        for (String code : new String[]{"0", "-1"}) {
            String raw = envelope(code, parameter);
            local(200, raw, client -> {
                com.lixin.capability.digiwin.e10.response.E10GatewayResponse received =
                        new OapiMoGateway(client).mo().query(new E10QueryRequest());
                assertTrue(received.isHttpSuccess());
                assertFalse(received.requireBusinessResponse().isSuccess());
                E10Exception e = received.getFailure().get();
                assertEquals("0".equals(code) ? E10Exception.Reason.RESULT_ERROR : E10Exception.Reason.EXECUTION, e.getReason());
                assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, e.getResponse().getItemStatus());
                assertEquals("0".equals(code) ? E10Response.ExecutionStatus.SUCCESS : E10Response.ExecutionStatus.FAILURE,
                        e.getResponse().getExecutionStatus());
                assertFalse(e.getResponse().isSuccess());
                assertEquals(raw, e.getRawResponse());
                assertEquals(code, e.getResponse().getExecution().getCode());
                assertTrue(e.getResponse().getParameter().path("extra").isNull());
            });
        }
    }

    @Test void moGatewayPreservesHttpErrorPriority() {
        local(503, "not json", client -> {
            com.lixin.capability.digiwin.e10.response.E10GatewayResponse received =
                    new OapiMoGateway(client).moReceipt().query(new E10QueryRequest());
            assertFalse(received.isHttpSuccess());
            assertFalse(received.getBusinessResponse().isPresent());
            E10Exception e = received.getFailure().get();
            assertSame(e, assertThrows(E10Exception.class, received::requireBusinessResponse));
            assertEquals(E10Exception.Reason.HTTP_STATUS, e.getReason());
            assertEquals(Integer.valueOf(503), e.getHttpStatus());
            assertEquals("not json", e.getRawResponse());
        });
    }

    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }

    private static void local(int status, String raw, Consumer<E10OapiClient> action) {
        HttpServer server;
        try { server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); }
        catch (java.io.IOException e) { throw new AssertionError(e); }
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/fixture", exchange -> {
            try {
                calls.incrementAndGet();
                // Drain this small synthetic request so normal keep-alive handling is exercised.
                byte[] buffer = new byte[1024];
                while (exchange.getRequestBody().read(buffer) != -1) { }
                byte[] response = raw.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, response.length);
                exchange.getResponseBody().write(response);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).build()) {
            action.accept(client);
            assertEquals(1, calls.get(), "Gateway never retries");
        } finally { server.stop(0); }
    }
}
