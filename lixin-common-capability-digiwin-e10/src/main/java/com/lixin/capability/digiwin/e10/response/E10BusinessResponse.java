package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Execution;
import com.lixin.capability.digiwin.e10.E10Response;

/** HTTP响应内层的OAPI业务结果；HTTP成功不代表本层成功。 */
public class E10BusinessResponse {
    /** 底座不可变解析快照；本层不保存或伪造额外业务值。 */
    private final E10Response source;

    /** 从已解析的std_data构建业务视图。 */
    public E10BusinessResponse(E10Response source) {
        if (source == null) throw new IllegalArgumentException("parsed response is required");
        this.source = source;
    }

    /** OAPI整体执行信息；token_id仅为响应字段。 */
    public final E10Execution getExecution() { return source.getExecution(); }
    /** 完整业务parameter防御性副本，保留未知字段及null。 */
    public final JsonNode getParameter() { return source.getParameter(); }
    /** execution执行维度，非零码不能视为成功。 */
    public final E10Response.ExecutionStatus getExecutionStatus() { return source.getExecutionStatus(); }
    /** 逐项维度，包括部分成功，不因整体失败而丢弃。 */
    public final E10Response.ItemStatus getItemStatus() { return source.getItemStatus(); }
    /** 兼容合并状态；新调用方应分别读取两个状态维度。 */
    public final E10Response.Status getStatus() { return source.getStatus(); }
    /** 仅execution成功且逐项全部成功或不适用时为true。 */
    public final boolean isSuccess() { return source.isSuccess(); }
}
