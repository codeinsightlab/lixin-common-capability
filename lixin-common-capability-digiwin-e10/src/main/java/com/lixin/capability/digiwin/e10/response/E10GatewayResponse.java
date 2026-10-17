package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Exception;
import com.lixin.capability.digiwin.e10.E10Execution;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.Optional;

/** 外层HTTP响应：先检查HTTP状态，再读取内层业务结果。原文可能敏感，不用于日志。 */
public class E10GatewayResponse {
    /** 已解析业务信封的底座快照；HTTP失败时不存在。 */
    private final E10Response source;
    /** 原始分类异常；HTTP失败或可解析业务失败时保留，不改变cause与Outcome。 */
    private final E10Exception failure;
    /** 内层业务结果；HTTP失败不解析或编造本层。 */
    private final E10BusinessResponse businessResponse;

    /** 包装已解析响应，兼容原构造方式。 */
    public E10GatewayResponse(E10Response response) {
        this(response, null, new E10BusinessResponse(response));
    }

    /** 包装底座HTTP_STATUS、EXECUTION或RESULT_ERROR；其他异常不能当正常Gateway响应。 */
    public static E10GatewayResponse fromFailure(E10Exception failure) {
        E10Response source = parsed(failure);
        return new E10GatewayResponse(source, failure, source == null ? null : new E10BusinessResponse(source));
    }

    /** 子类提供已验证的业务类型视图；不改变原始响应与错误。 */
    protected E10GatewayResponse(E10Response source, E10Exception failure, E10BusinessResponse businessResponse) {
        if ((source == null) != (businessResponse == null)
                || (source == null && (failure == null || failure.getReason() != E10Exception.Reason.HTTP_STATUS
                || failure.getHttpStatus() == null))) {
            throw new IllegalArgumentException("HTTP status or parsed business response is required");
        }
        this.source = source;
        this.failure = failure;
        this.businessResponse = businessResponse;
    }

    /** 仅允许已收到HTTP状态且有合法业务结果的失败，或HTTP状态失败。 */
    private static E10Response parsed(E10Exception failure) {
        if (failure == null || failure.getHttpStatus() == null
                || (failure.getReason() != E10Exception.Reason.HTTP_STATUS
                && failure.getReason() != E10Exception.Reason.EXECUTION
                && failure.getReason() != E10Exception.Reason.RESULT_ERROR)
                || (failure.getReason() != E10Exception.Reason.HTTP_STATUS && failure.getResponse() == null)) {
            throw new IllegalArgumentException("received HTTP or parsed business failure is required");
        }
        return failure.getResponse();
    }

    /** 实际HTTP状态码，不为超时或断连伪造状态。 */
    public final int getHttpStatus() { return source != null ? source.getHttpStatus() : failure.getHttpStatus(); }
    /** 只判断HTTP 2xx；不代表响应可解析或ERP业务成功。 */
    public final boolean isHttpSuccess() { return getHttpStatus() >= 200 && getHttpStatus() < 300; }
    /** 仅已解析业务信封时存在；HTTP失败即使正文像OAPI也不进入业务解析。 */
    public final Optional<E10BusinessResponse> getBusinessResponse() { return Optional.ofNullable(businessResponse); }
    /** 要求内层存在；HTTP失败时抛原HTTP_STATUS异常，而不是返回空对象。 */
    public E10BusinessResponse requireBusinessResponse() {
        if (businessResponse == null) throw failure;
        return businessResponse;
    }
    /** 显式错误诊断，保留原Reason/Outcome/HTTP/cause/部分成功，可能敏感。 */
    public final Optional<E10Exception> getFailure() { return Optional.ofNullable(failure); }
    /** 完整UTF-8响应原文；编码无效/超限时为null，不伪造截断文本。 */
    public final String getRawResponse() { return source != null ? source.getRawResponse() : failure.getRawResponse(); }
    /** 本地关联标识。 */
    public final String getCorrelationId() { return source != null ? source.getCorrelationId() : failure.getCorrelationId(); }

    /** 兼容底座响应读取；HTTP失败时抛原异常。推荐先检查HTTP再读取业务层。 */
    public final E10Response getTransportResponse() { requireBusinessResponse(); return source; }
    /** 兼容旧平铺getter；推荐requireBusinessResponse().getExecution()。 */
    public final E10Execution getExecution() { return requireBusinessResponse().getExecution(); }
    /** 兼容旧平铺getter；推荐从业务层读取parameter。 */
    public final JsonNode getParameter() { return requireBusinessResponse().getParameter(); }
    /** 兼容旧平铺getter；推荐从业务层读取执行维度。 */
    public final E10Response.ExecutionStatus getExecutionStatus() { return requireBusinessResponse().getExecutionStatus(); }
    /** 兼容旧平铺getter；推荐从业务层读取逐项维度。 */
    public final E10Response.ItemStatus getItemStatus() { return requireBusinessResponse().getItemStatus(); }
    /** 兼容旧合并状态；HTTP失败时没有可伪造的业务状态。 */
    public final E10Response.Status getStatus() { return requireBusinessResponse().getStatus(); }
    /** 兼容总成功判断，不能用于单独判断网络成功。 */
    public final boolean isSuccess() { return isHttpSuccess() && businessResponse != null && businessResponse.isSuccess(); }
}
