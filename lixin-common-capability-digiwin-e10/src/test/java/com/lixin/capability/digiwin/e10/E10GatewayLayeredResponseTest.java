package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.gateway.OapiImGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10BusinessResponse;
import com.lixin.capability.digiwin.e10.response.E10GatewayResponse;
import com.lixin.capability.digiwin.e10.response.E10ItemQueryResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

/** Only synthetic loopback responses. HTTP, business and protocol failure are independent. */
class E10GatewayLayeredResponseTest {
    @Test void executionFailureReturnsHttpSuccessWithBusinessFailureAndOriginalDiagnostic() throws Exception {
        String raw = envelope("-1", "{\"fixture_unknown\":null}");
        local(200, bytes(raw), 4096, client -> {
            E10GatewayResponse outer = query(client);
            assertEquals(200, outer.getHttpStatus());
            assertTrue(outer.isHttpSuccess());
            E10BusinessResponse inner = outer.requireBusinessResponse();
            assertSame(inner, outer.getBusinessResponse().get());
            assertFalse(inner.isSuccess());
            assertFalse(outer.isSuccess());
            assertEquals("-1", inner.getExecution().getCode());
            assertEquals(E10Response.ExecutionStatus.FAILURE, inner.getExecutionStatus());
            assertEquals(E10Response.ItemStatus.NOT_APPLICABLE, inner.getItemStatus());
            assertTrue(inner.getParameter().path("fixture_unknown").isNull());
            assertEquals(E10Exception.Reason.EXECUTION, outer.getFailure().get().getReason());
            assertEquals(raw, outer.getRawResponse());
            assertEquals(outer.getCorrelationId(), outer.getFailure().get().getCorrelationId());
            assertSame(outer.getTransportResponse(), outer.getFailure().get().getResponse());
        });
    }

