package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;

/** 公共逐项错误：不建模data内的任何具体单据字段，不输出默认诊断文本。 */
public final class E10ItemError {
    /** 完整错误快照，包含未知字段，可能含敏感数据。 */
    private final JsonNode source;
    private E10ItemError(JsonNode source) { this.source = source.deepCopy(); }
    /** 已见message/stack为字符串；允许缺失/null，其他类型明确拒绝，不截取或强制转字符串。 */
    public static E10ItemError from(JsonNode error) {
        if (error == null || !error.isObject()) throw new IllegalArgumentException("operation error must be an object");
        textOrAbsent(error.path("message"));
        textOrAbsent(error.path("stack"));
        return new E10ItemError(error);
    }
    /** 每条错误独立保留message原始节点；缺失/null可区分，不只读取第一条错误。 */
    public JsonNode getMessage() { return source.path("message").deepCopy(); }
    /** 任意嵌套data防御性副本；缺失与显式null保持区别。 */
    public JsonNode getData() { return source.path("data").deepCopy(); }
    /** 敏感的服务端诊断原文，不转成Java堆栈，不用于普通日志。 */
    public JsonNode getStack() { return source.path("stack").deepCopy(); }
    /** 完整错误防御性副本，保留未知字段；禁止默认打印。 */
    public JsonNode getSource() { return source.deepCopy(); }
    /** 明确拒绝未知文本形状；异常消息不含远端内容。 */
    private static void textOrAbsent(JsonNode value) {
        if (!value.isMissingNode() && !value.isNull() && !value.isTextual())
            throw new IllegalArgumentException("operation message/stack must be text, null or absent");
    }
    /** 安全摘要，不输出message/data/stack或未知字段。 */
    @Override public String toString() { return "E10ItemError[diagnostic fields omitted]"; }
}
