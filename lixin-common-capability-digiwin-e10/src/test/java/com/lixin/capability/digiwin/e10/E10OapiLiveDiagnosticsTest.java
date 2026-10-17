package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Replays only synthetic descriptions through the real client and a loopback HTTP server. */
class E10OapiLiveDiagnosticsTest {
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicReference<String> reply = new AtomicReference<>();
    private final AtomicReference<JsonNode> request = new AtomicReference<>();
    private final AtomicInteger hits = new AtomicInteger();
    private HttpServer server;
    private E10OapiClient client;

    @BeforeEach void startLoopbackOnly() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fixture", exchange -> {
            hits.incrementAndGet();
            try {
                request.set(json.readTree(exchange.getRequestBody()));
                byte[] bytes = reply.get().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally {
                exchange.close();
            }
        });
        server.start();
        // The live configuredClient/real environment is never consulted by these tests.
        client = E10OapiClient.builder().endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture-product", "+8", "127.0.0.1", "", "zh_CN", "fixture-account"))
                .service(new E10Service("E10", "fixture-node", "fixture-ledger_External"))
                .requestTimeoutMillis(3000).maxConnections(1).build();
    }

    @AfterEach void stop() {
        try { if (client != null) client.close(); }
        finally { if (server != null) server.stop(0); }
    }

    @Test void parameterRejectionRetainsStructuredFailure() throws Exception {
        E10Exception e = reject("模拟：查询参数不合法");
        String output = E10OapiLiveDiagnostics.failure(e, 17, enabledEnv());
        assertTrue(output.contains("description=SUMMARY_PARAMETER_REJECTION_MENTION"));
        assertTrue(output.contains("http=200 elapsedMs=17 reason=EXECUTION outcome=RESPONSE_RECEIVED"));
        assertTrue(output.contains("executionCode=-1 sqlCode=EMPTY"));
        assertTrue(output.contains("executionStatus=FAILURE itemStatus=NOT_APPLICABLE"));
        assertEquals("模拟：查询参数不合法", e.getResponse().getExecution().getDescription());
        assertEquals(1, hits.get());
    }

    @Test void permissionRejectionHasDifferentSafeSummary() throws Exception {
        String output = E10OapiLiveDiagnostics.failure(reject("模拟：接口访问权限不足"), 18, enabledEnv());
        assertTrue(output.contains("description=SUMMARY_PERMISSION_REJECTION_MENTION"));
        assertFalse(output.contains("PARAMETER_REJECTION"));
    }

    @Test void sensitiveTextNeverEscapesIncludingUnknownPeopleDocumentsAndObfuscation() throws Exception {
        String description = "模拟：查询参数不合法\n\r\t\u001b[31m\u202e"
                + " 192.168.99.77 http://192.168.99.77:8014/External?secret=fixture-secret"
                + " fixture-account fixture-ledger_External Token=fixture-token Key=fixture-key"
                + " Secret=fixture-secret Password=fixture-password [fd00::1234]"
                + " 员工张某 单据DOC-FIXTURE-123 t o k e n = obfuscated-value";
        String output = E10OapiLiveDiagnostics.failure(reject(description), 19, enabledEnv());
        for (String value : new String[]{"192.168", "http://", "fixture-account", "fixture-ledger", "fixture-token",
                "fixture-key", "fixture-secret", "fixture-password", "fd00", "张某", "DOC-FIXTURE", "obfuscated-value"}) {
            assertFalse(output.contains(value), "Sensitive fixture leaked");
        }
        assertFalse(output.matches("(?s).*[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}].*"));
        assertTrue(output.length() < 512);
    }

    @Test void oversizeDescriptionIsWithheldRatherThanTruncatedAndPrinted() throws Exception {
        StringBuilder large = new StringBuilder("模拟：查询参数不合法");
        while (large.length() <= E10OapiLiveDiagnostics.MAX_DESCRIPTION_INPUT) large.append("fixture-secret");
        String output = E10OapiLiveDiagnostics.failure(reject(large.toString()), 20, enabledEnv());
        assertTrue(output.contains("description=WITHHELD_OVERSIZE"));
        assertFalse(output.contains("fixture-secret"));
        assertTrue("WITHHELD_OVERSIZE".length() <= E10OapiLiveDiagnostics.MAX_DESCRIPTION_OUTPUT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"message\":\"查询参数不合法\",\"token\":\"fixture-token\"}",
            "HTTP/1.1 500\n查询参数不合法", "未知人员和单据 fixture-private"})
    void structuredOrUnclassifiedDescriptionsFailClosed(String description) throws Exception {
        String output = E10OapiLiveDiagnostics.failure(reject(description), 21, enabledEnv());
        assertTrue(output.contains("description=WITHHELD_"));
        assertFalse(output.contains("fixture-token"));
        assertFalse(output.contains("fixture-private"));
        assertFalse(output.contains("{\""));
    }

    @Test void knownIdentityCannotBeEchoedEvenIfItLooksLikeARecognizedMessage() throws Exception {
        Map<String, String> env = enabledEnv();
        env.put("E10_IT_HOST_ACCT", "查询参数不合法");
        String output = E10OapiLiveDiagnostics.failure(reject("查询参数不合法"), 22, env);
        assertTrue(output.contains("description=WITHHELD_UNCLASSIFIED"));
    }

    @Test void numericIdentityDoesNotLeakThroughSqlCode() throws Exception {
        setReply("-1", "模拟：接口访问权限不足");
        ObjectNode root = (ObjectNode) json.readTree(reply.get());
        ((ObjectNode) root.path("std_data").path("execution")).put("sql_code", "123456");
        reply.set(root.toString());
        E10Exception e = assertThrows(E10Exception.class,
                () -> client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter()));
        Map<String, String> env = enabledEnv();
        env.put("E10_IT_HOST_ACCT", "123456");
        String output = E10OapiLiveDiagnostics.failure(e, 23, env);
        assertTrue(output.contains("sqlCode=WITHHELD"));
        assertFalse(output.contains("123456"));
    }

    @Test void defaultDisabledAndDiagnosticFlagAloneDoNotExposeOrTriggerRequests() throws Exception {
        E10Exception e = reject("模拟：查询参数不合法 fixture-secret");
        for (String[] flags : new String[][]{{null, null}, {null, "true"}, {"true", null},
                {"true", "false"}, {"false", "true"}, {"TRUE", "true"}}) {
            Map<String, String> env = new HashMap<>();
            env.put("E10_IT_ENABLED", flags[0]);
            env.put("E10_IT_DIAGNOSTICS", flags[1]);
            assertFalse(E10OapiLiveDiagnostics.enabled(env));
            String output = E10OapiLiveDiagnostics.failure(e, 24, env);
            assertTrue(output.contains("description=WITHHELD"));
            assertFalse(output.contains("SUMMARY_PARAMETER"));
            assertFalse(output.contains("fixture-secret"));
        }
        assertEquals(1, hits.get(), "Formatting must not cause any HTTP");
        EnabledIfEnvironmentVariable condition = E10OapiLiveReadIT.class.getAnnotation(EnabledIfEnvironmentVariable.class);
        assertEquals("E10_IT_ENABLED", condition.named());
        assertEquals("true", condition.matches());
    }

    @Test void successfulEmptyQueryAndCandidateEnvelopeRemainUnchanged() throws Exception {
        setReply("0", "执行成功");
        ObjectNode root = (ObjectNode) json.readTree(reply.get());
        ((ObjectNode) root.path("std_data")).putObject("parameter").putArray("rows");
        reply.set(root.toString());
        E10Response response = client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter());
        assertTrue(response.isSuccess());
        assertTrue(response.getParameter().path("rows").isArray());
        assertEquals(0, response.getParameter().path("rows").size());
        assertFalse(response.getParameter().has("cnt"));
        String output = E10OapiLiveDiagnostics.success(response, 25, enabledEnv());
        assertTrue(output.contains("reason=NONE outcome=RESPONSE_RECEIVED executionCode=0"));
        assertTrue(output.contains("description=SUCCESS_TEXT indicators=NONE executionStatus=SUCCESS itemStatus=NOT_APPLICABLE"));
        assertEquals(E10OapiLiveReadIT.candidateParameter(), request.get().path("std_data").path("parameter"));
        assertFalse(request.get().path("std_data").path("parameter").has("std_data"));
        assertEquals(1, hits.get());
    }

    @Test void unavailableStructuredResponseDoesNotCauseRawExceptionLogging() {
        reply.set("not-json fixture-private");
        E10Exception e = assertThrows(E10Exception.class,
                () -> client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter()));
        String output = E10OapiLiveDiagnostics.failure(e, 26, enabledEnv());
        assertTrue(output.contains("reason=JSON_PARSE"));
        assertTrue(output.contains("executionStatus=UNAVAILABLE itemStatus=UNAVAILABLE"));
        assertFalse(output.contains("fixture-private"));
        assertFalse(output.contains("not-json"));
    }

    @Test void missingHttpStatusRemainsUnavailableWithoutDiagnosticFailure() {
        client.close();
        E10Exception e = assertThrows(E10Exception.class,
                () -> client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter()));
        String output = E10OapiLiveDiagnostics.failure(e, 27, enabledEnv());
        assertTrue(output.contains("http=null elapsedMs=27 reason=CLOSED outcome=NOT_SENT"));
        assertTrue(output.contains("executionStatus=UNAVAILABLE itemStatus=UNAVAILABLE"));
        assertEquals(0, hits.get());
    }

    @Test void allowlistedIndicatorsPreserveNoRemoteSubstrings() throws Exception {
        String output = E10OapiLiveDiagnostics.failure(reject(
                "模拟：服务不存在，queryProjectID参数必填。fixture-account fixture-private-person DOC-PRIVATE"), 29, enabledEnv());
        assertTrue(output.contains("indicators=NOT_FOUND,SERVICE,PARAMETER,REQUIRED,QUERY_PROJECT_ID"));
        assertFalse(output.contains("fixture-private"));
        assertFalse(output.contains("DOC-PRIVATE"));
        Map<String, String> env = enabledEnv();
        env.put("E10_IT_DIAGNOSTICS", "false");
        assertTrue(E10OapiLiveDiagnostics.failure(reject("服务不存在"), 30, env).contains("indicators=WITHHELD"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1"})
    void itemPartialSuccessAndOverallFailureRemainIndependentInDiagnostics(String code) throws Exception {
        setReply(code, "模拟：接口访问权限不足");
        ObjectNode root = (ObjectNode) json.readTree(reply.get());
        ObjectNode result = ((ObjectNode) root.path("std_data")).putObject("parameter").putObject("result");
        result.putArray("success").addObject().put("document", "DOC-FIXTURE-PRIVATE");
        result.putArray("error").addObject().put("person", "fixture-private-person");
        reply.set(root.toString());
        E10Exception e = assertThrows(E10Exception.class,
                () -> client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter()));
        String output = E10OapiLiveDiagnostics.failure(e, 28, enabledEnv());
        assertTrue(output.contains("itemStatus=PARTIAL_SUCCESS"));
        assertTrue(output.contains("executionStatus=" + ("0".equals(code) ? "SUCCESS" : "FAILURE")));
        assertFalse(output.contains("DOC-FIXTURE"));
        assertFalse(output.contains("fixture-private-person"));
        assertFalse(e.getResponse().isSuccess());
    }

    private E10Exception reject(String description) throws Exception {
        setReply("-1", description);
        return assertThrows(E10Exception.class,
                () -> client.execute(E10OapiLiveReadIT.SERVICE, E10OapiLiveReadIT.candidateParameter()));
    }

    private void setReply(String code, String description) throws Exception {
        ObjectNode root = json.createObjectNode();
        root.putObject("std_data").putObject("execution")
                .put("code", code).put("sql_code", "").put("description", description);
        reply.set(json.writeValueAsString(root));
    }

    private Map<String, String> enabledEnv() {
        Map<String, String> env = new HashMap<>();
        env.put("E10_IT_ENABLED", "true");
        env.put("E10_IT_DIAGNOSTICS", "true");
        env.put("E10_IT_HOST_ACCT", "fixture-account");
        env.put("E10_IT_SERVICE_ID", "fixture-ledger_External");
        return env;
    }
}
