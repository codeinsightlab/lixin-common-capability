package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.conn.ConnectTimeoutException;
import org.apache.http.conn.ConnectionPoolTimeoutException;
import org.apache.http.entity.ByteArrayEntity;
import org.apache.http.entity.ContentType;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.apache.http.client.protocol.HttpClientContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLHandshakeException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.lixin.capability.digiwin.e10.E10Exception.Outcome.*;
import static com.lixin.capability.digiwin.e10.E10Exception.Reason.*;

/** Thread-safe standalone transport. No retries, redirects, credential refresh, or business state handling. */
public final class E10OapiClient implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(E10OapiClient.class);
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private final URI endpoint;
    private final E10Host host;
    private final E10Service service;
    private final Clock clock;
    private final ZoneOffset zone;
    private final int requestTimeoutMillis, maxResponseBytes;
    private final ObjectMapper json = new ObjectMapper()
            .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true))
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .disable(JsonParser.Feature.INCLUDE_SOURCE_IN_LOCATION);
    private final ObjectMapper headerJson = new ObjectMapper().enable(JsonGenerator.Feature.ESCAPE_NON_ASCII);
    private final CloseableHttpClient http;
    private final ScheduledThreadPoolExecutor deadlines;
    private final Set<HttpPost> active = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    private E10OapiClient(Builder b, URI endpoint, ZoneOffset zone) {
        this.endpoint = endpoint; this.host = b.host; this.service = b.service;
        this.clock = b.clock; this.zone = zone;
        this.requestTimeoutMillis = b.requestTimeoutMillis; this.maxResponseBytes = b.maxResponseBytes;
        PoolingHttpClientConnectionManager pool = new PoolingHttpClientConnectionManager();
        pool.setMaxTotal(b.maxConnections);
        pool.setDefaultMaxPerRoute(b.maxConnections);
        pool.setValidateAfterInactivity(2000);
        RequestConfig config = RequestConfig.custom()
                .setConnectTimeout(b.connectTimeoutMillis)
                .setConnectionRequestTimeout(b.connectionRequestTimeoutMillis)
                .setSocketTimeout(b.responseTimeoutMillis)
                .setRedirectsEnabled(false).setAuthenticationEnabled(false).build();
        http = HttpClients.custom().setConnectionManager(pool).setDefaultRequestConfig(config)
                .disableAutomaticRetries().disableRedirectHandling().disableCookieManagement()
                .disableAuthCaching().build();
        deadlines = new ScheduledThreadPoolExecutor(1, task -> {
            Thread thread = new Thread(task, "e10-oapi-deadline");
            thread.setDaemon(true);
            return thread;
        });
        deadlines.setRemoveOnCancelPolicy(true);
    }

    public static Builder builder() { return new Builder(); }

    /**
     * Executes exactly one POST. parameter is an unwrapped JSON object/array, copied before serialization.
     * All non-success outcomes throw E10Exception; partial results remain accessible through getResponse().
     * Do not mutate the supplied JsonNode concurrently while this method takes its snapshot.
     */
    public E10Response execute(String serviceName, JsonNode parameter) {
        String id = UUID.randomUUID().toString();
        long start = System.nanoTime();
        if (serviceName == null || !serviceName.matches("[A-Za-z0-9_.-]{1,200}")
                || parameter == null || (!parameter.isObject() && !parameter.isArray())
                || parameter.has("std_data")) {
            throw failure(INVALID_REQUEST, NOT_SENT, null, null, id, null, null);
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
            throw failure(INVALID_REQUEST, NOT_SENT, null, null, id, null, e);
        }

        AtomicBoolean timedOut = new AtomicBoolean();
        ScheduledFuture<?> deadline;
        synchronized (this) {
            if (closed) throw failure(CLOSED, NOT_SENT, null, null, id, null, null);
            active.add(post);
            deadline = deadlines.schedule(() -> { timedOut.set(true); post.abort(); },
                    requestTimeoutMillis, TimeUnit.MILLISECONDS);
        }
        HttpClientContext context = HttpClientContext.create();
        Integer status = null;
        String raw = null;
        String executionCode = null;
        try {
            try (CloseableHttpResponse received = http.execute(post, context)) {
                status = received.getStatusLine().getStatusCode();
                if (status < 200 || status >= 300) {
                    // Once observed, HTTP failure outranks any optional diagnostic body failure.
                    try {
                        raw = readBody(received.getEntity(), status, id, post);
                    } catch (E10Exception e) {
                        throw failure(HTTP_STATUS, e.getOutcome(), status, null, id, null, e);
                    } catch (IOException e) {
                        post.abort();
                        throw failure(HTTP_STATUS, UNKNOWN, status, null, id, null, e);
                    }
                    throw failure(HTTP_STATUS, RESPONSE_RECEIVED, status, raw, id, null, null);
                }
                raw = readBody(received.getEntity(), status, id, post);
            }
            if (timedOut.get()) throw failure(TIMEOUT, UNKNOWN, status, raw, id, null, null);
            E10Response response = parse(status, raw, id);
            executionCode = response.getExecution().getCode();
            if (response.getItemStatus() == E10Response.ItemStatus.UNKNOWN) {
                throw failure(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, response, null);
            }
            if (!response.isSuccess()) {
                throw failure(response.getExecutionStatus() != E10Response.ExecutionStatus.SUCCESS ? EXECUTION : RESULT_ERROR,
                        RESPONSE_RECEIVED, status, raw, id, response, null);
            }
            return response;
        } catch (IOException e) {
            // A successful TCP write is not evidence of ERP commit or rollback. Never replay here.
            boolean definitelyNotSent = e instanceof ConnectionPoolTimeoutException
                    || e instanceof ConnectTimeoutException || e instanceof ConnectException
                    || e instanceof UnknownHostException || e instanceof SSLHandshakeException;
            E10Exception.Reason reason = timedOut.get() || e instanceof SocketTimeoutException
                    || e instanceof ConnectTimeoutException ? TIMEOUT : CONNECTION;
            throw failure(reason, definitelyNotSent && !context.isRequestSent() ? NOT_SENT : UNKNOWN,
                    status, raw, id, null, e);
        } catch (IllegalStateException e) {
            if (!closed) throw e;
            throw failure(CLOSED, UNKNOWN, status, raw, id, null, e);
        } finally {
            deadline.cancel(false);
            active.remove(post);
            // Neither remote descriptions, raw messages, endpoint, identity, key, nor payload are logged.
            String safeCode = executionCode != null && executionCode.matches("[A-Za-z0-9_-]{1,32}")
                    ? executionCode : "unavailable";
            LOG.debug("E10 OAPI id={} service={} elapsedMs={} httpStatus={} executionCode={}",
                    id, serviceName, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), status, safeCode);
        }
    }

    private String readBody(HttpEntity entity, int status, String id, HttpPost post) throws IOException {
        if (entity == null) return "";
        try (InputStream input = entity.getContent(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            try {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() > maxResponseBytes - count) {
                        // Abort before stream close: HttpCore close() would otherwise drain the tail.
                        post.abort();
                        // A truncated body must never masquerade as the raw response.
                        throw failure(PROTOCOL, UNKNOWN, status, null, id, null, null);
                    }
                    output.write(buffer, 0, count);
                }
                try {
                    return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(output.toByteArray())).toString();
                } catch (CharacterCodingException e) {
                    throw failure(JSON_PARSE, RESPONSE_RECEIVED, status, null, id, null, e);
                }
            } catch (IOException | RuntimeException e) {
                // Cleanup of an incomplete/failed read must never consume an unbounded remainder.
                // Completed reads still close their entity/decompression stream and keep pool reuse.
                post.abort();
                throw e;
            }
        }
    }

    private E10Response parse(int status, String raw, String id) {
        JsonNode root;
        try {
            root = json.readTree(raw);
        } catch (JsonProcessingException e) {
            throw failure(JSON_PARSE, RESPONSE_RECEIVED, status, raw, id, null, e);
        }
        if (root == null || !root.isObject() || !root.path("std_data").isObject()
                || !root.path("std_data").path("execution").isObject()) {
            throw failure(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
        }
        JsonNode std = root.get("std_data"), execution = std.get("execution");
        if (!execution.path("code").isTextual() || execution.get("code").textValue().trim().isEmpty()) {
            throw failure(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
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
        if (!field.isTextual()) throw failure(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, null, null);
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
            throw failure(CONFIGURATION, NOT_SENT, null, null, null, null, e);
        }
    }

    private static E10Exception failure(E10Exception.Reason reason, E10Exception.Outcome outcome,
                                       Integer status, String raw, String id, E10Response response, Throwable cause) {
        return new E10Exception(reason, outcome, status, raw, id, response, cause);
    }

    static E10Exception configuration(String safeDetail) {
        return failure(CONFIGURATION, NOT_SENT, null, null, null, null, new IllegalArgumentException(safeDetail));
    }
    static String required(String value, String field) {
        if (value == null || value.trim().isEmpty()) throw configuration(field + " must be provided");
        return value;
    }

    /** Aborts outstanding requests, closes the owned connection pool, and terminates the deadline scheduler. */
    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        for (HttpPost post : active) post.abort();
        deadlines.shutdownNow();
        try { http.close(); }
        catch (IOException e) { throw failure(CLOSED, NOT_SENT, null, null, null, null, e); }
    }

    public static final class Builder {
        private String endpoint;
        private E10Host host;
        private E10Service service;
        private Clock clock = Clock.systemUTC();
        private int connectTimeoutMillis = 3000, connectionRequestTimeoutMillis = 3000;
        private int responseTimeoutMillis = 10000, requestTimeoutMillis = 30000;
        private int maxConnections = 20, maxResponseBytes = 4 * 1024 * 1024;
        private Builder() { }
        public Builder endpoint(String value) { endpoint = value; return this; }
        public Builder host(E10Host value) { host = value; return this; }
        public Builder service(E10Service value) { service = value; return this; }
        public Builder clock(Clock value) { clock = value; return this; }
        public Builder connectTimeoutMillis(int value) { connectTimeoutMillis = value; return this; }
        public Builder connectionRequestTimeoutMillis(int value) { connectionRequestTimeoutMillis = value; return this; }
        public Builder responseTimeoutMillis(int value) { responseTimeoutMillis = value; return this; }
        public Builder requestTimeoutMillis(int value) { requestTimeoutMillis = value; return this; }
        public Builder maxConnections(int value) { maxConnections = value; return this; }
        public Builder maxResponseBytes(int value) { maxResponseBytes = value; return this; }
        public E10OapiClient build() {
            required(endpoint, "endpoint");
            if (host == null || service == null || clock == null) throw configuration("host, service and clock are required");
            if (connectTimeoutMillis <= 0 || connectionRequestTimeoutMillis <= 0 || responseTimeoutMillis <= 0
                    || requestTimeoutMillis <= 0 || maxConnections <= 0 || maxResponseBytes <= 0) {
                throw configuration("timeouts and limits must be positive");
            }
            URI uri;
            ZoneOffset offset;
            try {
                uri = new URI(endpoint);
                if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                        || uri.getHost() == null || uri.getRawUserInfo() != null || uri.getFragment() != null
                        || uri.getPort() == 0 || uri.getPort() > 65535) {
                    throw configuration("endpoint must be an absolute HTTP(S) URL without userinfo or fragment");
                }
                offset = ZoneOffset.of(host.getTimezone());
            } catch (URISyntaxException | java.time.DateTimeException e) {
                throw configuration("endpoint or host.timezone is invalid; timezone must be a UTC offset such as +8");
            }
            return new E10OapiClient(this, uri, offset);
        }
    }
}
