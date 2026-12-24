package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.gateway.E10OapiOperation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class E10OapiMoReadProbeSafetyTest {
    @Test void onlyElevenTypesAndQueryReadCanBeSelected() throws Exception {
        assertEquals(11, E10OapiMoReadProbeIT.ACCESSORS.size());
        assertEquals(22, E10OapiMoReadProbeIT.MAX_CALLS);
        for (String accessor : E10OapiMoReadProbeIT.ACCESSORS) {
            Class<?> type = OapiMoGateway.class.getMethod(accessor).getReturnType();
            int readOperations = 0;
            for (java.lang.reflect.Method method : type.getDeclaredMethods()) {
                E10OapiOperation op = method.getAnnotation(E10OapiOperation.class);
                if ("query".equals(method.getName()) || "read".equals(method.getName())) {
                    assertEquals("OAPI_MO", op.group());
                    assertTrue(op.operation().equals("Query") || op.operation().equals("Read"));
                    if (method.getParameterTypes()[0] != java.util.List.class) readOperations++;
                }
            }
            assertEquals(2, readOperations);
        }
        assertEquals(1, E10OapiMoReadProbeIT.queryParameter().toParameterNode().get("page_size").intValue());
        assertEquals(1, E10OapiMoReadProbeIT.queryParameter().toParameterNode().get("page_no").intValue());
    }

    @Test void schemaRetainsOnlyNamesAndTypesNeverValuesOrRemoteDiagnostics() throws Exception {
        ObjectMapper json = new ObjectMapper();
        ObjectNode schema = json.createObjectNode();
        E10OapiMoReadProbeIT.schema(schema, json.readTree("{\"rows\":[{\"doc_no\":\"PRIVATE_DOC\","
                + "\"qty\":1234567,\"nested\":[true,null],\"stack\":\"PRIVATE_STACK\"}]}"), 0, new int[]{0});
        assertFalse(schema.toString().contains("PRIVATE_DOC"));
        assertFalse(schema.toString().contains("1234567"));
        assertFalse(schema.toString().contains("PRIVATE_STACK"));
        assertTrue(schema.path("properties").path("rows").path("items").path("properties").has("doc_no"));
    }
}
