package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.lixin.capability.digiwin.e10.E10Execution;
import com.lixin.capability.digiwin.e10.E10Response;

/**
 * OAPI业务结果；Gateway已完成HTTP/业务校验，正常返回即可读取数据。
 */
public class E10BusinessResponse {
    /**
     * 底座不可变解析快照；本层不保存或伪造额外业务值。
     */
    private final E10Response source;

    /**
     * 从已通过状态检查的成功响应构建业务数据；失败结果不能构造成成功DTO。
     */
    public E10BusinessResponse(E10Response source) {
        if (source == null || !source.isSuccess())
            throw new IllegalArgumentException("successful response is required");
        this.source = source;
    }

    /**
     * OAPI整体执行信息；token_id仅为响应字段。
     */
    public final E10Execution getExecution() {
        return source.getExecution();
    }

    /**
     * 完整业务parameter防御性副本，保留未知字段及null。
     */
    public final JsonNode getParameter() {
        return source.getParameter();
    }

    /**
     * execution执行维度，非零码不能视为成功。
     */
    public final E10Response.ExecutionStatus getExecutionStatus() {
        return source.getExecutionStatus();
    }

    /**
     * 逐项维度，包括部分成功，不因整体失败而丢弃。
     */
    public final E10Response.ItemStatus getItemStatus() {
        return source.getItemStatus();
    }

    /**
     * 完整原始成功响应；可能敏感，不用于默认日志。
     */
    @JsonIgnore
    public final String getRawResponse() {
        return source.getRawResponse();
    }

    /**
     * 本地关联标识，便于调用方关联诊断。
     */
    public final String getCorrelationId() {
        return source.getCorrelationId();
    }

    /**
     * 高级诊断用不可变底座快照；正常调用无需再检查其HTTP/业务状态。
     */
    @JsonIgnore
    public final E10Response getTransportResponse() {
        return source;
    }

    /**
     * 诊断用合并状态；Gateway正常返回已表示成功，调用方无需重复判断。
     */
    public final E10Response.Status getStatus() {
        return source.getStatus();
    }

    /**
     * 仅execution成功且逐项全部成功或不适用时为true。
     */
    public final boolean isSuccess() {
        return source.isSuccess();
    }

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
