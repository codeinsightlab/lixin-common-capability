package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Explicitly selected, opt-in, single read. Never included by default Surefire naming. */
@EnabledIfEnvironmentVariable(named = "E10_IT_ENABLED", matches = "true")
class E10OapiLiveReadIT {
    static final String TARGET = "http://192.168.18.36:8014/External";
    static final String SERVICE = "e10.oapi.picking.return.list.data.query.get";

    @Test
    void readsOnlyFirstPageOnce() {
        long start = System.nanoTime();
        try (E10OapiClient client = configuredClient(System.getenv())) {
            // Candidate body authorized by the Phase 2 task; not an official schema claim.
            E10Response response = client.execute(SERVICE, candidateParameter());
            printExecution(response);
            JsonNode rows = response.getParameter().path("rows");
            check(rows.isArray(), "Protocol: parameter.rows must be an array");
            check(rows.size() <= 5, "Protocol: rows exceeded requested page size");
            check("0".equals(response.getExecution().getCode()), "OAPI: execution is not successful");

            ObjectMapper json = new ObjectMapper()
                    .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true))
                    .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
            JsonNode rawStd = json.readTree(response.getRawResponse()).path("std_data");
            check(rawStd.path("parameter").equals(response.getParameter()),
                    "Protocol: parameter tree was changed");
            E10Execution execution = response.getExecution();
            check(equalText(rawStd.path("execution"), "sql_code", execution.getSqlCode())
                    && equalText(rawStd.path("execution"), "description", execution.getDescription())
                    && equalText(rawStd.path("execution"), "token_id", execution.getTokenId()),
                    "Protocol: execution fields were changed");
            int objects = 0;
            for (JsonNode row : rows) if (row.isObject()) objects++;
            // No business values, identity, digest, remote messages or token_id in test output.
            System.out.println("E10_LIVE_READ http=" + response.getHttpStatus()
                    + " elapsedMs=" + elapsed(start) + " execution=0 rows=" + rows.size()
                    + " objectRows=" + objects + " parameterPreserved=true executionPreserved=true");
        } catch (E10Exception e) {
            if (e.getResponse() != null) printExecution(e.getResponse());
            // Deliberately detach sensitive causes/rawResponse from Surefire's failure report.
            throw new AssertionError("E10_LIVE_READ reason=" + e.getReason() + " outcome=" + e.getOutcome()
                    + " http=" + e.getHttpStatus() + " elapsedMs=" + elapsed(start)
                    + " causeType=" + (e.getCause() == null ? "none" : e.getCause().getClass().getSimpleName()));
        } catch (Exception e) {
            throw new AssertionError("E10_LIVE_READ localFailure=" + e.getClass().getSimpleName()
                    + " elapsedMs=" + elapsed(start));
        }
    }

    private static void printExecution(E10Response response) {
        E10Execution e = response.getExecution();
        System.out.println("E10_LIVE_METADATA http=" + response.getHttpStatus()
                + " executionCode=" + safeCode(e.getCode()) + " sqlCode=" + safeCode(e.getSqlCode())
                + " description=" + ("执行成功".equals(e.getDescription()) ? "SUCCESS_TEXT" : "WITHHELD")
                + " tokenIdPresent=" + (e.getTokenId() != null));
    }

    static String safeCode(String value) {
        if (value == null) return "MISSING";
        if (value.isEmpty()) return "EMPTY";
        return value.matches("-?[0-9]{1,12}") ? value : "WITHHELD";
    }

    static E10OapiClient configuredClient(Map<String, String> env) {
        check("true".equals(env.get("E10_IT_ENABLED")), "Configuration: E10_IT_ENABLED must be true");
        check(TARGET.equals(required(env, "ENDPOINT", false)), "Configuration: endpoint is outside this task");
        E10Host host = new E10Host(required(env, "HOST_VER", false), required(env, "HOST_PROD", false),
                required(env, "HOST_TIMEZONE", false), required(env, "HOST_IP", false),
                required(env, "HOST_ID", true), required(env, "HOST_LANG", false), required(env, "HOST_ACCT", false));
        E10Service service = new E10Service(required(env, "SERVICE_PROD", false),
                required(env, "SERVICE_IP", false), required(env, "SERVICE_ID", false));
        return E10OapiClient.builder().endpoint(TARGET).host(host).service(service)
                .connectTimeoutMillis(3000).connectionRequestTimeoutMillis(3000)
                .responseTimeoutMillis(10000).requestTimeoutMillis(15000)
                .maxConnections(1).maxResponseBytes(1024 * 1024).build();
    }

    static ObjectNode candidateParameter() {
        ObjectNode node = new ObjectMapper().createObjectNode();
        node.put("pageSize", 5).put("pageNo", 1).put("isGetSchema", false).put("isGetCount", false);
        node.putArray("conditions");
        node.putArray("orders");
        return node;
    }

    private static String required(Map<String, String> env, String suffix, boolean emptyAllowed) {
        String key = "E10_IT_" + suffix;
        String value = env.get(key);
        check(value != null && (emptyAllowed || !value.trim().isEmpty()), "Configuration: missing " + key);
        return value; // Keep exact confirmed strings; never trim, infer, or append a suffix.
    }

    private static boolean equalText(JsonNode node, String key, String value) {
        JsonNode field = node.get(key);
        return field == null || field.isNull() ? value == null : field.isTextual() && field.textValue().equals(value);
    }

    private static long elapsed(long start) { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start); }
    private static void check(boolean condition, String safeMessage) {
        if (!condition) throw new AssertionError(safeMessage);
    }
}
