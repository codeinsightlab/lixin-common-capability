package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;

/** Detached response snapshot; rawResponse can contain sensitive data and is never logged by this client. */
public final class E10Response {
    /** Legacy combined view. Use the two independent status getters for new integrations. */
    public enum Status { SUCCESS, EXECUTION_FAILURE, RESULT_ERROR, PARTIAL_SUCCESS, PROTOCOL_FAILURE }
    public enum ExecutionStatus { SUCCESS, FAILURE, UNKNOWN }
    public enum ItemStatus { ALL_SUCCESS, PARTIAL_SUCCESS, ALL_FAILED, NOT_APPLICABLE, UNKNOWN }
    private final int httpStatus;
    private final E10Execution execution;
    private final JsonNode parameter;
    private final String rawResponse, correlationId;
    private final ExecutionStatus executionStatus;
    private final ItemStatus itemStatus;
    /** 仅由协议解析器创建，接管新解析且未对外暴露的 parameter 树。 */
    E10Response(int httpStatus, E10Execution execution, JsonNode parameter,
                String rawResponse, String correlationId, ExecutionStatus executionStatus, ItemStatus itemStatus) {
        this.httpStatus = httpStatus; this.execution = execution; this.parameter = parameter;
        this.rawResponse = rawResponse; this.correlationId = correlationId;
        this.executionStatus = executionStatus; this.itemStatus = itemStatus;
    }
    public int getHttpStatus() { return httpStatus; }
    public E10Execution getExecution() { return execution; }
    /** MissingNode means the response did not contain parameter. No synthetic parameter is invented. */
    public JsonNode getParameter() { return parameter.deepCopy(); }
    /** 仅供同包协议提取器只读检查。向外返回或传给调用方映射函数前复制目标子树。 */
    JsonNode parameterView() { return parameter; }
    public String getRawResponse() { return rawResponse; }
    public String getCorrelationId() { return correlationId; }
    public ExecutionStatus getExecutionStatus() { return executionStatus; }
    public ItemStatus getItemStatus() { return itemStatus; }
    public Status getStatus() {
        if (itemStatus == ItemStatus.UNKNOWN) return Status.PROTOCOL_FAILURE;
        if (executionStatus != ExecutionStatus.SUCCESS) return Status.EXECUTION_FAILURE;
        if (itemStatus == ItemStatus.PARTIAL_SUCCESS) return Status.PARTIAL_SUCCESS;
        if (itemStatus == ItemStatus.ALL_FAILED) return Status.RESULT_ERROR;
        return Status.SUCCESS;
    }
    public boolean isSuccess() {
        return executionStatus == ExecutionStatus.SUCCESS
                && (itemStatus == ItemStatus.ALL_SUCCESS || itemStatus == ItemStatus.NOT_APPLICABLE);
    }
}
