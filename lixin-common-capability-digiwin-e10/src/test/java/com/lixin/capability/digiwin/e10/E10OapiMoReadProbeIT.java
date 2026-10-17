package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10DataKeysRequest;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10GatewayResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** Explicit one-round read probe: at most 11 Query + 11 Read; no write operation can be selected. */
@EnabledIfEnvironmentVariable(named = "E10_MO_IT_ENABLED", matches = "true")
class E10OapiMoReadProbeIT {
    static final int MAX_CALLS = 22;
    static final List<String> ACCESSORS = java.util.Collections.unmodifiableList(Arrays.asList(
            "mo", "moChange", "moReceipt", "sfDataCollect", "issueReceipt", "materialShift",
            "moReceiptRequistion", "issueReceiptReq", "moReceiptToIssue", "moSplit", "mfgQcResult"));
    private static final ObjectMapper JSON = new ObjectMapper();
    private int calls;

    @Test void probeReadOnlyOncePerService() throws Exception {
        if (!"true".equals(System.getenv("E10_IT_ENABLED"))) throw new AssertionError("Explicit E10 IT opt-in required");
        ObjectNode report = JSON.createObjectNode();
        report.put("observedAt", Instant.now().toString());
        report.put("configurationSource", "ktg-mes/application-dev.yml:oapi.YWMS");
        report.put("maxCalls", MAX_CALLS);
        ArrayNode entries = report.putArray("entries");
        try (E10OapiClient client = E10OapiLiveReadIT.configuredClient(System.getenv())) {
            OapiMoGateway group = new OapiMoGateway(client);
            for (String accessor : ACCESSORS) {
                Object leaf = group.getClass().getMethod(accessor).invoke(group);
                E10GatewayResponse query = invoke(leaf, "query", queryParameter(), entries);
                String key = documentKey(query);
                if (key != null) {
                    E10DataKeysRequest read = new E10DataKeysRequest();
                    read.setDataKeys(JSON.createArrayNode().add(JSON.createObjectNode().put("DOC_NO", key)));
                    invoke(leaf, "read", read, entries);
                } else {
                    ObjectNode skipped = entries.addObject();
                    skipped.put("type", type(leaf)); skipped.put("operation", "Read");
                    skipped.put("state", "NOT_CALLED_NO_CONFIRMED_QUERY_KEY");
                }
                // Write only schema and fixed status metadata; a failed later call cannot erase prior evidence.
                report.put("calls", calls);
                save(report);
            }
        } catch (Exception e) {
            // Do not attach remote causes, identity or raw response to Surefire reports.
            report.put("localFailureClass", e.getClass().getSimpleName());
            report.put("calls", calls); save(report);
            throw new AssertionError("MO read probe stopped; see sanitized metadata only");
        }
        System.out.println("E10_MO_READ_PROBE calls=" + calls + " budget=" + MAX_CALLS + " writes=0 rawPersisted=false");
    }

    static E10QueryRequest queryParameter() {
        E10QueryRequest request = new E10QueryRequest();
        request.setPageSize(1); request.setPageNo(1);
        request.setIsGetSchema(false); request.setIsGetCount(false);
        request.setConditions(JSON.createArrayNode()); request.setOrders(JSON.createArrayNode());
        return request;
    }

    private E10GatewayResponse invoke(Object leaf, String operation, Object request, ArrayNode entries) throws Exception {
        if (!"query".equals(operation) && !"read".equals(operation)) throw new AssertionError("Read-only operation required");
        if (++calls > MAX_CALLS) throw new AssertionError("Read budget exceeded");
        Class<?> requestType = "query".equals(operation) ? E10QueryRequest.class : E10DataKeysRequest.class;
        java.lang.reflect.Method method = leaf.getClass().getMethod(operation, requestType);
        com.lixin.capability.digiwin.e10.gateway.E10OapiOperation op = method.getAnnotation(
                com.lixin.capability.digiwin.e10.gateway.E10OapiOperation.class);
        if (!"OAPI_MO".equals(op.group()) || (!"Query".equals(op.operation()) && !"Read".equals(op.operation())))
            throw new AssertionError("MO Query/Read allowlist required");
        ObjectNode item = entries.addObject();
        item.put("type", op.type()); item.put("operation", op.operation()); item.put("service", op.serviceName());
        E10GatewayResponse result;
        try { result = (E10GatewayResponse) method.invoke(leaf, request); }
        catch (InvocationTargetException wrapped) {
            if (!(wrapped.getCause() instanceof E10Exception)) throw new IllegalStateException("Unexpected local probe failure");
            E10Exception e = (E10Exception) wrapped.getCause();
            item.put("reason", e.getReason().name()); item.put("outcome", e.getOutcome().name());
            if (e.getHttpStatus() != null) item.put("http", e.getHttpStatus());
            if (e.getResponse() != null) snapshot(item, e.getResponse());
            else item.put("businessAvailable", false);
            System.out.println("E10_MO_PROBE type=" + op.type() + " operation=" + op.operation()
                    + " reason=" + e.getReason() + " outcome=" + e.getOutcome());
            return null;
        }
        item.put("http", result.getHttpStatus()); item.put("httpSuccess", result.isHttpSuccess());
        if (result.getFailure().isPresent()) {
            item.put("reason", result.getFailure().get().getReason().name());
            item.put("outcome", result.getFailure().get().getOutcome().name());
        } else { item.put("reason", "NONE"); item.put("outcome", "RESPONSE_RECEIVED"); }
        if (result.getBusinessResponse().isPresent()) snapshot(item, result.getTransportResponse());
        else item.put("businessAvailable", false);
        System.out.println("E10_MO_PROBE type=" + op.type() + " operation=" + op.operation()
                + " http=" + result.getHttpStatus() + " businessSuccess=" + result.isSuccess());
        return result;
    }

