package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10DataKeysRequest;
import com.lixin.capability.digiwin.e10.request.E10DocumentKey;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.response.mo.MoQueryRow;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic data tests for schema-only live observations; never contact ERP. */
class E10MoObservedResponseTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void all273ObservedAliasesAndTypesRoundTripWithSyntheticValues() throws Exception {
        JsonNode report = JSON.readTree(E10GatewayCatalogTest.root().resolve("scripts/e10-mo-read-observed-schema.json").toFile());
        int models = 0, fields = 0;
        for (JsonNode entry : report.path("entries")) {
            if (!"Query".equals(entry.path("operation").asText()) || entry.path("rows").asInt() == 0) continue;
            String stem = entry.path("type").asText().substring("OAPI_MO_".length());
            StringBuilder cls = new StringBuilder();
            for (String token : stem.toLowerCase(java.util.Locale.ROOT).split("_"))
                cls.append(Character.toUpperCase(token.charAt(0))).append(token.substring(1));
            Class<?> rowClass = Class.forName("com.lixin.capability.digiwin.e10.response.mo." + cls + "QueryRow");
            ObjectNode fixture = JSON.createObjectNode();
            JsonNode properties = entry.path("parameterSchema").path("properties").path("rows").path("items").path("properties");
            java.util.Iterator<String> names = properties.fieldNames();
            Set<String> aliases = new HashSet<>();
            while (names.hasNext()) {
                String alias = names.next(); aliases.add(alias); fields++;
                String type = properties.path(alias).path("types").get(0).asText();
                switch (type) {
                    case "STRING": fixture.put(alias, "fixture中文"); break;
                    case "BOOLEAN": fixture.put(alias, false); break;
                    case "INTEGER": fixture.put(alias, new BigInteger("9999999999999999999999999")); break;
                    case "DECIMAL": fixture.put(alias, new BigDecimal("12.34")); break;
                    default: fail("Unreviewed observed field type");
                }
            }
            Object record = JSON.treeToValue(fixture, rowClass);
            assertEquals(fixture, JSON.valueToTree(record));
            Set<String> declared = new HashSet<>();
            for (java.lang.reflect.Field field : rowClass.getDeclaredFields()) {
                JsonProperty annotation = field.getAnnotation(JsonProperty.class);
                assertNotNull(annotation);
                assertTrue(field.getName().matches("[a-z][A-Za-z0-9]*"));
                declared.add(annotation.value());
            }
            assertEquals(aliases, declared, rowClass.getSimpleName());
            ((ObjectNode) ((E10ObservedRecord) record).getSource()).removeAll();
            assertEquals(fixture, ((E10ObservedRecord) record).getSource());
            models++;
        }
        assertEquals(6, models); assertEquals(273, fields);
    }

    @Test void confirmedApproveDeleteDocumentKeyUsesUppercaseExternalAlias() {
        JsonNode key = JSON.valueToTree(new E10DocumentKey("fixture-document"));
        assertEquals(1, key.size());
        assertEquals("fixture-document", key.path("DOC_NO").asText());
        assertFalse(key.has("docNo")); assertFalse(key.has("doc_no"));
        E10DataKeysRequest request = new E10DataKeysRequest();
        request.setDataKeys(JSON.createArrayNode().add(key));
        assertEquals(key, JSON.valueToTree(request).path("data_keys").get(0));
        // Serialization only: no approve/delete call is made.
    }

    @Test void typedMoQueryRetainsUnknownFieldsAndIndependentSnapshots() throws Exception {
        local(200, envelope("{\"rows\":[{\"doc_no\":\"fixture\",\"unknown\":null}]}"), client -> {
            E10QueryBusinessResponse<MoQueryRow> response = new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build());
            assertEquals("0", response.getExecution().getCode());
            MoQueryRow row = response.getRows().get(0);
            assertEquals("fixture", row.getDocNo());
            assertTrue(row.getSource().path("unknown").isNull());
            assertThrows(UnsupportedOperationException.class, () -> response.getRows().clear());
        });
    }

    @Test void hiddenQueryColumnsRemainAccessibleOnlyThroughTheOriginalRow() throws Exception {
        assertThrows(NoSuchMethodException.class, () -> MoQueryRow.class.getMethod("getWarehouseNo"));
        assertThrows(NoSuchMethodException.class, () -> MoQueryRow.class.getMethod("getRequiredQty"));
        String body = "{\"rows\":[{\"warehouse_no\":\"fixture\",\"required_qty\":12.5,\"lot_no\":null},{}]}";
        local(200, envelope(body), client -> {
            E10QueryBusinessResponse<MoQueryRow> result = new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build());
            MoQueryRow first = result.getRows().get(0);
            JsonNode source = first.getSource();
            assertEquals("fixture", source.get("warehouse_no").textValue());
            assertEquals(new BigDecimal("12.5"), source.get("required_qty").decimalValue());
            assertTrue(source.get("lot_no").isNull());
            assertNull(result.getRows().get(1).getSource().get("lot_no"));
            assertEquals(source, JSON.valueToTree(first));
        });
    }

    @Test void typedMoBusinessFailureDoesNotRequireSuccessfulRows() throws Exception {
        local(200, envelope("{\"result\":{\"error\":[{\"message\":\"fixture\"}]}}"), client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.RESULT_ERROR, error.getReason());
            assertEquals(E10Response.ItemStatus.ALL_FAILED, error.getResponse().getItemStatus());
            assertFalse(error.getResponse().getParameter().has("rows"));
        });
    }

    @Test void typedMoProtocolErrorPreservesReceivedResponse() throws Exception {
        String raw = envelope("{\"rows\":[{\"doc_no\":12}]}" );
        local(200, raw, client -> {
            E10Exception failure = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.PROTOCOL, failure.getReason());
            assertEquals(Integer.valueOf(200), failure.getHttpStatus());
            assertEquals(raw, failure.getRawResponse()); assertNotNull(failure.getResponse());
        });
    }

    @Test void typedMoHttpFailureHasNoBusinessLayer() throws Exception {
        local(503, "fixture failure", client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.HTTP_STATUS, error.getReason());
            assertEquals(503, error.getHttpStatus().intValue());
        });
    }

    private static String envelope(String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"0\"},\"parameter\":" + parameter + "}}";
    }
    private static void local(int status, String raw, Consumer<E10OapiClient> action) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/fixture", exchange -> {
            try {
                calls.incrementAndGet(); JSON.readTree(exchange.getRequestBody());
                byte[] body = raw.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, body.length); exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).requestTimeoutMillis(3000).build()) {
            action.accept(client); assertEquals(1, calls.get());
        } finally { server.stop(0); }
    }
}
