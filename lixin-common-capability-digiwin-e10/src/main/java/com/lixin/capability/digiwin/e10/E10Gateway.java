package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.request.E10BaseRequest;
import com.lixin.capability.digiwin.e10.request.E10DataKeysRequest;
import com.lixin.capability.digiwin.e10.request.E10DataRequest;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.*;
import java.util.function.Function;

import java.util.Arrays;
import java.util.List;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * 分组Gateway共用的参数映射与调用入口。Client由调用方持有和关闭；Gateway不创建连接或重试。
 * Gateway可并发复用，调用时不要并发修改同一个可变Request。正常返回前已检查HTTP和业务状态。
 */
public abstract class E10Gateway {
    /** 初始化后只读共享的参数映射器，不改变底座传输序列化。 */
    private static final ObjectMapper JSON = new ObjectMapper()
            .setNodeFactory(JsonNodeFactory.withExactBigDecimals(true));
    /** Catalog键值操作允许的外部别名。 */
    private static final Set<String> KEY_FIELDS = fields("data_keys", "dataExchangeProjectID");
    /** Catalog数据操作允许的外部别名。 */
    private static final Set<String> DATA_FIELDS = fields("datas", "dataExchangeProjectID");
    /** 调用方拥有生命周期的共享Client。 */
    private final E10OapiClient client;
    /** 原始OAPI分组名。 */
    private final String group;

    /** 复用已显式配置身份/endpoint的Client，不取得其资源所有权。 */
    protected E10Gateway(E10OapiClient client, String group) {
        if (client == null) throw E10OapiClient.configuration("gateway client is required");
        this.client = client;
        this.group = group;
    }

    /** 分组链式访问与 Registry.get 共用同一业务 Gateway。 */
    protected final <T extends E10Gateway> T gateway(Class<T> type) {
        return client.gateways.get(type);
    }

    /** 返回鼎捷原始OAPI分组名。 */
    public final String getGroup() { return group; }

    /** 按DCXML/样本定义映射Query；返回前完成数据结构检查。 */
    protected final <T> E10QueryBusinessResponse<T> executeTypedQuery(
            String serviceName, E10QueryRequest request, Function<JsonNode, T> mapper) {
        try {
            if (request == null) throw E10Exception.invalidRequest();
            E10Response received = client.execute(serviceName, request.toParameterNode());
            return new E10QueryBusinessResponse<>(received, mapper);
        } catch (E10Exception e) { throw e.forService(serviceName); }
    }

    /** 仅在调用时将业务项映射到服务默认项目。空列表按原协议发送，拒绝空引用及混用其他操作的项。 */
    protected final <R, T> E10OperationBusinessResponse<T> executeExchange(
            String service, String project, String alias, Class<R> type, List<R> items, Function<JsonNode, T> mapper) {
        try {
            if (items == null) throw E10Exception.invalidRequest();
            for (Object item : items) if (!type.isInstance(item)) throw E10Exception.invalidRequest();
            ObjectNode parameter = JSON.createObjectNode().put("dataExchangeProjectID", project);
            try {
                parameter.set(alias, JSON.valueToTree(items));
            } catch (IllegalArgumentException e) {
                throw new E10Exception(E10Exception.Reason.INVALID_REQUEST, E10Exception.Outcome.NOT_SENT,
                        null, null, null, null, e);
            }
            return new E10OperationBusinessResponse<>(client.execute(service, parameter), mapper);
        } catch (E10Exception e) { throw e.forService(service); }
    }

    /** 键值操作直接返回已验证的项目业务数据，失败/部分成功仍保留在原异常。 */
    protected final <T> E10OperationBusinessResponse<T> executeTypedKeys(
            String serviceName, E10DataKeysRequest request, Function<JsonNode, T> mapper) {
        try {
            return new E10OperationBusinessResponse<>(execute(serviceName, request, KEY_FIELDS), mapper);
        } catch (E10Exception e) { throw e.forService(serviceName); }
    }

    /** 数据操作直接返回成功业务数据，不引入自动重试或业务幂等。 */
    protected final <T> E10OperationBusinessResponse<T> executeTypedData(
            String serviceName, E10DataRequest request, Function<JsonNode, T> mapper) {
        try {
            return new E10OperationBusinessResponse<>(execute(serviceName, request, DATA_FIELDS), mapper);
        } catch (E10Exception e) { throw e.forService(serviceName); }
    }

    private E10Response execute(String serviceName, E10BaseRequest request, Set<String> allowedFields) {
        if (request == null) throw E10Exception.invalidRequest();
        JsonNode parameter;
        try { parameter = JSON.valueToTree(request); }
        catch (IllegalArgumentException e) {
            throw new E10Exception(E10Exception.Reason.INVALID_REQUEST, E10Exception.Outcome.NOT_SENT,
                    null, null, null, null, e);
        }
        if (parameter == null || !parameter.isObject()) throw E10Exception.invalidRequest();
        Iterator<String> names = parameter.fieldNames();
        while (names.hasNext()) {
            if (!allowedFields.contains(names.next())) throw E10Exception.invalidRequest();
        }
        // execute负责唯一的std_data包装；不猜默认值、必填业务字段或操作幂等性。
        return client.execute(serviceName, parameter);
    }

    private static Set<String> fields(String... names) { return new HashSet<>(Arrays.asList(names)); }
}
