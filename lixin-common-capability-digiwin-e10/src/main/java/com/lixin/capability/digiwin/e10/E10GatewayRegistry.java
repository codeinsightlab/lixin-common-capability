package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单个 E10 连接配置的应用级入口。通过 E10OapiClient.builder().buildRegistry() 创建。
 * 获取与关闭只在短临界区内串行，网络请求不在锁内执行。
 */
public final class E10GatewayRegistry implements AutoCloseable {
    private final ConcurrentHashMap<Class<?>, E10Gateway> cache = new ConcurrentHashMap<>();
    private E10OapiClient client;

    // Each client creates exactly one registry. No public adoption of externally owned clients.
    E10GatewayRegistry(E10OapiClient client) {
        this.client = client;
    }

    /** 首次访问时创建并复用指定分组或业务 Gateway。空值和非目录类型拒绝发送。 */
    public synchronized <T> T get(Class<T> type) {
        E10OapiClient shared = requireOpen();
        if (type == null) throw E10Exception.invalidRequest();
        return type.cast(cache.computeIfAbsent(type, key -> E10GatewayFactories.create(key, shared)));
    }

    /** 通用协议调用复用同一连接池，不暴露可被调用方单独关闭的 Client。 */
    public E10Response execute(String serviceName, JsonNode parameter) {
        return requireOpen().execute(serviceName, parameter);
    }

    private synchronized E10OapiClient requireOpen() {
        if (client == null) {
            throw new E10Exception(E10Exception.Reason.CLOSED, E10Exception.Outcome.NOT_SENT,
                    null, null, null, null, null);
        }
        return client;
    }

    /** 幂等关闭。已交付的 Gateway 同步失效，在途请求立即中止，不推断 ERP 执行结果。 */
    @Override public synchronized void close() {
        if (client == null) return;
        E10OapiClient owned = client;
        client = null;
        cache.clear();
        owned.closeTransport();
    }
}
