package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.request.E10BaseRequest;
import com.lixin.capability.digiwin.e10.request.E10DataKeysRequest;
import com.lixin.capability.digiwin.e10.request.E10DataRequest;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10GatewayResponse;
import com.lixin.capability.digiwin.e10.response.E10ItemQueryResponse;
import com.lixin.capability.digiwin.e10.response.E10QueryGatewayResponse;
import java.util.function.Function;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * 分组Gateway共用的参数映射与调用入口。Client由调用方持有和关闭；Gateway不创建连接或重试。
 * Gateway可并发复用，调用时不要并发修改同一个可变Request。
 */
public abstract class E10Gateway {
    /** 初始化后只读共享的参数映射器，不改变底座传输序列化。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** Catalog Query允许的外部别名。 */
    private static final Set<String> QUERY_FIELDS = fields("queryProjectID", "page_size", "page_no",
            "is_get_schema", "is_get_count", "conditions", "orders");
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

    /** 返回鼎捷原始OAPI分组名。 */
    public final String getGroup() { return group; }

    /** 映射Query公共参数，直接委托底座并保留其错误分类。 */
    protected final E10GatewayResponse executeQuery(String serviceName, E10QueryRequest request) {
        return executeResponse(serviceName, request, QUERY_FIELDS);
    }

    /** 映射键值公共参数；业务键内容由调用方提供。 */
    protected final E10GatewayResponse executeKeys(String serviceName, E10DataKeysRequest request) {
        return executeResponse(serviceName, request, KEY_FIELDS);
    }

    /** 映射数据公共参数；不实现业务校验或幂等。 */
    protected final E10GatewayResponse executeData(String serviceName, E10DataRequest request) {
        return executeResponse(serviceName, request, DATA_FIELDS);
    }

    /** 仅对已取得真实样例的品号查询增加类型视图；协议失败仍由原Client抛出。 */
    protected final E10ItemQueryResponse executeItemQuery(String serviceName, E10QueryRequest request) {
        E10GatewayResponse received = executeResponse(serviceName, request, QUERY_FIELDS);
        try {
            return received.getFailure().isPresent()
                    ? E10ItemQueryResponse.fromFailure(received.getFailure().get())
                    : E10ItemQueryResponse.from(received.getTransportResponse());
        } catch (IllegalArgumentException e) {
            E10Response response = received.getTransportResponse();
            throw new E10Exception(E10Exception.Reason.PROTOCOL, E10Exception.Outcome.RESPONSE_RECEIVED,
                    response.getHttpStatus(), response.getRawResponse(), response.getCorrelationId(), response, e);
        }
    }

    /** 使用已取得真实字段证据的行映射；类型异常保留HTTP与完整原始响应。 */
    protected final <T> E10QueryGatewayResponse<T> executeTypedQuery(
            String serviceName, E10QueryRequest request, Function<JsonNode, T> mapper) {
        E10GatewayResponse received = executeResponse(serviceName, request, QUERY_FIELDS);
        try {
            return new E10QueryGatewayResponse<T>(received, mapper);
        } catch (IllegalArgumentException e) {
            E10Response response = received.getTransportResponse();
            throw new E10Exception(E10Exception.Reason.PROTOCOL, E10Exception.Outcome.RESPONSE_RECEIVED,
                    response.getHttpStatus(), response.getRawResponse(), response.getCorrelationId(), response, e);
        }
    }

    /** Gateway正常返回HTTP失败和可解析业务失败；网络/JSON/协议错误保持异常，不吞未知结果。 */
    private E10GatewayResponse executeResponse(String serviceName, E10BaseRequest request, Set<String> allowedFields) {
        try {
            return new E10GatewayResponse(execute(serviceName, request, allowedFields));
        } catch (E10Exception e) {
            if (e.getReason() == E10Exception.Reason.HTTP_STATUS
                    || e.getReason() == E10Exception.Reason.EXECUTION
                    || e.getReason() == E10Exception.Reason.RESULT_ERROR) {
                return E10GatewayResponse.fromFailure(e);
            }
            throw e;
        }
    }

    private E10Response execute(String serviceName, E10BaseRequest request, Set<String> allowedFields) {
        if (request == null) throw invalid(null);
        JsonNode parameter;
        try { parameter = JSON.valueToTree(request); }
        catch (IllegalArgumentException e) { throw invalid(e); }
        if (parameter == null || !parameter.isObject()) throw invalid(null);
        Iterator<String> names = parameter.fieldNames();
        while (names.hasNext()) {
            if (!allowedFields.contains(names.next())) throw invalid(null);
        }
        // execute负责唯一的std_data包装；不猜默认值、必填业务字段或操作幂等性。
        return client.execute(serviceName, parameter);
    }

    private static E10Exception invalid(Throwable cause) {
        return new E10Exception(E10Exception.Reason.INVALID_REQUEST, E10Exception.Outcome.NOT_SENT,
                null, null, null, null, cause);
    }

    private static Set<String> fields(String... names) { return new HashSet<>(Arrays.asList(names)); }
}
