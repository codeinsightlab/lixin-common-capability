package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10QueryResult;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** 成功Query业务数据；Gateway在返回前完成HTTP、业务和已知rows结构检查。 */
public final class E10QueryBusinessResponse<T> extends E10BusinessResponse {
    /** 已完成映射的只读记录，合法空查询结果保留为空列表。 */
    private final List<T> rows;
    /** 映射成功记录；字段映射函数由固定Gateway提供。 */
    public E10QueryBusinessResponse(E10Response response, Function<JsonNode, T> mapper) {
        super(response);
        if (mapper == null) throw new IllegalArgumentException("row mapper is required");
        List<T> records = new ArrayList<>();
        for (JsonNode row : E10QueryResult.from(response).getRows()) {
            T record = mapper.apply(row);
            if (record == null) throw new IllegalArgumentException("row mapper cannot return null");
            records.add(record);
        }
        rows = Collections.unmodifiableList(records);
    }
    /** 查询总数的原始节点；缺失为MissingNode，null保留，不把未返回总数伪造为0。 */
    public JsonNode getCnt() { return getParameter().path("cnt"); }
    /** 直接读取类型化记录，无需再次检查协议状态。 */
    public List<T> getRows() {
        return recordsSnapshot(rows);
    }
}
