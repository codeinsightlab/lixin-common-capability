package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** 公共数据交换结果；与底座共用ExecutionStatus/ItemStatus，不定义具体业务字段。 */
public final class E10OperationResult {
    /** 已解析完整响应；可能来自E10Exception.getResponse。 */
    private final E10Response response;
    /** error数组存在时的完整错误列表；字段缺失/null时不存在，不伪造数组。 */
    private final List<E10ItemError> errors;
    private E10OperationResult(E10Response response, List<E10ItemError> errors) {
        this.response = response;
        this.errors = errors == null ? null : Collections.unmodifiableList(errors);
    }
    /** 显式提取result，结构错误抛PROTOCOL保留原响应；不重新执行HTTP。 */
    public static E10OperationResult from(E10Response response) {
        E10ContractSupport.required(response);
        JsonNode parameter = response.parameterView(), result = parameter.path("result");
        if (!parameter.isObject()) throw E10ContractSupport.malformed(response, "operation parameter must be an object");
        if (result.isMissingNode()) throw E10ContractSupport.malformed(response, "operation result is missing");
        if (result.isNull()) throw E10ContractSupport.malformed(response, "operation result is null");
        if (!result.isObject()) throw E10ContractSupport.malformed(response, "operation result must be an object");
        JsonNode success = result.path("success"), error = result.path("error");
        if (!arrayOrAbsent(success) || !arrayOrAbsent(error))
            throw E10ContractSupport.malformed(response, "operation success/error must be arrays, null or absent");
        List<E10ItemError> values = null;
        if (error.isArray()) {
            values = new ArrayList<>();
            for (JsonNode item : error) {
                try { values.add(E10ItemError.from(item)); }
                catch (IllegalArgumentException e) {
                    throw E10ContractSupport.malformed(response, "operation error item has invalid object/text structure", e);
                }
            }
        }
        return new E10OperationResult(response, values);
    }
    /** 不把缺失/null替换为空数组，也不推定success项含docNo。 */
    public JsonNode getSuccess() { return response.parameterView().path("result").path("success").deepCopy(); }
    /**
     * 显式映射success数组，执行失败/部分成功不丢弃已有成功项。
     * 缺失/null返回Optional.empty；结构/映射错误抛PROTOCOL保留原始响应。
     */
    public <T> Optional<List<T>> mapSuccess(Function<JsonNode, T> mapper) {
        if (mapper == null) throw new IllegalArgumentException("success mapper is required");
        JsonNode success = response.parameterView().path("result").path("success");
        if (success.isMissingNode() || success.isNull()) return Optional.empty();
        E10ObservedRecord.Batch batch = new E10ObservedRecord.Batch();
        List<T> records = new ArrayList<>(success.size());
        try {
            for (JsonNode item : success) {
                T record = batch.map("result.success[" + records.size() + "]", item.deepCopy(), mapper);
                if (record == null) throw new IllegalArgumentException("success mapper cannot return null");
                records.add(record);
            }
            batch.verify();
        } catch (IllegalArgumentException cause) {
            throw E10ContractSupport.malformed(response, "operation success item mapping failed", cause);
        }
        return Optional.of(Collections.unmodifiableList(records));
    }
    /** 已知数据交换项目要求显式success数组；缺失/null不能伪造成空成功结果。 */
    public <T> List<T> requireSuccess(Function<JsonNode, T> mapper) {
        Optional<List<T>> records = mapSuccess(mapper);
        if (!records.isPresent()) throw E10ContractSupport.malformed(response, "operation success array is missing or null");
        return records.get();
    }
    /** error原始节点；可区分缺失/null/数组。 */
    public JsonNode getErrorNode() { return response.parameterView().path("result").path("error").deepCopy(); }
    /** error数组存在时返回只读完整列表，包括合法空数组；缺失/null时Optional.empty。 */
    public Optional<List<E10ItemError>> getErrors() { return Optional.ofNullable(errors); }
    /** 仅省略 result.success 数组，保留 result 内外的其他字段。 */
    public JsonNode getMetadata() {
        JsonNode parameter = response.parameterView();
        ObjectNode metadata = E10ContractSupport.without(parameter, "result");
        metadata.set("result", E10ContractSupport.without(parameter.get("result"), "success"));
        return metadata;
    }
    /** result完整防御性副本，保留额外字段。 */
    public JsonNode getResult() { return response.parameterView().path("result").deepCopy(); }
    /** 完整parameter防御性副本。 */
    public JsonNode getParameter() { return response.getParameter(); }
    /** 底座原始HTTP/execution/parameter/原文及诊断。 */
    public E10Response getResponse() { return response; }
    /** 整体执行维度，沿用底座权威状态。 */
    public E10Response.ExecutionStatus getExecutionStatus() { return response.getExecutionStatus(); }
    /** 逐项维度，两个空数组等不确定结果保持UNKNOWN。 */
    public E10Response.ItemStatus getItemStatus() { return response.getItemStatus(); }
    /** 只有整体成功且操作逐项全部成功才为true，不能只检查execution=0。 */
    public boolean isSuccess() {
        return getExecutionStatus() == E10Response.ExecutionStatus.SUCCESS
                && getItemStatus() == E10Response.ItemStatus.ALL_SUCCESS;
    }
    /** 接受未提供的分类字段，但不改变UNKNOWN或ALL_FAILED状态。 */
    private static boolean arrayOrAbsent(JsonNode value) { return value.isMissingNode() || value.isNull() || value.isArray(); }
}
