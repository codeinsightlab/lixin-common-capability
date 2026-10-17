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
    E10Exception(Reason reason, Outcome outcome, Integer httpStatus, String rawResponse,
                 String correlationId, E10Response response, Throwable cause) {
        super("E10 OAPI " + reason + (correlationId == null ? "" : " [" + correlationId + "]"), cause);
        this.reason = reason; this.outcome = outcome; this.httpStatus = httpStatus;
        this.rawResponse = rawResponse; this.correlationId = correlationId; this.response = response;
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
