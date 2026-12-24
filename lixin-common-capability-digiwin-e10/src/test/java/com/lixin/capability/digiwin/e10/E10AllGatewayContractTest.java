package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.gateway.OapiApGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiBpmGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiCpGateway;
import com.lixin.capability.digiwin.e10.request.*;
import com.lixin.capability.digiwin.e10.response.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

/** Source-ZIP contracts and bounded synthetic loopback evidence only. Never contacts ERP. */
class E10AllGatewayContractTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PKG = "com.lixin.capability.digiwin.e10.";
    private static final class Data {
        static final JsonNode MANIFEST = readManifest();
        private static JsonNode readManifest() {
            try { return JSON.readTree(E10GatewayCatalogTest.root().resolve("scripts/e10-generated-contracts.json").toFile()); }
            catch (Exception e) { throw new ExceptionInInitializerError(e); }
        }
    }
    private static Path archive() { return E10GatewayCatalogTest.root().resolve("docs/contracts/digiwin-e10/source/IntegrationObjects.zip"); }
    private static Class<?> queryClass(JsonNode group, JsonNode type) throws Exception {
        return Class.forName(PKG + "response." + ("E10Item".equals(type.path("queryClass").asText()) ? "" : suffix(group) + ".") + type.path("queryClass").asText());
    }
    private static String suffix(JsonNode group) { return group.path("group").asText().substring("OAPI_".length()).toLowerCase(Locale.ROOT); }
    private static String prefix(JsonNode group, String direction) { return PKG + direction + "." + suffix(group) + "."; }

    @Test void sourceArchiveMatchesAll1022ServicesAndExactlyThreeExplicitMissingModels() throws Exception {
        Set<String> services = new HashSet<>(), missing = new HashSet<>(); int models = 0;
        try (ZipFile zip = new ZipFile(archive().toFile())) {
            StringBuilder digest = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(archive()))) digest.append(String.format("%02x", b & 255));
            assertEquals(digest.toString(), Data.MANIFEST.path("sourceSha256").asText());
            for (JsonNode group : Data.MANIFEST.path("groups")) {
                Document doc = xml(zip, group.path("group").asText(), "StdRestfulInfoContainer.dcxml");
                for (Element service : all(doc.getDocumentElement(), "StdMethodInfomation")) assertTrue(services.add(text(service, "ServiceNameAlias")));
                models += group.path("types").size();
                for (JsonNode warning : group.path("warnings")) if ("SOURCE_DIRECTORY_MISSING".equals(warning.path("reason").asText())) missing.add(warning.path("location").asText());
            }
        }
        assertEquals(18, Data.MANIFEST.path("groups").size()); assertEquals(1022, services.size()); assertEquals(208, models);
        assertEquals(new HashSet<>(Arrays.asList("OAPI_AP_EXP_PAYABLE_DOC", "OAPI_BPM_GP_SIGN_INFO", "OAPI_CP_MDS")), missing);
        Set<String> catalog = new HashSet<>();
        for (JsonNode service : JSON.readTree(E10GatewayCatalogTest.root().resolve("digiwin_e10_oapi_catalog.json").toFile())) catalog.add(service.path("api").asText());
        assertEquals(services, catalog);
    }

    @Test void everyDefaultQueryColumnMatchesOriginalXmlAndRoundTripsAllDeclaredTypes() throws Exception {
        int models = 0, columns = 0, hiddenCount = 0, generated = 0;
        try (ZipFile zip = new ZipFile(archive().toFile())) {
            for (JsonNode group : Data.MANIFEST.path("groups")) {
                Map<String, Map<String, String>> defaults = defaults(xml(zip, group.path("group").asText(), "StdRestfulInfoContainer.dcxml"));
                for (JsonNode type : group.path("types")) {
                    if (type.path("queryClass").isNull()) continue;
                    String projectId = defaults.get(type.path("type").asText()).get("Query");
                    Document doc = xml(zip, type.path("type").asText(), "QueryProjectContainer.dcxml");
                    Class<?> cls = queryClass(group, type); Map<String, Field> fields = fields(cls); Set<String> aliases = new HashSet<>();
                    Set<String> hidden = new HashSet<>();
                    for (Element project : all(doc.getDocumentElement(), "QueryProject")) if (projectId.equals(text(project, "Id"))) {
                        for (Element column : all(project, "QueryViewColumn")) {
                            String alias = text(column, "Alias"); assertTrue(aliases.add(alias)); columns++;
                            if ("False".equals(text(column, "Visible"))) {
                                hidden.add(alias);
                                assertFalse(fields.containsKey(alias), alias);
                                continue;
                            }
                            Field field = fields.get(alias); assertNotNull(field, type.path("type").asText() + "/" + alias);
                            switch (text(column, "DataType")) {
                                case "string": case "Text": case "DateTime": case "Date": case "Guid":
                                    assertEquals(String.class, field.getType()); break;
                                case "Decimal": assertEquals(BigDecimal.class, field.getType()); break;
                                case "Int32": assertEquals(BigInteger.class, field.getType()); break;
                                case "Boolean": assertEquals(Boolean.class, field.getType()); break;
                                default: break;
                            }
                        }
                    }
                    Set<String> indexed = new HashSet<>();
                    for (JsonNode entry : type.path("queryFields")) {
                        String alias = entry.path("alias").asText();
                        assertTrue(indexed.add(alias));
                        assertEquals(hidden.contains(alias), "False".equals(entry.path("visibleRaw").asText()));
                    }
                    if (indexed.remove("sys_MainId")) assertTrue(fields.containsKey("sys_MainId"));
                    assertEquals(aliases, indexed);
                    aliases.removeAll(hidden);
                    Set<String> declared = new HashSet<>(fields.keySet());
                    declared.remove("sys_MainId");
                    assertEquals(aliases, declared);
                    hiddenCount += hidden.size();
                    generated += fields.size();
                    ObjectNode fixture = JSON.createObjectNode(); fixture.putObject("fixture_unknown").putNull("value");
                    for (String alias : hidden) fixture.putObject(alias).putArray("raw").add(1).addNull();
                    for (Map.Entry<String, Field> field : fields.entrySet()) {
                        Class<?> kind = field.getValue().getType(); String alias = field.getKey();
                        if (kind == String.class) fixture.put(alias, "fixture中文");
                        else if (kind == Boolean.class) fixture.put(alias, true);
                        else if (kind == BigInteger.class) fixture.put(alias, new BigInteger("123456789012345678901"));
                        else if (kind == BigDecimal.class) fixture.put(alias, new BigDecimal("12345678901234567890.125"));
                        else { assertEquals(JsonNode.class, kind); fixture.putObject(alias).putNull("unconfirmed_wire_type"); }
                    }
                    E10ObservedRecord model = (E10ObservedRecord) cls.getMethod("from", JsonNode.class).invoke(null, fixture);
                    assertEquals(fixture, JSON.valueToTree(model));
                    ((ObjectNode) model.getSource()).removeAll(); assertEquals(fixture, model.getSource()); models++;
                }
            }
        }
        assertEquals(207, models); assertEquals(15835, columns);
        assertEquals(8934, hiddenCount); assertEquals(6908, generated);
    }

    @Test void all803ExchangeServicesMatchOriginalProjectFieldsLocatorsAndNestedAliases() throws Exception {
        int count = 0, unbound = 0;
        try (ZipFile zip = new ZipFile(archive().toFile())) {
            for (JsonNode group : Data.MANIFEST.path("groups")) {
                Map<String, Map<String, String>> defaults = defaults(xml(zip, group.path("group").asText(), "StdRestfulInfoContainer.dcxml"));
                for (JsonNode type : group.path("types")) {
                    Document doc = xml(zip, type.path("type").asText(), "DataExchangeProjectContainer.dcxml");
                    Map<String, Element> infos = new HashMap<>(), projects = new HashMap<>();
                    for (Element info : all(doc.getDocumentElement(), "DataExchangeInfo")) infos.put(text(info, "Path"), info);
                    for (Element project : all(doc.getDocumentElement(), "DataExchangeProject")) projects.put(text(project, "Id"), project);
                    for (JsonNode operation : type.path("operations")) {
                        String op = operation.path("operation").asText(), pid = defaults.get(type.path("type").asText()).get(op);
                        assertEquals(pid, operation.path("projectId").asText()); Element project = projects.get(pid); assertNotNull(project);
                        for (String direction : Arrays.asList("request", "response")) {
                            String tag = direction.equals("request") ? "Request" : "Response";
                            for (JsonNode node : operation.path(direction)) {
                                String path = node.path("path").asText(); Element item = null;
                                for (Element candidate : all(project, "DataExchangeProjectItem")) if (path.equals(text(candidate, "Path"))) item = candidate;
                                assertNotNull(item); Element config = child(child(item, tag), tag); assertNotNull(config);
                                Element info = infos.get(path); assertNotNull(info); Map<String, String> mapping = mappings(info);
                                boolean request = direction.equals("request"), keyMode = request && operation.path("keyMode").asBoolean();
                                String props = text(config, "Properties"), keyProps = "";
                                if (request) {
                                    Element locators = child(info, "DataLocators"), locator = null;
                                    if (locators != null) for (Node candidate = locators.getFirstChild(); candidate != null; candidate = candidate.getNextSibling())
                                        if (candidate instanceof Element && text((Element) candidate, "Id").equals(text(config, "DataLocator"))) locator = (Element) candidate;
                                    keyProps = locator == null ? "" : text(locator, "Properties");
                                }
                                if (request && (keyMode || props.isEmpty())) props = keyProps;
                                Set<String> expected = new HashSet<>();
                                if (!props.isEmpty()) for (String property : props.split(",")) {
                                    String alias = mapping.get(property);
                                    if (keyMode) assertNotNull(alias, property);
                                    if (alias != null) assertTrue(expected.add(alias), alias);
                                }
                                if (request && !keyMode && op.equals("Update") && !keyProps.isEmpty())
                                    for (String property : keyProps.split(",")) if (mapping.get(property) != null) expected.add(mapping.get(property));
                                for (JsonNode other : operation.path(direction)) {
                                    String nested = other.path("path").asText(); if (nested.isEmpty()) continue;
                                    int dot = nested.lastIndexOf('.'); String parent = dot < 0 ? "" : nested.substring(0, dot);
                                    if (!parent.equals(path)) continue;
                                    String property = dot < 0 ? nested : nested.substring(dot + 1), alias = mapping.get(property);
                                    if (alias != null) expected.add(alias);
                                    else { assertTrue(other.path("unbound").asBoolean()); unbound++; }
                                }
                                assertEquals(expected, fields(Class.forName(prefix(group, direction) + node.path("className").asText())).keySet(),
                                        type.path("type").asText() + "/" + op + "/" + direction + "/" + path);
                            }
                        }
                        count++;
                    }
                }
            }
        }
        assertEquals(803, count); assertEquals(13, unbound);
    }

    /** Independently retain project inputs without inventing a data_keys binding absent from the ZIP. */
    @Test void everyKeyOperationPreservesProjectPropertiesAndExplicitlyMarksEightUnclosedBindings() throws Exception {
        Set<String> affected = new TreeSet<>(); int keyOperations = 0, extraProperties = 0;
        try (ZipFile zip = new ZipFile(archive().toFile())) {
            for (JsonNode group : Data.MANIFEST.path("groups")) {
                Document services = xml(zip, group.path("group").asText(), "StdRestfulInfoContainer.dcxml");
                for (JsonNode type : group.path("types")) {
                    Document exchange = xml(zip, type.path("type").asText(), "DataExchangeProjectContainer.dcxml");
                    Map<String, Element> infos = new HashMap<>(), projects = new HashMap<>();
                    for (Element info : all(exchange.getDocumentElement(), "DataExchangeInfo")) infos.put(text(info, "Path"), info);
                    for (Element project : all(exchange.getDocumentElement(), "DataExchangeProject")) projects.put(text(project, "Id"), project);
                    for (JsonNode operation : type.path("operations")) {
                        Element method = null;
                        for (Element candidate : all(services.getDocumentElement(), "StdMethodInfomation"))
                            if (operation.path("service").asText().equals(text(candidate, "ServiceNameAlias"))) method = candidate;
                        assertNotNull(method);
                        List<Element> parameters = all(method, "Parameter");
                        if (!"dataKeys".equals(text(parameters.get(0), "Name"))) continue;
                        assertEquals("data_keys", text(parameters.get(0), "Alias"));
                        assertTrue(operation.path("keyMode").asBoolean()); keyOperations++;
                        String projectId = null;
                        for (Element parameter : parameters) if ("dataExchangeProjectID".equals(text(parameter, "Name")))
                            projectId = JSON.readTree(text(parameter, "DefaultValue")).textValue();
                        assertEquals(projectId, operation.path("projectId").asText());
                        Element project = projects.get(projectId); assertNotNull(project);
                        for (JsonNode node : operation.path("request")) {
                            String path = node.path("path").asText(); Element item = null;
                            for (Element candidate : all(project, "DataExchangeProjectItem")) if (path.equals(text(candidate, "Path"))) item = candidate;
                            assertNotNull(item); Element request = child(child(item, "Request"), "Request"), info = infos.get(path);
                            Set<String> declared = propertySet(text(request, "Properties"));
                            Element locator = null;
                            Element locators = child(info, "DataLocators");
                            if (locators != null) for (Node candidate = locators.getFirstChild(); candidate != null; candidate = candidate.getNextSibling())
                                if (candidate instanceof Element && text((Element) candidate, "Id").equals(text(request, "DataLocator"))) locator = (Element) candidate;
                            Set<String> keys = propertySet(text(locator, "Properties"));
                            Map<String, String> aliases = mappings(info);
                            Set<String> extras = new TreeSet<>(declared); extras.removeAll(keys);
                            Set<String> retained = new TreeSet<>();
                            for (JsonNode pending : node.path("unresolvedRequestProperties")) {
                                String property = pending.path("property").asText(); assertTrue(retained.add(property));
                                assertEquals(aliases.get(property), pending.path("exchangeAlias").asText());
                                assertTrue(pending.has("jsonPath") && pending.get("jsonPath").isNull());
                                assertEquals("WIRE_BINDING_UNCONFIRMED", pending.path("reason").asText());
                            }
                            assertEquals(extras, retained, type.path("type").asText() + "/" + operation.path("operation").asText());
                            if (!extras.isEmpty()) {
                                assertEquals("DEFERRED", operation.path("lifecycleStatus").asText());
                                assertEquals("CONTRACT_UNVERIFIED", operation.path("contractStatus").asText());
                                affected.add(type.path("type").asText() + "/" + operation.path("operation").asText());
                                extraProperties += extras.size();
                            }
                            Set<String> bound = new TreeSet<>();
                            for (JsonNode field : node.path("fields")) if (!field.has("childPath")) {
                                String property = field.path("property").asText();
                                assertEquals(aliases.get(property), field.path("alias").asText());
                                assertTrue(bound.add(property));
                            }
                            assertEquals(keys, bound); // Do not silently promote project fields into locator-key JSON.
                        }
                        Map<String, JsonNode> nodes = new HashMap<>();
                        for (JsonNode node : operation.path("request")) nodes.put(node.path("path").asText(), node);
                        Object key = input(prefix(group, "request"), nodes.get(""), nodes);
                        assertEquals(fields(key.getClass()).size(), JSON.valueToTree(key).size());
                    }
                }
            }
        }
        assertEquals(709, keyOperations); assertEquals(10, extraProperties);
        assertEquals(new TreeSet<>(Arrays.asList(
                "OAPI_AP_EMP_CLAIM_DOC/ReqConfirm", "OAPI_AP_EMP_LOAN_DOC/ReqConfirm",
                "OAPI_PO_SUPPLIER/ReqApproval", "OAPI_PO_SUPPLIER_FI/ReqConfirm", "OAPI_PO_SUPPLIER_PURCHASE/ReqConfirm",
                "OAPI_SD_CUSTOMER/ReqApproval", "OAPI_SD_CUSTOMER_FI/ReqConfirm", "OAPI_SD_CUSTOMER_SALES/ReqConfirm")), affected);
    }

    private static Set<String> propertySet(String value) {
        Set<String> result = new TreeSet<>();
        if (!value.isEmpty()) result.addAll(Arrays.asList(value.split(",")));
        return result;
    }

    @Test void allTypedRequestsAndResponseNodesSerializeSnapshotsWithExactAliases() throws Exception {
        int requests = 0, responses = 0;
        for (JsonNode group : Data.MANIFEST.path("groups")) for (JsonNode type : group.path("types")) {
            String prefix = prefix(group, "request");
            for (JsonNode operation : type.path("operations")) {
                Map<String, JsonNode> nodes = new HashMap<>();
                for (JsonNode node : operation.path("request")) nodes.put(node.path("path").asText(), node);
                Object data = input(prefix, nodes.get(""), nodes);
                JsonNode expected = JSON.valueToTree(data);
                assertFalse(expected.has("dataExchangeProjectID"));
                assertEquals(fields(data.getClass()).size(), expected.size());
                ObjectNode snapshot = JSON.valueToTree(data);
                snapshot.removeAll();
                assertEquals(expected, JSON.valueToTree(data));
                requests++;
                for (JsonNode node : operation.path("response")) {
                    Class<?> cls = Class.forName(prefix(group, "response") + node.path("className").asText());
                    ObjectNode fixture = JSON.createObjectNode().put("fixture_unknown", true);
                    for (Map.Entry<String, Field> field : fields(cls).entrySet()) {
                        if (List.class.isAssignableFrom(field.getValue().getType())) fixture.putArray(field.getKey());
                        else fixture.set(field.getKey(), JSON.valueToTree(scalar(field.getValue().getType())));
                    }
                    E10ObservedRecord record = (E10ObservedRecord) cls.getMethod("from", JsonNode.class).invoke(null, fixture);
                    assertEquals(fixture, JSON.valueToTree(record)); responses++;
                }
            }
        }
        assertEquals(803, requests); assertEquals(1127, responses);
    }

    @Test void missingDefinitionQueriesReturnRawRowsWithoutInventingBusinessFields() throws Exception {
        local("0", "{\"rows\":[{\"fixture_unknown\":null}]}", client -> {
            E10QueryBusinessResponse<JsonNode> result = new OapiApGateway(client).expPayableDoc().query(E10QueryRequest.builder().build());
            assertTrue(result.getRows().get(0).path("fixture_unknown").isNull());
        });
        local("0", "{\"rows\":[]}", client -> assertTrue(new OapiBpmGateway(client).gpSignInfo().query(E10QueryRequest.builder().build()).getRows().isEmpty()));
        local("0", "{\"rows\":[]}", client -> assertTrue(new OapiCpGateway(client).mds().query(E10QueryRequest.builder().build()).getRows().isEmpty()));
    }

    @Test void missingDefinitionOperationsKeepRawSuccessAndThrowWithFullPartialResults() throws Exception {
        local("0", "{\"result\":{\"success\":[{\"fixture_unknown\":true}],\"error\":[]}}", client -> {
            E10OperationBusinessResponse<JsonNode> result = new OapiBpmGateway(client).gpSignInfo().create(new E10DataRequest());
            assertTrue(result.getRecords().get(0).path("fixture_unknown").booleanValue());
        });
        local("0", "{\"result\":{\"success\":[{}],\"error\":[{\"message\":\"fixture\"}]}}", client -> {
            E10Exception error = assertThrows(E10Exception.class, () -> new OapiCpGateway(client).mds().update(new E10DataRequest()));
            assertEquals(E10Exception.Reason.RESULT_ERROR, error.getReason());
            assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, error.getResponse().getItemStatus());
            assertEquals(1, error.getResponse().getParameter().path("result").path("success").size());
        });
    }

    @Test void rawResultNodesAreDefensiveAcrossRepeatedReadsAndListsAreReadOnly() throws Exception {
        local("0", "{\"rows\":[{\"fixture_unknown\":true}]}", client -> {
            E10QueryBusinessResponse<JsonNode> result = new OapiCpGateway(client).mds().query(E10QueryRequest.builder().build());
            ((ObjectNode) result.getRows().get(0)).removeAll();
            assertTrue(result.getRows().get(0).path("fixture_unknown").booleanValue());
            assertThrows(UnsupportedOperationException.class, () -> result.getRows().clear());
        });
        local("0", "{\"result\":{\"success\":[{\"fixture_unknown\":true}],\"error\":[]}}", client -> {
            E10OperationBusinessResponse<JsonNode> result = new OapiBpmGateway(client).gpSignInfo().create(new E10DataRequest());
            ((ObjectNode) result.getRecords().get(0)).removeAll();
            assertTrue(result.getRecords().get(0).path("fixture_unknown").booleanValue());
            assertThrows(UnsupportedOperationException.class, () -> result.getRecords().clear());
        });
    }

    private static Object scalar(Class<?> type) {
        if (type == String.class) return "fixture中文";
        if (type == JsonNode.class) return JSON.createObjectNode().putArray("future").addNull().add(true);
        if (type == Boolean.class) return Boolean.FALSE;
        if (type == BigDecimal.class) return new BigDecimal("1234567890123456789.125");
        if (type == BigInteger.class) return new BigInteger("123456789012345678901");
        throw new AssertionError("Unexpected field type " + type);
    }

    static Object input(String prefix, JsonNode node, Map<String, JsonNode> nodes) throws Exception {
        Object value = Class.forName(prefix + node.path("className").asText()).newInstance();
        for (JsonNode field : node.path("fields")) {
            String name = field.path("name").asText(), setter = "set" + Character.toUpperCase(name.charAt(0)) + name.substring(1);
            if (field.has("childPath")) value.getClass().getMethod(setter, List.class).invoke(value, Collections.singletonList(input(prefix, nodes.get(field.path("childPath").asText()), nodes)));
            else {
                Class<?> type = value.getClass().getDeclaredField(name).getType();
                assertEquals(field.path("kind").asText(), type.getSimpleName());
                assertFalse(field.path("typeSource").asText().isEmpty());
                Object sample = scalar(type);
                value.getClass().getMethod(setter, type).invoke(value, sample);
                assertEquals(sample, value.getClass().getMethod("get" + setter.substring(3)).invoke(value));
            }
        }
        return value;
    }
    private static Map<String, Field> fields(Class<?> cls) {
        Map<String, Field> result = new HashMap<>();
        for (Field f : cls.getDeclaredFields()) {
            JsonProperty alias = f.getAnnotation(JsonProperty.class); assertNotNull(alias);
            assertTrue(f.getName().matches("[a-z][A-Za-z0-9]*")); assertNull(result.put(alias.value(), f));
        }
        return result;
    }
    private static Document xml(ZipFile zip, String type, String file) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setFeature("http://xml.org/sax/features/external-general-entities", false);
        f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        try (InputStream in = zip.getInputStream(zip.getEntry("IntegrationObjects/" + type + "/" + file))) { return f.newDocumentBuilder().parse(in); }
    }
    private static List<Element> all(Element node, String tag) {
        List<Element> result = new ArrayList<>(); NodeList list = node.getElementsByTagNameNS("*", tag);
        for (int i = 0; i < list.getLength(); i++) result.add((Element) list.item(i)); return result;
    }
    private static Element child(Element node, String tag) {
        if (node != null) for (Node n = node.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element && tag.equals(n.getLocalName())) return (Element) n;
        return null;
    }
    private static String text(Element node, String tag) {
        Element c = child(node, tag); return c == null ? "" : (tag.equals("Alias") ? c.getTextContent() : c.getTextContent().trim());
    }
    private static Map<String, String> mappings(Element node) {
        Map<String, String> result = new HashMap<>();
        for (Element m : all(node, "PropertyMapping")) { String alias = text(m, "Alias"); if (!alias.isEmpty()) result.put(text(m, "Property"), alias); }
        return result;
    }
    private static Map<String, Map<String, String>> defaults(Document doc) throws Exception {
        Map<String, Map<String, String>> result = new HashMap<>();
        for (Element info : all(doc.getDocumentElement(), "StdRestfulInfo")) {
            Map<String, String> operations = result.computeIfAbsent(text(info, "TypeKey"), ignored -> new HashMap<>());
            for (Element method : all(info, "StdMethodInfomation")) for (Element p : all(method, "Parameter")) {
                String name = text(p, "Name");
                if (name.equals("queryProjectID") || name.equals("dataExchangeProjectID"))
                    operations.put(text(method, "MethodName"), JSON.readTree(text(p, "DefaultValue")).textValue());
            }
        }
        return result;
    }
    private static void local(String code, String parameter, Consumer<E10OapiClient> action) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fixture", exchange -> {
            try {
                while (exchange.getRequestBody().read() != -1) { }
                byte[] body = ("{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder().endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture")).requestTimeoutMillis(3000).build()) { action.accept(client); }
        finally { server.stop(0); }
    }
}
