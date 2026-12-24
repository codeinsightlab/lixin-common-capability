package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class E10GatewayRequestTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test void queryUsesExplicitAliasesAndDoesNotAutofillProjects() {
        E10QueryRequest request = E10QueryRequest.builder().pageSize(5).build();
        JsonNode node = json.valueToTree(request);
        assertEquals(6, node.size());
        assertTrue(node.path("page_size").isInt());
        assertEquals(5, node.path("page_size").intValue());
        assertTrue(node.path("is_get_schema").isBoolean());
        assertFalse(node.path("is_get_schema").booleanValue());
        assertFalse(node.has("pageSize"));
        assertFalse(node.has("queryProjectID"));
        assertFalse(node.has("dataExchangeProjectID"));
        assertTrue(json.valueToTree(new E10DataKeysRequest()).isEmpty());
        assertTrue(json.valueToTree(new E10DataRequest()).isEmpty());
    }

    @Test void projectIdAliasesPreserveCapitalIDUnderExternalNamingStrategies() {
        E10QueryRequest query = E10QueryRequest.builder().queryProjectId("fixture-query").build();
        ObjectMapper external = new ObjectMapper().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        JsonNode q = external.valueToTree(query);
        assertEquals("fixture-query", q.path("queryProjectID").asText());
        assertEquals(7, q.size());
        E10DataKeysRequest keys = new E10DataKeysRequest();
        keys.setDataExchangeProjectId("fixture-exchange");
        assertEquals("fixture-exchange", external.valueToTree(keys).path("dataExchangeProjectID").asText());
    }

    @Test void nestedPayloadAndExplicitNullRemainJsonWithoutGuessedBusinessProperties() throws Exception {
        ObjectNode original = (ObjectNode) json.readTree("{\"unmodeled_wire_field\":[true,null,\"中文\"],\"optional\":null}");
        E10DataRequest request = new E10DataRequest();
        request.setDatas(original);
        original.put("changed", true);
        ((ObjectNode) request.getDatas()).put("getter_changed", true);
        JsonNode body = json.valueToTree(request);
        assertEquals(1, body.size());
        assertFalse(body.path("datas").has("changed"));
        assertFalse(body.path("datas").has("getter_changed"));
        assertTrue(body.path("datas").path("optional").isNull());
        assertEquals("中文", body.path("datas").path("unmodeled_wire_field").get(2).asText());
        request.setDatas(NullNode.instance);
        assertTrue(json.valueToTree(request).has("datas"));
        assertTrue(json.valueToTree(request).path("datas").isNull());
        request.setDatas(null);
        assertFalse(json.valueToTree(request).has("datas"));
    }

    @Test void deserializesAliasesToCamelCaseProperties() throws Exception {
        E10QueryRequest request = json.readValue("{\"queryProjectID\":\"fixture\",\"page_size\":5,"
                + "\"is_get_count\":false,\"conditions\":[]}", E10QueryRequest.class);
        JsonNode body = request.toParameterNode();
        assertEquals("fixture", body.path("queryProjectID").textValue());
        assertEquals(5, body.path("page_size").intValue());
        assertTrue(body.path("is_get_count").isBoolean());
        assertFalse(body.path("is_get_count").booleanValue());
        assertTrue(body.path("conditions").isArray());
        assertEquals(body, json.readValue(body.toString(), E10QueryRequest.class).toParameterNode());
    }

    @Test void rejectsNullAndCrossOperationFieldsBeforeAnyNetwork() throws Exception {
        try (E10OapiClient client = fixtureClient()) {
            OapiMoGateway gateway = new OapiMoGateway(client);
            assertInvalid(assertThrows(E10Exception.class, () -> gateway.mo().query(null)));
            assertThrows(NoSuchMethodException.class, () -> E10QueryRequest.Builder.class
                    .getMethod("dataExchangeProjectId", String.class));
            assertThrows(NoSuchMethodException.class, () -> E10DataKeysRequest.class.getMethod("setPageSize", Integer.class));
            assertThrows(com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException.class,
                    () -> json.readValue("{\"dataExchangeProjectID\":\"unexpected\"}", E10QueryRequest.class));
            assertInvalid(assertThrows(E10Exception.class, () -> gateway.mo().read(java.util.Collections.singletonList(null))));
            E10DataKeysRequest keys = new E10DataKeysRequest() {
                @com.fasterxml.jackson.annotation.JsonProperty("page_size") public int pageSize() { return 5; }
            };
            assertInvalid(assertThrows(E10Exception.class, () -> new com.lixin.capability.digiwin.e10.gateway.OapiCpGateway(client).mds().read(keys)));
        }
    }

    @Test void validatesClientConfigurationAndLeavesOwnershipWithCaller() {
        E10Exception missing = assertThrows(E10Exception.class, () -> new OapiMoGateway(null));
        assertEquals(E10Exception.Reason.CONFIGURATION, missing.getReason());
        try (E10OapiClient client = fixtureClient()) {
            OapiMoGateway first = new OapiMoGateway(client);
            OapiMoGateway second = new OapiMoGateway(client);
            assertEquals("OAPI_MO", first.getGroup());
            assertEquals("OAPI_MO", second.getGroup());
            client.close();
            E10Exception closed = assertThrows(E10Exception.class, () -> first.mo().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.CLOSED, closed.getReason());
        }
    }

    private E10OapiClient fixtureClient() {
        return E10OapiClient.builder().endpoint("http://127.0.0.1:1/not-sent")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).build();
    }

    private void assertInvalid(E10Exception e) {
        assertEquals(E10Exception.Reason.INVALID_REQUEST, e.getReason());
        assertEquals(E10Exception.Outcome.NOT_SENT, e.getOutcome());
        assertNull(e.getHttpStatus());
        assertNull(e.getRawResponse());
    }
}
