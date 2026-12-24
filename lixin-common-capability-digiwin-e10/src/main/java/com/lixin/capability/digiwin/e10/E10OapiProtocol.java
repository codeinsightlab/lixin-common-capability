package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.entity.ContentType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import static com.lixin.capability.digiwin.e10.E10Exception.Outcome.*;
import static com.lixin.capability.digiwin.e10.E10Exception.Reason.*;

/** E10 请求信封、签名和响应协议。无连接、重试或资源生命周期。 */
final class E10OapiProtocol {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private final E10Host host;
    private final E10Service service;
    private final Clock clock;
    private final ZoneOffset zone;
    private final ObjectMapper json = new ObjectMapper()
            .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true))
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .disable(JsonParser.Feature.INCLUDE_SOURCE_IN_LOCATION);
    private final ObjectMapper headerJson = new ObjectMapper().enable(JsonGenerator.Feature.ESCAPE_NON_ASCII);

    E10OapiProtocol(E10Host host, E10Service service, Clock clock, ZoneOffset zone) {
        this.host = host;
        this.service = service;
        this.clock = clock;
        this.zone = zone;
    }

    HttpPost request(URI endpoint, String serviceName, JsonNode parameter, String id) {
        if (serviceName == null || !serviceName.matches("[A-Za-z0-9_.-]{1,200}")
                || parameter == null || (!parameter.isObject() && !parameter.isArray())
                || parameter.has("std_data")) {
            throw new E10Exception(INVALID_REQUEST, NOT_SENT, null, null, id, null, null);
        }
        HttpPost post = new HttpPost(endpoint);
        try {
            ObjectNode h = headerJson.createObjectNode();
            h.put("ver", host.getVer()); h.put("prod", host.getProd()); h.put("timezone", host.getTimezone());
            h.put("ip", host.getIp()); h.put("id", host.getId()); h.put("lang", host.getLang());
            h.put("acct", host.getAcct());
            h.put("timestamp", TIMESTAMP.format(LocalDateTime.ofInstant(clock.instant(), zone)));
            ObjectNode s = headerJson.createObjectNode();
            s.put("prod", service.getProd()); s.put("ip", service.getIp());
            s.put("name", serviceName); s.put("id", service.getId());
            // These exact strings, serialized once, are both hashed and sent.
            String hostValue = headerJson.writeValueAsString(h);
            String serviceValue = headerJson.writeValueAsString(s);
            post.setHeader("Content-Type", "application/json");
            post.setHeader("digi-type", "sync");
            post.setHeader("digi-data-exchange-protocol", "1.0");
            post.setHeader("digi-host", hostValue);
            post.setHeader("digi-service", serviceValue);
            post.setHeader("digi-key", digest(hostValue + serviceValue));
            ObjectNode body = json.createObjectNode();
            body.putObject("std_data").set("parameter", parameter.deepCopy());
            post.setEntity(new ByteArrayEntity(json.writeValueAsBytes(body), ContentType.APPLICATION_JSON));
        } catch (JsonProcessingException e) {
            throw new E10Exception(INVALID_REQUEST, NOT_SENT, null, null, id, null, e);
        }
        return post;
    }

    E10Response parse(int status, String raw, String id) {
        JsonNode root;
        try {
            root = json.readTree(raw);
        } catch (JsonProcessingException e) {
            throw new E10Exception(JSON_PARSE, RESPONSE_RECEIVED, status, raw, id, null, e);
        }
        if (root == null || !root.isObject() || !root.path("std_data").isObject()
                || !root.path("std_data").path("execution").isObject()) {
            throw new E10Exception(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
        }
        JsonNode std = root.get("std_data"), execution = std.get("execution");
        if (!execution.path("code").isTextual() || execution.get("code").textValue().trim().isEmpty()) {
            throw new E10Exception(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
        }
        E10Execution value = new E10Execution(execution.get("code").textValue(),
                optionalText(execution, "sql_code", status, raw, id),
                optionalText(execution, "description", status, raw, id),
                optionalText(execution, "token_id", status, raw, id));
        JsonNode parameter = std.path("parameter");
        E10Response.ExecutionStatus executionStatus = "0".equals(value.getCode())
                ? E10Response.ExecutionStatus.SUCCESS : "-1".equals(value.getCode())
                ? E10Response.ExecutionStatus.FAILURE : E10Response.ExecutionStatus.UNKNOWN;
        return new E10Response(status, value, parameter, raw, id, executionStatus, itemStatus(parameter));
    }

    private E10Response.ItemStatus itemStatus(JsonNode parameter) {
        JsonNode result = parameter.path("result");
        if (result.isMissingNode()) return E10Response.ItemStatus.NOT_APPLICABLE;
        if (!result.isObject()) return E10Response.ItemStatus.UNKNOWN;
        JsonNode successes = result.path("success"), errors = result.path("error");
        if ((!successes.isMissingNode() && !successes.isNull() && !successes.isArray())
                || (!errors.isMissingNode() && !errors.isNull() && !errors.isArray())) {
            return E10Response.ItemStatus.UNKNOWN;
        }
        boolean hasSuccess = successes.isArray() && successes.size() > 0;
        boolean hasError = errors.isArray() && errors.size() > 0;
        if (hasSuccess && hasError) return E10Response.ItemStatus.PARTIAL_SUCCESS;
        if (hasError) return E10Response.ItemStatus.ALL_FAILED;
        if (hasSuccess) return E10Response.ItemStatus.ALL_SUCCESS;
        // A present result without classified items does not prove every item succeeded.
        return E10Response.ItemStatus.UNKNOWN;
    }

    private String optionalText(JsonNode node, String name, int status, String raw, String id) {
        JsonNode field = node.get(name);
        if (field == null || field.isNull()) return null;
        if (!field.isTextual()) throw new E10Exception(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
        return field.textValue();
    }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            char[] hex = "0123456789ABCDEF".toCharArray();
            StringBuilder result = new StringBuilder(32);
            for (byte b : bytes) result.append(hex[(b & 255) >>> 4]).append(hex[b & 15]);
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new E10Exception(CONFIGURATION, NOT_SENT, null, null, null, null, e);
        }
    }

}
