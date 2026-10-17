package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10QueryResult;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** 已有字段证据的Query内层；不要求失败响应含成功rows。 */
public final class E10QueryBusinessResponse<T> extends E10BusinessResponse {
    /** 成功时的只读记录，失败时不存在，不伪造空列表。 */
    private final List<T> rows;
    /** 业务成功才解析记录；字段映射函数由固定Gateway提供。 */
    public E10QueryBusinessResponse(E10Response response, Function<JsonNode, T> mapper) {
        super(response);
        if (mapper == null) throw new IllegalArgumentException("row mapper is required");
        if (!isSuccess()) { rows = null; return; }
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
    /** 业务成功后读取类型化记录；失败不返回伪造空数据。 */
    public List<T> getRows() {
        if (rows == null) throw new IllegalStateException("query rows are unavailable for unsuccessful business response");
        return rows;
    }
}
