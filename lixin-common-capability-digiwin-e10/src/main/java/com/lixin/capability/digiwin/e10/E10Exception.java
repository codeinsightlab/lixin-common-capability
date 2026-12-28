package com.lixin.capability.digiwin.e10;

/** One exception family with explicit reasons and delivery uncertainty. Messages omit remote/request data. */
public final class E10Exception extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public enum Reason {
        CONFIGURATION, INVALID_REQUEST, CLOSED, CONNECTION, TIMEOUT, HTTP_STATUS,
        JSON_PARSE, PROTOCOL, EXECUTION, RESULT_ERROR
    }
    public enum Outcome { NOT_SENT, UNKNOWN, RESPONSE_RECEIVED }
    private final Reason reason;
    private final Outcome outcome;
    private final Integer httpStatus;
    private final String rawResponse, correlationId;
    private final E10Response response;
    private String serviceName;

    /** 已知的 OAPI 操作别名。构建请求前或非法操作名失败时可能为空。 */
    public String getServiceName() { return serviceName; }

    E10Exception forService(String name) {
        if (serviceName == null && name != null && name.matches("[A-Za-z0-9_.-]{1,200}")) serviceName = name;
        return this;
    }
    E10Exception(Reason reason, Outcome outcome, Integer httpStatus, String rawResponse,
                 String correlationId, E10Response response, Throwable cause) {
        super("E10 OAPI " + reason + (correlationId == null ? "" : " [" + correlationId + "]"), cause);
        this.reason = reason; this.outcome = outcome; this.httpStatus = httpStatus;
        this.rawResponse = rawResponse; this.correlationId = correlationId; this.response = response;
    }
    /** 本地请求校验未通过，尚未发送。 */
    public static E10Exception invalidRequest() {
        return new E10Exception(Reason.INVALID_REQUEST, Outcome.NOT_SENT, null, null, null, null, null);
    }
    /** 用于界面纯文本展示。状态判断仍使用 reason 和 outcome，日志使用 getMessage()。 */
    public String getErrorMessage() { return E10ErrorMessages.display(this); }

    /** 仅未发送或有明确整批拒绝证据时，允许用户修改后重提。 */
    public boolean isDefinitiveFailure() {
        if (outcome == Outcome.NOT_SENT) return true;
        if (outcome != Outcome.RESPONSE_RECEIVED || response == null
                || response.getItemStatus() != E10Response.ItemStatus.ALL_FAILED) return false;
        return reason == Reason.RESULT_ERROR || (reason == Reason.EXECUTION
                && response.getExecutionStatus() == E10Response.ExecutionStatus.FAILURE);
    }

    public Reason getReason() { return reason; }
    public Outcome getOutcome() { return outcome; }
    public Integer getHttpStatus() { return httpStatus; }
    /** Explicit diagnostic access only; never include this in ordinary application logs. */
    public String getRawResponse() { return rawResponse; }
    public String getCorrelationId() { return correlationId; }
    /** Present for execution/item failures and malformed item results, preserving the entire parameter. */
    public E10Response getResponse() { return response; }
}
