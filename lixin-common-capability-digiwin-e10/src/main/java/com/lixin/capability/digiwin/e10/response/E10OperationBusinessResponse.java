package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10OperationResult;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.List;
import java.util.function.Function;

/** 已通过HTTP/业务检查的数据交换结果；外部直接读取成功记录，失败结果由E10Exception保留。 */
public final class E10OperationBusinessResponse<T> extends E10BusinessResponse {
    /** 构造时已完成映射的只读记录；不延迟到调用方读取时才发现结构错误。 */
    private final List<T> records;

    /** 验证result并映射全部成功项，不重发HTTP或猜测success[].data包装。 */
    public E10OperationBusinessResponse(E10Response response, Function<JsonNode, T> mapper) {
        this(E10OperationResult.from(response), mapper);
    }

    private E10OperationBusinessResponse(E10OperationResult result, Function<JsonNode, T> mapper) {
        super(result.getResponse(), result.getMetadata());
        records = result.requireSuccess(mapper);
    }

    /** 直接读取成功记录；结构已校验，列表不可修改。 */
    public List<T> getRecords() { return recordsSnapshot(records); }
}
