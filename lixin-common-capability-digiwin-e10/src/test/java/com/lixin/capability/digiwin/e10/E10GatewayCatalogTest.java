package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.E10OapiOperation;
import com.lixin.capability.digiwin.e10.gateway.E10OapiType;
import com.lixin.capability.digiwin.e10.request.*;
import com.lixin.capability.digiwin.e10.response.E10BusinessResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Bounded catalog contract test: at most 1022 synthetic loopback calls, 16 workers, no ERP or real identities. */
class E10GatewayCatalogTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test void routesEveryCatalogServiceWithItsExactAliases() throws Exception {
        List<JsonNode> catalog = catalog();
        Map<String, JsonNode> expected = new HashMap<>();
        for (JsonNode row : catalog) assertNull(expected.put(row.path("api").asText(), row));
        AtomicInteger hits = new AtomicInteger();
        ExecutorService handlers = Executors.newFixedThreadPool(16);
        ExecutorService workers = Executors.newFixedThreadPool(16);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(handlers);
        server.createContext("/fixture", exchange -> {
            try {
                hits.incrementAndGet();
                JsonNode service = JSON.readTree(exchange.getRequestHeaders().getFirst("digi-service"));
                JsonNode body = JSON.readTree(exchange.getRequestBody());
                ObjectNode response = JSON.createObjectNode();
                ObjectNode std = response.putObject("std_data");
                std.putObject("execution").put("code", "0");
                ObjectNode parameter = std.putObject("parameter");
                parameter.put("service_echo", service.path("name").asText());
                parameter.set("request_echo", body);
                parameter.putArray("rows").addObject().put("fixture_unknown", true);
                JsonNode catalogRow = expected.get(service.path("name").asText());
                if (!"Query".equals(catalogRow.path("method").asText()))
                    parameter.putObject("result").putArray("success").addObject();
                byte[] bytes = JSON.writeValueAsBytes(response);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "logical-fixture", "fixture"))
                .maxConnections(16).requestTimeoutMillis(10000).connectionRequestTimeoutMillis(10000).build()) {
            Map<String, E10Gateway> gateways = new HashMap<>();
            for (JsonNode row : catalog) {
                String group = row.path("group").asText();
                if (!gateways.containsKey(group)) {
                    E10Gateway gateway = (E10Gateway) gatewayClass(group).getConstructor(E10OapiClient.class).newInstance(client);
                    assertEquals(group, gateway.getGroup());
                    gateways.put(group, gateway);
                }
            }
            List<Callable<Void>> calls = new ArrayList<>();
            Set<String> covered = new HashSet<>();
            Set<String> coveredTypes = new HashSet<>();
            for (Map.Entry<String, E10Gateway> entry : gateways.entrySet()) {
                for (Method accessor : entry.getValue().getClass().getDeclaredMethods()) {
                    assertEquals(0, accessor.getParameterCount());
                    E10Gateway child = (E10Gateway) accessor.invoke(entry.getValue());
                    assertSame(child, accessor.invoke(entry.getValue()), "Type gateways are shared immutable members");
                    E10OapiType type = child.getClass().getAnnotation(E10OapiType.class);
                    assertNotNull(type);
                    assertEquals(entry.getKey(), type.group());
                    assertEquals(entry.getKey(), child.getGroup());
                    assertTrue(coveredTypes.add(type.type()));
                    for (Method method : child.getClass().getDeclaredMethods()) {
                        E10OapiOperation op = method.getAnnotation(E10OapiOperation.class);
                        assertNotNull(op, "Every generated method must carry catalog provenance");
                        JsonNode row = expected.get(op.serviceName());
                        assertNotNull(row, "Unexpected method outside selected catalog");
                        assertEquals(row.path("group").asText(), op.group());
                        assertEquals(row.path("type").asText(), op.type());
                        assertEquals(row.path("method").asText(), op.operation());
                        assertEquals(row.path("description").asText(), op.description());
                        assertTrue(method.getName().matches("[a-z][A-Za-z0-9]*"));
                        assertTrue(covered.add(op.serviceName()), "A service must have exactly one gateway method");
                        assertEquals(type.type(), op.type());
                        E10Gateway gateway = child;
                        calls.add(() -> {
                            E10BaseRequest request = request(row);
                            assertEquals(request.getClass(), method.getParameterTypes()[0]);
                            E10BusinessResponse response = (E10BusinessResponse) method.invoke(gateway, request);
                            assertTrue(response.isSuccess());
                            Object record;
                            if ("Query".equals(op.operation())) {
                                record = ((com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse<?>) response).getRows().get(0);
                            } else record = ((com.lixin.capability.digiwin.e10.response.E10OperationBusinessResponse<?>) response).getRecords().get(0);
                            if (method.getGenericReturnType() instanceof java.lang.reflect.ParameterizedType) {
                                Class<?> declared = (Class<?>) ((java.lang.reflect.ParameterizedType) method.getGenericReturnType()).getActualTypeArguments()[0];
                                assertTrue(declared.isInstance(record), "Gateway must use its declared DTO mapper");
                            }

                            assertEquals(row.path("api").asText(), response.getParameter().path("service_echo").asText());
                            JsonNode sent = response.getParameter().path("request_echo");
                            assertEquals(1, sent.size());
                            assertEquals(1, sent.path("std_data").size());
                            ObjectNode wanted = JSON.createObjectNode();
                            for (JsonNode parameter : row.path("parameters"))
                                wanted.set(parameter.path("alias").asText(), fixture(parameter.path("name").asText()));
                            assertEquals(wanted, sent.path("std_data").path("parameter"));
                            return null;
                        });
                    }
                }
            }
            Set<String> expectedTypes = new HashSet<>();
            for (JsonNode row : catalog) expectedTypes.add(row.path("type").asText());
            assertEquals(expectedTypes, coveredTypes);
            assertEquals(expected.keySet(), covered);
            for (Future<Void> future : workers.invokeAll(calls, 60, TimeUnit.SECONDS)) future.get();
            assertEquals(catalog.size(), hits.get());
            System.out.println("E10_CATALOG_LOOPBACK groups=" + gateways.size() + " types=" + coveredTypes.size() + " services=" + covered.size()
                    + " exactRoutesAndAliases=true realErpRequests=0");
        } finally {
            workers.shutdownNow();
            server.stop(0);
            handlers.shutdownNow();
            assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS));
            assertTrue(handlers.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    static Path root() {
        Path root = Paths.get("").toAbsolutePath();
        while (root != null && !Files.isRegularFile(root.resolve("digiwin_e10_oapi_catalog.json"))) root = root.getParent();
        if (root == null) throw new AssertionError("Catalog source is required for contract tests");
        return root;
    }

    private static List<JsonNode> catalog() throws Exception {
        List<JsonNode> result = new ArrayList<>();
        String selected = System.getProperty("e10.catalog.group");
        for (JsonNode row : JSON.readTree(root().resolve("digiwin_e10_oapi_catalog.json").toFile())) {
            if (selected == null || selected.equals(row.path("group").asText())) result.add(row);
        }
        assertFalse(result.isEmpty());
        if (selected == null) assertEquals(1022, result.size());
        if ("OAPI_MO".equals(selected)) assertEquals(68, result.size());
        return result;
    }

    private static Class<?> gatewayClass(String group) throws Exception {
        StringBuilder cls = new StringBuilder();
        for (String token : group.toLowerCase(Locale.ROOT).split("_"))
            cls.append(Character.toUpperCase(token.charAt(0))).append(token.substring(1));
        return Class.forName("com.lixin.capability.digiwin.e10.gateway." + cls + "Gateway");
    }

    private static E10BaseRequest request(JsonNode row) throws Exception {
        E10BaseRequest request;
        String first = row.path("parameters").get(0).path("name").asText();
        if ("queryProjectID".equals(first)) request = new E10QueryRequest();
        else if ("dataKeys".equals(first)) request = new E10DataKeysRequest();
        else request = new E10DataRequest();
        for (JsonNode p : row.path("parameters")) {
            String name = p.path("name").asText();
            String property = name.replace("ID", "Id");
            String setter = "set" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
            Class<?> kind;
            Object value;
            JsonNode input = fixture(name);
            if (input.isTextual()) { kind = String.class; value = input.textValue(); }
            else if (input.isInt()) { kind = Integer.class; value = input.intValue(); }
            else if (input.isBoolean()) { kind = Boolean.class; value = input.booleanValue(); }
            else { kind = JsonNode.class; value = input; }
            request.getClass().getMethod(setter, kind).invoke(request, value);
        }
        return request;
    }

    private static JsonNode fixture(String name) throws Exception {
        switch (name) {
            case "queryProjectID": return JSON.getNodeFactory().textNode("fixture-query");
            case "dataExchangeProjectID": return JSON.getNodeFactory().textNode("fixture-exchange");
            case "pageSize": return JSON.getNodeFactory().numberNode(5);
            case "pageNo": return JSON.getNodeFactory().numberNode(1);
            case "isGetSchema": return JSON.getNodeFactory().booleanNode(false);
            case "isGetCount": return JSON.getNodeFactory().booleanNode(true);
            case "conditions": return JSON.readTree("[{\"fixture_field\":\"查询条件\"}]");
            case "orders": return JSON.readTree("[{\"fixture_order\":\"ASC\"}]");
            case "dataKeys": return JSON.readTree("[{\"fixture_key\":\"KEY\",\"optional\":null}]");
            case "datas": return JSON.readTree("[{\"fixture_value\":\"测试\",\"nested\":[true,null,1]}]");
            default: throw new AssertionError("Unreviewed catalog parameter");
        }
    }
}
