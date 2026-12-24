package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10BusinessResponse;
import com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse;
import com.lixin.capability.digiwin.e10.response.E10OperationBusinessResponse;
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
                E10BusinessResponse query = invoke(leaf, "query", queryParameter(), entries);
                String key = documentKey(query);
                Class<?> input = Arrays.stream(leaf.getClass().getDeclaredMethods())
                        .filter(m -> m.getName().equals("read") && m.getParameterTypes()[0] != List.class)
                        .findFirst().get().getParameterTypes()[0];
                List<com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition> keys =
                        JSON.getDeserializationConfig().introspect(JSON.constructType(input)).findProperties();
                if (key != null && keys.size() == 1 && "doc_no".equals(keys.get(0).getName())) {
                    Object read = JSON.treeToValue(JSON.createObjectNode().put("doc_no", key), input);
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
        return E10QueryRequest.builder().pageSize(1).build();
    }

    private E10BusinessResponse invoke(Object leaf, String operation, Object request, ArrayNode entries) throws Exception {
        if (!"query".equals(operation) && !"read".equals(operation)) throw new AssertionError("Read-only operation required");
        if (++calls > MAX_CALLS) throw new AssertionError("Read budget exceeded");
        Class<?> requestType = request.getClass();
        java.lang.reflect.Method method = leaf.getClass().getMethod(operation, requestType);
        com.lixin.capability.digiwin.e10.gateway.E10OapiOperation op = method.getAnnotation(
                com.lixin.capability.digiwin.e10.gateway.E10OapiOperation.class);
        if (!"OAPI_MO".equals(op.group()) || (!"Query".equals(op.operation()) && !"Read".equals(op.operation())))
            throw new AssertionError("MO Query/Read allowlist required");
        ObjectNode item = entries.addObject();
        item.put("type", op.type()); item.put("operation", op.operation()); item.put("service", op.serviceName());
        E10BusinessResponse result;
        try { result = (E10BusinessResponse) method.invoke(leaf, request); }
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
        item.put("http", result.getHttpStatus()); item.put("httpSuccess", true);
        item.put("reason", "NONE"); item.put("outcome", "RESPONSE_RECEIVED");
        item.put("businessAvailable", true);
        item.put("executionCode", E10OapiLiveReadIT.safeCode(result.getExecution().getCode()));
        item.put("executionStatus", E10Response.ExecutionStatus.SUCCESS.name());
        item.put("itemStatus", result.getItemStatus().name());
        item.put("businessSuccess", true);
        snapshotParameter(item, successParameter(result));
        System.out.println("E10_MO_PROBE type=" + op.type() + " operation=" + op.operation()
                + " http=" + result.getHttpStatus() + " businessSuccess=true");
        return result;
    }

    private static void snapshot(ObjectNode item, E10Response response) {
        item.put("businessAvailable", true);
        item.put("executionCode", E10OapiLiveReadIT.safeCode(response.getExecution().getCode()));
        item.put("executionStatus", response.getExecutionStatus().name());
        item.put("itemStatus", response.getItemStatus().name());
        item.put("businessSuccess", response.isSuccess());
        snapshotParameter(item, response.getParameter());
    }

    // Test-only schema input from the actual row snapshots. Never used as a raw HTTP response.
    private static ObjectNode successParameter(E10BusinessResponse result) {
        ObjectNode parameter = (ObjectNode) result.getMetadata();
        if (result instanceof E10QueryBusinessResponse) {
            parameter.set("rows", JSON.valueToTree(((E10QueryBusinessResponse<?>) result).getRows()));
        } else {
            ((ObjectNode) parameter.get("result")).set("success",
                    JSON.valueToTree(((E10OperationBusinessResponse<?>) result).getRecords()));
        }
        return parameter;
    }

    private static void snapshotParameter(ObjectNode item, JsonNode parameter) {
        if (parameter.path("rows").isArray()) item.put("rows", parameter.path("rows").size());
        if (parameter.path("result").path("success").isArray()) item.put("successItems", parameter.path("result").path("success").size());
        if (parameter.path("result").path("error").isArray()) item.put("errorItems", parameter.path("result").path("error").size());
        ObjectNode schema = JSON.createObjectNode();
        schema(schema, parameter, 0, new int[]{0});
        item.set("parameterSchema", schema);
    }

    /** Exact key values exist in memory only. Only single doc_no locators are probed. */
    private static String documentKey(E10BusinessResponse result) {
        if (!(result instanceof E10QueryBusinessResponse)) return null;
        JsonNode rows = successParameter(result).path("rows");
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
