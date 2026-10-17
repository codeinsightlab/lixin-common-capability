package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;

/** 公共查询结果，显式要求rows数组，不改变通用Client对其他响应形状的接受规则。 */
public final class E10QueryResult {
    /** 底座完整不可变快照，保留HTTP、execution及诊断。 */
    private final E10Response response;
    private E10QueryResult(E10Response response) { this.response = response; }
    /** 从已解析响应提取，不重发HTTP；缺失/null/错误类型均抛PROTOCOL并保留原始节点。 */
    public static E10QueryResult from(E10Response response) {
        E10ContractSupport.required(response);
        JsonNode parameter = response.getParameter();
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
    public JsonNode getRows() { return response.getParameter().get("rows"); }
    /** cnt原始节点；MissingNode、NullNode及原始值可区分，不补0或推定类型。 */
    public JsonNode getCnt() { return response.getParameter().path("cnt"); }
}