    private static void snapshot(ObjectNode item, E10Response response) {
        item.put("businessAvailable", true);
        item.put("executionCode", E10OapiLiveReadIT.safeCode(response.getExecution().getCode()));
        item.put("executionStatus", response.getExecutionStatus().name());
        item.put("itemStatus", response.getItemStatus().name());
        item.put("businessSuccess", response.isSuccess());
        JsonNode parameter = response.getParameter();
        if (parameter.path("rows").isArray()) item.put("rows", parameter.path("rows").size());
        if (parameter.path("result").path("success").isArray()) item.put("successItems", parameter.path("result").path("success").size());
        if (parameter.path("result").path("error").isArray()) item.put("errorItems", parameter.path("result").path("error").size());
        ObjectNode schema = JSON.createObjectNode();
        schema(schema, parameter, 0, new int[]{0});
        item.set("parameterSchema", schema);
    }

    /** Exact key values exist in memory only. DOC_NO is a read candidate based on ktg-mes serialization. */
    private static String documentKey(E10GatewayResponse result) {
        if (result == null || !result.isSuccess()) return null;
        JsonNode rows = result.getParameter().path("rows");
        if (!rows.isArray() || rows.size() != 1 || !rows.get(0).isObject()) return null;
        for (String alias : new String[]{"DOC_NO", "doc_no", "docNo"}) {
            JsonNode key = rows.get(0).path(alias);
            if (key.isTextual() && !key.textValue().isEmpty() && key.textValue().length() <= 256) return key.textValue();
        }
        return null;
    }

    /** Type-only observations; no string/numeric/boolean values, enum samples, key values or stack retained. */
    static void schema(ObjectNode target, JsonNode value, int depth, int[] visited) {
        if (++visited[0] > 100000 || depth > 16) { target.put("truncated", true); return; }
        ArrayNode types = target.has("types") ? (ArrayNode) target.get("types") : target.putArray("types");
        String kind = value.getNodeType().name();
        if (value.isIntegralNumber()) kind = "INTEGER";
        else if (value.isFloatingPointNumber()) kind = "DECIMAL";
        boolean present = false;
        for (JsonNode t : types) if (kind.equals(t.asText())) present = true;
        if (!present) types.add(kind);
        if (value.isObject()) {
            ObjectNode properties = target.has("properties") ? (ObjectNode) target.get("properties") : target.putObject("properties");
            java.util.Iterator<String> fields = value.fieldNames();
            while (fields.hasNext()) {
                String key = fields.next();
                if (!key.matches("[A-Za-z_][A-Za-z0-9_]{0,100}")) { target.put("unmodeledKeys", true); continue; }
                ObjectNode field = properties.has(key) ? (ObjectNode) properties.get(key) : properties.putObject(key);
                schema(field, value.get(key), depth + 1, visited);
            }
        } else if (value.isArray()) {
            ObjectNode elements = target.has("items") ? (ObjectNode) target.get("items") : target.putObject("items");
            for (JsonNode element : value) schema(elements, element, depth + 1, visited);
        }
    }

    private static String type(Object leaf) {
        return leaf.getClass().getAnnotation(com.lixin.capability.digiwin.e10.gateway.E10OapiType.class).type();
    }
    private static void save(ObjectNode report) throws Exception {
        Path target = Paths.get("target/e10-mo-read-probe-schema.json");
        Files.createDirectories(target.getParent());
        JSON.writerWithDefaultPrettyPrinter().writeValue(target.toFile(), report);
    }
}
