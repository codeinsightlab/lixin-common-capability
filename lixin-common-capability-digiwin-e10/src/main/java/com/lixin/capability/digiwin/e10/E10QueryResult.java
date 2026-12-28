package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** 公共查询结果，显式要求rows数组，不改变通用Client对其他响应形状的接受规则。 */
public final class E10QueryResult {
    /** 底座完整不可变快照，保留HTTP、execution及诊断。 */
    private final E10Response response;
    private E10QueryResult(E10Response response) { this.response = response; }
    /** 从已解析响应提取，不重发HTTP；缺失/null/错误类型均抛PROTOCOL并保留原始节点。 */
    public static E10QueryResult from(E10Response response) {
        E10ContractSupport.required(response);
        JsonNode parameter = response.parameterView();
        if (!parameter.isObject()) throw E10ContractSupport.malformed(response, "query parameter must be an object");
        JsonNode rows = parameter.path("rows");
        if (rows.isMissingNode()) throw E10ContractSupport.malformed(response, "query rows is missing");
        if (rows.isNull()) throw E10ContractSupport.malformed(response, "query rows is null");
        if (!rows.isArray()) throw E10ContractSupport.malformed(response, "query rows must be an array");
        return new E10QueryResult(response);
    }
    /** 原始响应；本模型不把查询结构合法提升为执行成功。 */
    public E10Response getResponse() { return response; }
    /** 完整parameter防御性副本，保留未知字段。 */
    public JsonNode getParameter() { return response.getParameter(); }
    /** rows数组防御性副本，不转换日期、数值或业务字段。 */
    public JsonNode getRows() { return response.parameterView().get("rows").deepCopy(); }
    /** 逐行传递独立副本，避免为映射再复制整页数组。映射结构错误保留行索引及完整响应。 */
    public <T> List<T> mapRows(Function<JsonNode, T> mapper) {
        if (mapper == null) throw new IllegalArgumentException("row mapper is required");
        JsonNode rows = response.parameterView().get("rows");
        E10ObservedRecord.Batch batch = new E10ObservedRecord.Batch();
        List<T> records = new ArrayList<>(rows.size());
        for (JsonNode row : rows) {
            try {
                T record = batch.map("rows[" + records.size() + "]", row.deepCopy(), mapper);
                if (record == null) throw new IllegalArgumentException("row mapper cannot return null");
                records.add(record);
            } catch (IllegalArgumentException cause) {
                throw E10ContractSupport.malformed(response, "invalid query rows[" + records.size() + "]", cause);
            }
        }
        try {
            batch.verify();
        } catch (E10ObservedRecord.FieldTypeError cause) {
            throw E10ContractSupport.malformed(response, "invalid query rows", cause);
        }
        return Collections.unmodifiableList(records);
    }
    /** 除 rows 外的 parameter 副本，包括 cnt、schema 和未知字段。 */
    public JsonNode getMetadata() { return E10ContractSupport.without(response.parameterView(), "rows"); }
    /** cnt原始节点；MissingNode、NullNode及原始值可区分，不补0或推定类型。 */
    public JsonNode getCnt() { return response.parameterView().path("cnt").deepCopy(); }
}
