package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.lixin.capability.digiwin.e10.E10Execution;
import com.lixin.capability.digiwin.e10.E10Response;

/** 成功结果仅持有调用元数据和具体业务数据，失败由 E10Exception 表达。 */
public abstract class E10BusinessResponse {
    private final int httpStatus;
    private final String correlationId;
    private final E10Execution execution;
    private final E10Response.ItemStatus itemStatus;
    private final JsonNode metadata;

    E10BusinessResponse(E10Response source, JsonNode metadata) {
        if (!source.isSuccess()) throw new IllegalArgumentException("successful response is required");
        httpStatus = source.getHttpStatus();
        correlationId = source.getCorrelationId();
        execution = source.getExecution();
        itemStatus = source.getItemStatus();
        this.metadata = metadata;
    }

    /** HTTP 状态码。 */
    public final int getHttpStatus() { return httpStatus; }
    /** 本地关联标识。 */
    public final String getCorrelationId() { return correlationId; }
    /** 原始执行信息，可能包含敏感的响应字段，不默认序列化。 */
    @JsonIgnore public final E10Execution getExecution() { return execution; }
    /** 区分逐项全部成功和无逐项结果。 */
    public final E10Response.ItemStatus getItemStatus() { return itemStatus; }
    /** parameter 除 rows（查询）或 result.success（交换）之外的完整字段副本。 */
    @JsonIgnore public final JsonNode getMetadata() { return metadata.deepCopy(); }
    /** 只复制指定的附加字段。 */
    final JsonNode metadataField(String name) { return metadata.path(name).deepCopy(); }

    /**
     * 对通用JSON结果逐项复制，防止调用方修改节点后影响后续读取或并发共享。
     */
    @SuppressWarnings("unchecked")
    protected static <T> List<T> recordsSnapshot(List<T> records) {
        List<T> copy = null;
        for (int i = 0; i < records.size(); i++) {
            T value = records.get(i);
            if (value instanceof JsonNode) {
                if (copy == null) copy = new ArrayList<>(records);
                copy.set(i, (T) ((JsonNode) value).deepCopy());
            }
        }
        return copy == null ? records : Collections.unmodifiableList(copy);
    }
}
