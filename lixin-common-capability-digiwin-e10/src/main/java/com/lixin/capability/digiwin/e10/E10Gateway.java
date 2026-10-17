package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lixin.capability.digiwin.e10.request.E10BaseRequest;
import com.lixin.capability.digiwin.e10.request.E10DataKeysRequest;
import com.lixin.capability.digiwin.e10.request.E10DataRequest;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.*;
import java.util.function.Function;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * 分组Gateway共用的参数映射与调用入口。Client由调用方持有和关闭；Gateway不创建连接或重试。
 * Gateway可并发复用，调用时不要并发修改同一个可变Request。正常返回前已检查HTTP和业务状态。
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

    /** 公共Query：内部检查HTTP/业务状态，仅返回成功业务结果，不猜测未知项目字段。 */
    protected final E10BusinessResponse executeQuery(String serviceName, E10QueryRequest request) {
        return new E10BusinessResponse(execute(serviceName, request, QUERY_FIELDS));
    }

    /** 公共键值操作：HTTP/业务失败直接抛底座原异常。 */
    protected final E10BusinessResponse executeKeys(String serviceName, E10DataKeysRequest request) {
        return new E10BusinessResponse(execute(serviceName, request, KEY_FIELDS));
    }

    /** 公共数据操作：不吞部分成功、未知状态或网络错误。 */
    protected final E10BusinessResponse executeData(String serviceName, E10DataRequest request) {
        return new E10BusinessResponse(execute(serviceName, request, DATA_FIELDS));
    }

    /** 品号查询在返回前完成成功rows的类型校验，外部直接读取getRows。 */
    protected final E10ItemBusinessResponse executeItemQuery(String serviceName, E10QueryRequest request) {
        E10Response received = execute(serviceName, request, QUERY_FIELDS);
        try { return new E10ItemBusinessResponse(received); }
        catch (IllegalArgumentException cause) { throw protocol(received, cause); }
    }

    /** 按DCXML/样本定义映射Query；返回前完成数据结构检查。 */
    protected final <T> E10QueryBusinessResponse<T> executeTypedQuery(
            String serviceName, E10QueryRequest request, Function<JsonNode, T> mapper) {
        E10Response received = execute(serviceName, request, QUERY_FIELDS);
        try { return new E10QueryBusinessResponse<T>(received, mapper); }
        catch (IllegalArgumentException cause) { throw protocol(received, cause); }
    }

    /** 键值操作直接返回已验证的项目业务数据，失败/部分成功仍保留在原异常。 */
    protected final <T> E10OperationBusinessResponse<T> executeTypedKeys(
            String serviceName, E10DataKeysRequest request, Function<JsonNode, T> mapper) {
        return operation(execute(serviceName, request, KEY_FIELDS), mapper);
    }

    /** 数据操作直接返回成功业务数据，不引入自动重试或业务幂等。 */
    protected final <T> E10OperationBusinessResponse<T> executeTypedData(
            String serviceName, E10DataRequest request, Function<JsonNode, T> mapper) {
        return operation(execute(serviceName, request, DATA_FIELDS), mapper);
    }

    /** 在网关边界完成已知项目成功数据校验，避免正常返回后才发现协议错误。 */
    private static <T> E10OperationBusinessResponse<T> operation(E10Response source, Function<JsonNode, T> mapper) {
        E10OperationBusinessResponse<T> result = new E10OperationBusinessResponse<T>(source, mapper);
        result.getRecords();
        return result;
    }

    /** 只转换结构映射错误，保留已收到的HTTP/完整响应及本地cause。 */
    private static E10Exception protocol(E10Response source, IllegalArgumentException cause) {
        return new E10Exception(E10Exception.Reason.PROTOCOL, E10Exception.Outcome.RESPONSE_RECEIVED,
                source.getHttpStatus(), source.getRawResponse(), source.getCorrelationId(), source, cause);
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
