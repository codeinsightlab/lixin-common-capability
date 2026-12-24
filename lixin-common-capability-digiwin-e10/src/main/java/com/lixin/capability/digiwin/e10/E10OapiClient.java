package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.conn.ConnectTimeoutException;
import org.apache.http.conn.ConnectionPoolTimeoutException;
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
import java.time.Clock;
import java.time.ZoneOffset;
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
    private final URI endpoint;
    private final E10OapiProtocol protocol;
    private final int requestTimeoutMillis, maxResponseBytes;
    private final CloseableHttpClient http;
    private final ScheduledThreadPoolExecutor deadlines;
    private final Set<HttpPost> active = ConcurrentHashMap.newKeySet();
    // One lifecycle monitor for acquisition, request admission and shutdown. Never held during HTTP.
    final E10GatewayRegistry gateways = new E10GatewayRegistry(this);
    private volatile boolean closed;

    private E10OapiClient(Builder b, URI endpoint, ZoneOffset zone) {
        this.endpoint = endpoint;
        this.protocol = new E10OapiProtocol(b.host, b.service, b.clock, zone);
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
                .evictExpiredConnections().evictIdleConnections(30, TimeUnit.SECONDS)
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
        try { return postOnce(serviceName, parameter); }
        catch (E10Exception e) { throw e.forService(serviceName); }
    }

    private E10Response postOnce(String serviceName, JsonNode parameter) {
        String id = UUID.randomUUID().toString();
        long start = System.nanoTime();
        HttpPost post = protocol.request(endpoint, serviceName, parameter, id);

        AtomicBoolean timedOut = new AtomicBoolean();
        ScheduledFuture<?> deadline;
        synchronized (gateways) {
            if (closed) throw new E10Exception(CLOSED, NOT_SENT, null, null, id, null, null);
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
                        throw new E10Exception(HTTP_STATUS, e.getOutcome(), status, null, id, null, e);
                    } catch (IOException e) {
                        post.abort();
                        throw new E10Exception(HTTP_STATUS, UNKNOWN, status, null, id, null, e);
                    }
                    throw new E10Exception(HTTP_STATUS, RESPONSE_RECEIVED, status, raw, id, null, null);
                }
                raw = readBody(received.getEntity(), status, id, post);
            }
            if (timedOut.get()) throw new E10Exception(TIMEOUT, UNKNOWN, status, raw, id, null, null);
            E10Response response = protocol.parse(status, raw, id);
            executionCode = response.getExecution().getCode();
            if (response.getItemStatus() == E10Response.ItemStatus.UNKNOWN) {
                throw new E10Exception(PROTOCOL, RESPONSE_RECEIVED, status, raw, id, response, null);
            }
            if (!response.isSuccess()) {
                throw new E10Exception(response.getExecutionStatus() != E10Response.ExecutionStatus.SUCCESS ? EXECUTION : RESULT_ERROR,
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
            throw new E10Exception(reason, definitelyNotSent && !context.isRequestSent() ? NOT_SENT : UNKNOWN,
                    status, raw, id, null, e);
        } catch (IllegalStateException e) {
            if (!closed) throw e;
            throw new E10Exception(CLOSED, UNKNOWN, status, raw, id, null, e);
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

    /** 仅解码已读取的字节，避免 toByteArray 再复制整份正文。初始容量不信任远端大长度。 */
    private static final class ResponseBuffer extends ByteArrayOutputStream {
        ResponseBuffer(long length, int limit) {
            super((int) Math.min(limit, length > 0 ? Math.min(length, 65536L) : 8192L));
        }

        String decode() throws CharacterCodingException {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(buf, 0, count)).toString();
        }
    }

    private String readBody(HttpEntity entity, int status, String id, HttpPost post) throws IOException {
        if (entity == null) return "";
        try (InputStream input = entity.getContent()) {
            ResponseBuffer output = new ResponseBuffer(entity.getContentLength(), maxResponseBytes);
            try {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() > maxResponseBytes - count) {
                        // Abort before stream close: HttpCore close() would otherwise drain the tail.
                        post.abort();
                        // A truncated body must never masquerade as the raw response.
                        throw new E10Exception(PROTOCOL, UNKNOWN, status, null, id, null, null);
                    }
                    output.write(buffer, 0, count);
                }
                try {
                    return output.decode();
                } catch (CharacterCodingException e) {
                    throw new E10Exception(JSON_PARSE, RESPONSE_RECEIVED, status, null, id, null, e);
                }
            } catch (IOException | RuntimeException e) {
                // Cleanup of an incomplete/failed read must never consume an unbounded remainder.
                // Completed reads still close their entity/decompression stream and keep pool reuse.
                post.abort();
                throw e;
            }
        }
    }

    static E10Exception configuration(String safeDetail) {
        return new E10Exception(CONFIGURATION, NOT_SENT, null, null, null, null, new IllegalArgumentException(safeDetail));
    }
    static String required(String value, String field) {
        if (value == null || value.trim().isEmpty()) throw configuration(field + " must be provided");
        return value;
    }

    /** Aborts outstanding requests, closes the owned connection pool, and terminates the deadline scheduler. */
    @Override public void close() { gateways.close(); }

    /** 仅由 Registry 在禁止新请求后调用。Apache HTTP Client 同时拥有连接池及清理线程。 */
    void closeTransport() {
        closed = true;
        for (HttpPost post : active) post.abort();
        deadlines.shutdownNow();
        try { http.close(); }
        catch (IOException e) { throw new E10Exception(CLOSED, NOT_SENT, null, null, null, null, e); }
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
        /** 创建单应用注册表及其专用 Client。只关闭注册表，不另行调用 build 创建第二个 Client。 */
        public E10GatewayRegistry buildRegistry() { return build().gateways; }

        /** 独立底座入口，调用方负责关闭返回的 Client。 */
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
