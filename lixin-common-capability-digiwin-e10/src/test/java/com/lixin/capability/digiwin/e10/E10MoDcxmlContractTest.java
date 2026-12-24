package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.request.mo.*;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.gateway.E10OapiOperation;
import com.lixin.capability.digiwin.e10.request.*;
import com.lixin.capability.digiwin.e10.response.*;
import com.lixin.capability.digiwin.e10.response.mo.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

/** Original ZIP contract tests + bounded loopback fixtures; zero ERP calls and zero business side effects. */
class E10MoDcxmlContractTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PKG = "com.lixin.capability.digiwin.e10.";
    private static Path base() { return E10GatewayCatalogTest.root().resolve("docs/contracts/digiwin-e10"); }
    private static JsonNode manifest() throws Exception {
        return JSON.readTree(E10GatewayCatalogTest.root().resolve("scripts/e10-mo-generated-contracts.json").toFile());
    }

    @Test void queryRowsExcludeOnlyHiddenColumnsAndPreserveVisibleDecimalTypes() throws Exception {
        int types = 0, columns = 0, decimals = 0, hidden = 0;
        try (ZipFile zip = new ZipFile(base().resolve("source/IntegrationObjects.zip").toFile())) {
            StringBuilder sha = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(base().resolve("source/IntegrationObjects.zip"))))
                sha.append(String.format("%02x", b & 255));
            assertEquals(manifest().path("sourceSha256").asText(), sha.toString());
            for (JsonNode type : manifest().path("types")) {
                Document doc = xml(zip, type.path("type").asText(), "QueryProjectContainer.dcxml");
                Class<?> cls = Class.forName(PKG + "response.mo." + type.path("queryClass").asText());
                Map<String, Field> actual = fields(cls);
                Set<String> aliases = new HashSet<>();
                for (Element col : all(doc.getDocumentElement(), "QueryViewColumn")) {
                    String alias = text(col, "Alias");
                    columns++;
                    if ("False".equals(text(col, "Visible"))) {
                        assertFalse(actual.containsKey(alias));
                        hidden++;
                        continue;
                    }
                    assertTrue(aliases.add(alias));
                    Field field = actual.get(alias);
                    assertNotNull(field, type.path("type").asText() + "/" + alias);
                    switch (text(col, "DataType")) {
                        case "Decimal": assertEquals(BigDecimal.class, field.getType()); decimals++; break;
                        case "Int32": assertEquals(BigInteger.class, field.getType()); break;
                        case "Boolean": assertEquals(Boolean.class, field.getType()); break;
                        default: break; // No unsupported scalar type inferred from absent metadata.
                    }
                }
                actual.remove("sys_MainId"); // Explicit runtime supplement, not a DCXML column.
                assertEquals(aliases, actual.keySet()); types++;
            }
        }
        assertEquals(11, types); assertEquals(1040, columns); assertEquals(634, hidden); assertEquals(11, decimals);
    }

    @Test void all57ExchangeProjectsAndEveryDeclaredDirectionMatchOriginalXmlWhitelistsAndCollectionAliases() throws Exception {
        int operations = 0, unresolvedPaths = 0;
        try (ZipFile zip = new ZipFile(base().resolve("source/IntegrationObjects.zip").toFile())) {
            for (JsonNode type : manifest().path("types")) {
                Document doc = xml(zip, type.path("type").asText(), "DataExchangeProjectContainer.dcxml");
                Map<String, Element> infos = new HashMap<>(), projects = new HashMap<>();
                for (Element info : all(doc.getDocumentElement(), "DataExchangeInfo")) infos.put(text(info, "Path"), info);
                for (Element p : all(doc.getDocumentElement(), "DataExchangeProject")) projects.put(text(p, "Id"), p);

                for (JsonNode operation : type.path("operations")) {
                    Element project = projects.get(operation.path("projectId").asText()); assertNotNull(project);
                    for (String direction : Arrays.asList("request", "response")) {
                        String xmlDirection = direction.equals("request") ? "Request" : "Response";
                        for (JsonNode node : operation.path(direction)) {
                            String path = node.path("path").asText();
                            Element item = null;
                            for (Element candidate : all(project, "DataExchangeProjectItem"))
                                if (text(candidate, "Path").equals(path)) item = candidate;
                            assertNotNull(item);
                            Element wrapper = child(item, xmlDirection);
                            Element config = wrapper == null ? null : child(wrapper, xmlDirection);
                            assertNotNull(config);
                            String props = text(config, "Properties");
                            boolean request = direction.equals("request");
                            boolean locator = request && operation.path("keyMode").asBoolean();
                            Element info = infos.get(path); assertNotNull(info);
                            Map<String, String> mapping = mappings(info);
                            String locatorProps = "";
                            if (request) {
                                Element locators = child(info, "DataLocators");
                                Element loc = locators == null ? null : child(locators, text(config, "DataLocator"));
                                locatorProps = loc == null ? "" : text(loc, "Properties");
                            }
                            if (request && (locator || props.isEmpty())) props = locatorProps;
                            Set<String> expected = new HashSet<>();
                            if (!props.isEmpty()) for (String property : props.split(","))
                                assertTrue(expected.add(mapping.get(property)), "duplicate field in XML");
                            if (request && !locator && operation.path("operation").asText().equals("Update") && !locatorProps.isEmpty())
                                for (String property : locatorProps.split(",")) expected.add(mapping.get(property));
                            for (JsonNode other : operation.path(direction)) {
                                String childPath = other.path("path").asText();
                                if (childPath.isEmpty()) continue;
                                int dot = childPath.lastIndexOf('.');
                                String parent = dot < 0 ? "" : childPath.substring(0, dot);
                                if (!path.equals(parent)) continue;
                                String property = dot < 0 ? childPath : childPath.substring(dot + 1);
                                String alias = mapping.get(property);
                                if (alias == null) { assertTrue(other.path("unbound").asBoolean()); unresolvedPaths++; }
                                else expected.add(alias);
                            }
                            assertEquals(expected, fields(Class.forName(PKG + direction + ".mo." + node.path("className").asText())).keySet(),
                                    type.path("type").asText() + "/" + operation.path("operation").asText() + "/" + direction + "/" + path);
                        }
                    }
                    operations++;
                }
            }
        }
        assertEquals(57, operations); assertEquals(2, unresolvedPaths);
    }

    @Test void allSevenCreateDtosSerializeExactDefinedFieldsAndSnapshotNestedInputs() throws Exception {
        int count = 0;
        for (JsonNode type : manifest().path("types")) for (JsonNode operation : type.path("operations")) {
            if (!"Create".equals(operation.path("operation").asText())) continue;
            String prefix = PKG + "request.mo.";
            Map<String, JsonNode> nodes = new HashMap<>();
            for (JsonNode node : operation.path("request")) nodes.put(node.path("path").asText(), node);
            Object data = E10AllGatewayContractTest.input(prefix, nodes.get(""), nodes);
            JsonNode before = JSON.valueToTree(data);
            assertFalse(before.has("dataExchangeProjectID"));
            Object snapshot = JSON.treeToValue(before, data.getClass());
            for (Field field : data.getClass().getDeclaredFields()) if (field.getType() == String.class)
                data.getClass().getMethod("set" + cap(field.getName()), String.class).invoke(data, "changed");
            assertEquals(before, JSON.valueToTree(snapshot));
            count++;
        }
        assertEquals(7, count);
    }

    @Test void moCreateKeeps27RootInputsSeparateFromResponseKeyAndNestedDetailAliases() throws Exception {
        MoCreateRequest data = new MoCreateRequest();
        data.setPlanQty(new BigDecimal("12.50"));
        data.setStockInApplication("True");
        data.setIsEmergency("False");
        MoCreateDetail detail = new MoCreateDetail();
        detail.setItemNo("fixture");
        detail.setWarehouseNo("0007");
        detail.setRequiredQty(new BigDecimal("2.125"));
        data.setWoDetail(Collections.singletonList(detail));
        JsonNode body = JSON.valueToTree(data);
        assertTrue(body.path("plan_qty").isNumber());
        assertEquals(0, body.path("plan_qty").decimalValue().compareTo(new BigDecimal("12.50")));
        assertEquals("True", body.get("stock_in_application").textValue());
        assertEquals("0007", body.at("/wo_detail/0/warehouse_no").textValue());
        assertEquals(new BigDecimal("2.125"), body.at("/wo_detail/0/required_qty").decimalValue());
        assertEquals("False", body.path("is_emergency").textValue());
        assertEquals("fixture", body.path("wo_detail").get(0).path("item_no").asText());
        assertFalse(body.toString().contains("planQty"));
        assertEquals(30, fields(MoCreateRequest.class).size()); // 27 scalars + 3 defined collections.
        assertFalse(fields(MoCreateRequest.class).containsKey("doc_no"));
        assertEquals(Collections.singleton("doc_no"), fields(MoCreateResponseData.class).keySet());
    }

    @Test void compositeLocatorKeysUseObjectSpecificAliases() throws Exception {
        assertEquals(new HashSet<>(Arrays.asList("doc_no", "change_version")), fields(MoChangeReadRequest.class).keySet());
        assertEquals(new HashSet<>(Arrays.asList("wo_no", "split_seq")), fields(MoSplitReadRequest.class).keySet());
        assertEquals(5, fields(SfDataCollectReadRequest.class).size());
        assertEquals(2, fields(MfgQcResultReadRequest.class).size());
        MoChangeReadRequest key = new MoChangeReadRequest();
        key.setDocNo("fixture");
        key.setChangeVersion("003");
        JsonNode sent = JSON.valueToTree(key);
        assertEquals("fixture", sent.path("doc_no").asText()); assertEquals("003", sent.path("change_version").textValue());
        assertFalse(sent.has("MO_ID_DOC_NO")); // Declaration test only; composite wire binding still needs ERP validation.
    }

    @Test void fivePreviouslyNarrowedMoQuantitiesAcceptFractionalValues() throws Exception {
        ObjectNode row = JSON.createObjectNode();
        for (String alias : Arrays.asList("wo_batch_qty", "stock_in_application_qty", "stock_in_qty", "scrap_qty", "damage_qty"))
            row.put(alias, new BigDecimal("12345678901234567890.12345"));
        MoQueryRow model = MoQueryRow.from(row);
        assertEquals(new BigDecimal("12345678901234567890.12345"), model.getStockInQty());
        assertEquals(row, model.getSource()); assertEquals(row, JSON.valueToTree(model));
    }

    @Test void all68TypedGatewayRoutesWorkWithBoundedConcurrentLoopbackCalls() throws Exception {
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService handlers = Executors.newFixedThreadPool(4), workers = Executors.newFixedThreadPool(4);
        server.setExecutor(handlers);
        server.createContext("/fixture", exchange -> {
            try {
                JsonNode header = JSON.readTree(exchange.getRequestHeaders().getFirst("digi-service"));
                JsonNode parameter = JSON.readTree(exchange.getRequestBody()).path("std_data").path("parameter");
                ObjectNode result = JSON.createObjectNode();
                if (parameter.has("page_size")) result.putArray("rows").addObject().put("fixture_unknown", true);
                else result.putObject("result").putArray("success").addObject().put("fixture_unknown", true);
                result.put("service_echo", header.path("name").asText());
                byte[] bytes = envelope("0", JSON.writeValueAsString(result)).getBytes(StandardCharsets.UTF_8);
                hits.incrementAndGet(); exchange.sendResponseHeaders(200, bytes.length); exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = client(server)) {
            OapiMoGateway root = new OapiMoGateway(client);
            List<Callable<Void>> tasks = new ArrayList<>();
            for (Method accessor : OapiMoGateway.class.getDeclaredMethods()) {
                Object gateway = accessor.invoke(root);
                for (Method method : gateway.getClass().getDeclaredMethods()) {
                    E10OapiOperation op = method.getAnnotation(E10OapiOperation.class); assertNotNull(op);
                    if (method.getParameterTypes()[0] == List.class) continue;
                    tasks.add(() -> {
                        Object request;
                        if (op.operation().equals("Query")) {
                            request = E10QueryRequest.builder().pageSize(1).build();
                        } else {
                            request = method.getParameterTypes()[0].newInstance();
                        }
                        E10BusinessResponse outer = (E10BusinessResponse) method.invoke(gateway, request);
                        assertEquals("0", outer.getExecution().getCode());
                        assertEquals(op.serviceName(), outer.getMetadata().path("service_echo").asText());
                        if (op.operation().equals("Query")) {
                            E10QueryBusinessResponse<?> query = (E10QueryBusinessResponse<?>) outer;
                            assertEquals(1, query.getRows().size());
                            assertTrue(((E10ObservedRecord) query.getRows().get(0)).getSource().path("fixture_unknown").booleanValue());
                        } else {
                            E10OperationBusinessResponse<?> operation = (E10OperationBusinessResponse<?>) outer;
                            List<?> records = operation.getRecords();
                            assertEquals(1, records.size()); assertTrue(((E10ObservedRecord) records.get(0)).getSource().path("fixture_unknown").booleanValue());
                            assertThrows(UnsupportedOperationException.class, records::clear);
                        }
                        return null;
                    });
                }
            }
            assertEquals(68, tasks.size());
            for (Future<Void> result : workers.invokeAll(tasks, 30, TimeUnit.SECONDS)) result.get();
            assertEquals(68, hits.get());
        } finally {
            workers.shutdownNow(); server.stop(0); handlers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS)); assertTrue(handlers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test void overallFailureAndPartialSuccessRemainReadableWithoutParsingExceptionText() throws Exception {
        for (String code : Arrays.asList("0", "-1")) local(200, envelope(code,
                "{\"result\":{\"success\":[{\"doc_no\":\"fixture\",\"unknown\":null}],\"error\":[{\"message\":\"fixture\",\"data\":{\"plan_qty\":\"0\"},\"stack\":\"fixture\"}]}}"), client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().create(new MoCreateRequest()));
            E10OperationResult result = E10OperationResult.from(error.getResponse());
            assertFalse(result.isSuccess()); assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, result.getItemStatus());
            assertEquals(code.equals("0") ? E10Response.ExecutionStatus.SUCCESS : E10Response.ExecutionStatus.FAILURE, result.getExecutionStatus());
            assertEquals("fixture", result.mapSuccess(MoCreateResponseData::from).get().get(0).getDocNo());
            assertEquals("0", result.getErrors().get().get(0).getData().path("plan_qty").textValue());
            assertEquals(1, result.getSuccess().size());
        });
    }

    @Test void defaultStringsDistinguishEmptyFromNullAndKeepOriginalFields() throws Exception {
        JsonNode raw = JSON.readTree("{\"source_type_key\":\"0007\",\"demand_no\":\"\",\"plant_name\":null,"
                + "\"wo_detail\":[{\"item_name\":\"零件\"}],\"extension\":{\"future\":true}}");
        MoReadResponseData row = MoReadResponseData.from(raw);
        assertEquals("0007", row.getSourceTypeKey());
        assertEquals("", row.getDemandNo());
        assertNull(row.getPlantName());
        assertNull(row.getWorkstationName());
        assertEquals("零件", row.getWoDetail().get(0).getItemName());
        assertEquals(raw, row.getSource());
    }

    @Test void typedReadParsesNestedSecondLevelDetailsAndRetainsUnknownAndStringNumbers() throws Exception {
        JsonNode node = JSON.readTree("{\"wo_quality_inspection_detail\":[{\"wo_quality_inspection_sd\":[{\"fixture\":true}]}],\"unknown\":null}");
        MfgQcResultReadResponseData row = MfgQcResultReadResponseData.from(node);
        assertEquals(node, row.getSource()); assertEquals(node, JSON.valueToTree(row));
        assertTrue(row.getWoQualityInspectionDetail().get(0).getWoQualityInspectionSd().get(0).getSource().path("fixture").asBoolean());
        MoReceiptReadResponseData receipt = MoReceiptReadResponseData.from(
                JSON.readTree("{\"is_generate_org_ledger_entry \":\"False\"}"));
        assertEquals("False", receipt.getIsGenerateOrgLedgerEntry());
        assertTrue(JSON.valueToTree(receipt).has("is_generate_org_ledger_entry "));
        MoReadResponseData mo = MoReadResponseData.from(JSON.readTree("{\"plan_qty\":\"0\",\"wo_detail\":[{\"required_qty\":\"1.25\"}]}"));
        assertEquals(BigDecimal.ZERO, mo.getPlanQty());
        assertTrue(mo.toJson().get("plan_qty").isTextual());
        assertEquals(new BigDecimal("1.25"), mo.getWoDetail().get(0).getRequiredQty());
        assertThrows(UnsupportedOperationException.class, () -> mo.getWoDetail().clear());
        ((ObjectNode) mo.getWoDetail().get(0).getSource()).removeAll();
        assertEquals(new BigDecimal("1.25"), mo.getWoDetail().get(0).getRequiredQty());
    }

    @Test void exchangeProjectionPreservesOriginalRepresentationsAndRejectsInvalidNumbers() throws Exception {
        JsonNode raw = JSON.readTree("{\"doc_no\":\"00001\",\"plan_qty\":\"123456789123456789.001\","
                + "\"is_emergency\":\"False\",\"stock_in_application\":true,\"doc_date\":null}");
        MoReadResponseData row = MoReadResponseData.from(raw);
        assertEquals("00001", row.getDocNo());
        assertEquals(Boolean.FALSE, row.getIsEmergency());
        assertEquals(Boolean.TRUE, row.getStockInApplication());
        assertNull(row.getDocDate());
        assertEquals(new BigDecimal("123456789123456789.001"), row.getPlanQty());
        assertEquals(raw, JSON.valueToTree(row));
        for (String invalid : Arrays.asList("{\"plan_qty\":\"invalid\"}", "{\"is_emergency\":1}", "{\"doc_no\":42}", "{\"source_type_key\":42}")) {
            String body = "{\"result\":{\"success\":[" + invalid + "]}}";
            local(200, envelope("0", body), client -> {
                MoReadRequest request = new MoReadRequest();
                request.setDocNo("00001");
                E10Exception error = assertThrows(E10Exception.class, () -> new OapiMoGateway(client).mo().read(request));
                assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
                assertTrue(error.getRawResponse().contains(invalid));
            });
        }
    }

    @Test void explicitMalformedSuccessViewThrowsProtocolPreservingHttpAndRawResponse() throws Exception {
        local(200, envelope("0", "{\"result\":{\"success\":[{\"wo_detail\":{}}],\"error\":[]}}"), client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().read(new MoReadRequest()));
            assertEquals(E10Exception.Reason.PROTOCOL, error.getReason()); assertEquals(200, error.getHttpStatus().intValue());
            assertNotNull(error.getResponse()); assertNotNull(error.getRawResponse()); assertNotNull(error.getCause());
        });
    }

    @Test void noResultDoesNotBecomeFakeEmptyOperationSuccess() throws Exception {
        local(200, envelope("0", "{}"), client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().create(new MoCreateRequest()));
            assertEquals(E10Exception.Reason.PROTOCOL, error.getReason()); assertNotNull(error.getResponse());
        });
    }

    @Test void optionalSuccessKeepsMissingNullAndEmptyDistinctInBusinessException() throws Exception {
        for (String result : Arrays.asList("{\"error\":[{}]}", "{\"success\":null,\"error\":[{}]}", "{\"success\":[],\"error\":[{}]}")) local(200, envelope("0", "{\"result\":" + result + "}"), client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().create(new MoCreateRequest()));
            assertEquals(E10Exception.Reason.RESULT_ERROR, error.getReason());
            E10OperationResult data = E10OperationResult.from(error.getResponse());
            JsonNode original = data.getSuccess();
            assertEquals(original.isArray(), data.mapSuccess(MoCreateResponseData::from).isPresent());
            assertEquals(E10Response.ItemStatus.ALL_FAILED, data.getItemStatus()); assertFalse(data.isSuccess());
        });
        local(503, "not-json", client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiMoGateway(client).mo().read(new MoReadRequest()));
            assertEquals(E10Exception.Reason.HTTP_STATUS, error.getReason()); assertNull(error.getResponse());
        });
    }

    private static Map<String, Field> fields(Class<?> cls) {
        Map<String, Field> result = new HashMap<>();
        for (Field f : cls.getDeclaredFields()) {
            JsonProperty prop = f.getAnnotation(JsonProperty.class); assertNotNull(prop);
            assertTrue(f.getName().matches("[a-z][A-Za-z0-9]*")); assertNull(result.put(prop.value(), f));
        }
        return result;
    }
    private static String cap(String name) { return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1); }
    private static Document xml(ZipFile zip, String type, String file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance(); factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        try (InputStream in = zip.getInputStream(zip.getEntry("IntegrationObjects/" + type + "/" + file))) {
            return factory.newDocumentBuilder().parse(in);
        }
    }
    private static List<Element> all(Element parent, String name) {
        List<Element> result = new ArrayList<>(); NodeList list = parent.getElementsByTagNameNS("*", name);
        for (int i = 0; i < list.getLength(); i++) result.add((Element) list.item(i)); return result;
    }
    private static Element child(Element parent, String name) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element && name.equals(n.getLocalName())) return (Element) n;
        return null;
    }
    private static String text(Element parent, String name) {
        Element element = child(parent, name); return element == null ? "" : (name.equals("Alias") ? element.getTextContent() : element.getTextContent().trim());
    }
    private static Map<String, String> mappings(Element info) {
        Map<String, String> result = new HashMap<>();
        for (Element m : all(info, "PropertyMapping")) {
            String alias = text(m, "Alias"); if (!alias.isEmpty()) result.put(text(m, "Property"), alias);
        }
        return result;
    }
    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }
    private static E10OapiClient client(HttpServer server) {
        return E10OapiClient.builder().endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).maxConnections(4).build();
    }
    private static void local(int status, String body, Consumer<E10OapiClient> action) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fixture", exchange -> {
            try {
                while (exchange.getRequestBody().read() != -1) { }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length); exchange.getResponseBody().write(bytes);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = client(server)) { action.accept(client); }
        finally { server.stop(0); }
    }
}
