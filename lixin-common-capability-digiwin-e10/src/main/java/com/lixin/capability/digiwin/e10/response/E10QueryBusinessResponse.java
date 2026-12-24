package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10QueryResult;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.List;
import java.util.function.Function;

/** 成功Query业务数据；Gateway在返回前完成HTTP、业务和已知rows结构检查。 */
public final class E10QueryBusinessResponse<T> extends E10BusinessResponse {
    /** 已完成映射的只读记录，合法空查询结果保留为空列表。 */
    private final List<T> rows;
    /** 映射成功记录；字段映射函数由固定Gateway提供。 */
    public E10QueryBusinessResponse(E10Response response, Function<JsonNode, T> mapper) {
        this(E10QueryResult.from(response), mapper);
    }

    private E10QueryBusinessResponse(E10QueryResult result, Function<JsonNode, T> mapper) {
        super(result.getResponse(), result.getMetadata());
        rows = result.mapRows(mapper);
    }
    /** 查询总数的原始节点；缺失为MissingNode，null保留，不把未返回总数伪造为0。 */
    public JsonNode getCnt() { return metadataField("cnt"); }
    /** 直接读取类型化记录，无需再次检查协议状态。 */
    public List<T> getRows() {
        return recordsSnapshot(rows);
    }
}