    @Test void partialResultsRemainIndependentOfOverallFailure() throws Exception {
        String parameter = "{\"result\":{\"success\":[{\"fixture_key\":1}],\"error\":[{\"fixture_key\":2}]}}";
        for (String code : new String[]{"0", "-1", "new-code"}) {
            local(200, bytes(envelope(code, parameter)), 4096, client -> {
                E10GatewayResponse outer = query(client);
                assertTrue(outer.isHttpSuccess());
                E10BusinessResponse inner = outer.requireBusinessResponse();
                assertFalse(inner.isSuccess());
                assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, inner.getItemStatus());
                assertEquals("0".equals(code) ? E10Response.ExecutionStatus.SUCCESS
                        : "-1".equals(code) ? E10Response.ExecutionStatus.FAILURE : E10Response.ExecutionStatus.UNKNOWN,
                        inner.getExecutionStatus());
                assertEquals(1, inner.getParameter().path("result").path("success").size());
                assertEquals(1, inner.getParameter().path("result").path("error").size());
                assertEquals("0".equals(code) ? E10Exception.Reason.RESULT_ERROR : E10Exception.Reason.EXECUTION,
                        outer.getFailure().get().getReason());
            });
        }
    }

    @Test void executionZeroWithOnlyErrorsIsStillBusinessFailure() throws Exception {
        local(200, bytes(envelope("0", "{\"result\":{\"error\":[{\"fixture_error\":true}]}}")), 4096, client -> {
            E10GatewayResponse outer = query(client);
            assertTrue(outer.isHttpSuccess());
            assertFalse(outer.requireBusinessResponse().isSuccess());
            assertEquals(E10Response.ItemStatus.ALL_FAILED, outer.requireBusinessResponse().getItemStatus());
        });
    }

    @Test void typedItemFailureDoesNotRequireOrInventSuccessfulRows() throws Exception {
        local(200, bytes(envelope("-1", "{\"fixture_error\":true}")), 4096, client -> {
            E10ItemQueryResponse outer = new OapiImGateway(client).item().query(new E10QueryRequest());
            assertTrue(outer.isHttpSuccess());
            assertFalse(outer.requireBusinessResponse().isSuccess());
            assertTrue(outer.requireBusinessResponse().getParameter().path("fixture_error").booleanValue());
            assertThrows(IllegalStateException.class, () -> outer.requireBusinessResponse().getRows());
            assertThrows(IllegalStateException.class, outer::getRows);
        });
    }

    @Test void typedItemSuccessLivesInsideBusinessLayerAndKeepsLegacyGetters() throws Exception {
        local(200, bytes(envelope("0", "{\"rows\":[{\"item_no\":\"fixture\"}]}")), 4096, client -> {
            E10ItemQueryResponse outer = new OapiImGateway(client).item().query(new E10QueryRequest());
            assertTrue(outer.isHttpSuccess());
            assertTrue(outer.requireBusinessResponse().isSuccess());
            assertEquals("fixture", outer.requireBusinessResponse().getRows().get(0).getItemNo());
            assertSame(outer.getRows(), outer.requireBusinessResponse().getRows());
            assertEquals(outer.getExecution(), outer.requireBusinessResponse().getExecution());
            assertFalse(outer.getFailure().isPresent());
        });
    }

    @Test void httpFailuresHaveNoBusinessLayerAndPreserveDiagnosticPriority() throws Exception {
        int[] statuses = {500, 503, 401, 429};
        byte[][] bodies = {bytes(envelope("0", "{\"rows\":[]}")), new byte[]{(byte) 0xff}, new byte[0], new byte[1024]};
        for (int i = 0; i < statuses.length; i++) {
            final int status = statuses[i];
            local(status, bodies[i], 512, client -> {
                E10GatewayResponse outer = query(client);
                assertEquals(status, outer.getHttpStatus());
                assertFalse(outer.isHttpSuccess());
                assertFalse(outer.isSuccess());
                assertFalse(outer.getBusinessResponse().isPresent());
                E10Exception diagnostic = outer.getFailure().get();
                assertEquals(E10Exception.Reason.HTTP_STATUS, diagnostic.getReason());
                assertEquals(Integer.valueOf(status), diagnostic.getHttpStatus());
                assertSame(diagnostic, assertThrows(E10Exception.class, outer::requireBusinessResponse));
                assertSame(diagnostic, assertThrows(E10Exception.class, outer::getParameter));
                if (status == 503 || status == 429) {
                    assertNull(outer.getRawResponse());
                    assertNotNull(diagnostic.getCause());
                }
                if (status == 429) assertEquals(E10Exception.Outcome.UNKNOWN, diagnostic.getOutcome());
            });
        }
    }

    @Test void typedItemHttpErrorAlsoHasNoBusinessLayer() throws Exception {
        local(503, bytes("not-json"), 4096, client -> {
            E10ItemQueryResponse outer = new OapiImGateway(client).item().query(new E10QueryRequest());
            assertFalse(outer.isHttpSuccess());
            assertFalse(outer.getBusinessResponse().isPresent());
            assertEquals(E10Exception.Reason.HTTP_STATUS,
                    assertThrows(E10Exception.class, outer::requireBusinessResponse).getReason());
        });
    }

    @Test void malformed2xxStillThrowsInsteadOfReturningUntrustedBusinessResult() throws Exception {
        byte[][] malformed = {new byte[]{(byte) 0xff}, bytes("not-json"), bytes(envelope("0", "{\"result\":[]}"))};
        for (int i = 0; i < malformed.length; i++) {
            final E10Exception.Reason reason = i == 2 ? E10Exception.Reason.PROTOCOL : E10Exception.Reason.JSON_PARSE;
            local(200, malformed[i], 4096, client -> {
                E10Exception e = assertThrows(E10Exception.class, () -> query(client));
                assertEquals(reason, e.getReason());
                assertEquals(Integer.valueOf(200), e.getHttpStatus());
            });
        }
    }

    @Test void genericClientRetainsStrictBusinessExceptionCompatibility() throws Exception {
        local(200, bytes(envelope("-1", "{}")), 4096, client -> {
            E10Exception e = assertThrows(E10Exception.class,
                    () -> client.execute("e10.oapi.wo.list.data.query.get", new ObjectMapper().createObjectNode()));
            assertEquals(E10Exception.Reason.EXECUTION, e.getReason());
            assertNotNull(e.getResponse());
        });
    }

    private static E10GatewayResponse query(E10OapiClient client) {
        return new OapiMoGateway(client).mo().query(new E10QueryRequest());
    }
    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }

    /** One bounded request per fixture; defaults cannot be redirected to an external endpoint. */
    private static void local(int status, byte[] body, int limit, Consumer<E10OapiClient> action) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/fixture", exchange -> {
            try {
                calls.incrementAndGet();
                byte[] buffer = new byte[1024];
                while (exchange.getRequestBody().read(buffer) != -1) { }
                exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
                if (body.length != 0) exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture"))
                .maxResponseBytes(limit).requestTimeoutMillis(3000).build()) {
            action.accept(client);
            assertEquals(1, calls.get());
        } finally { server.stop(0); }
    }
}
