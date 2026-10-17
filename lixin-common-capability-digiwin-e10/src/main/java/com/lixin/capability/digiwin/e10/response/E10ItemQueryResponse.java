package com.lixin.capability.digiwin.e10.response;

import com.lixin.capability.digiwin.e10.E10Exception;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.List;

/** 品号Query的外层HTTP响应，内层为E10ItemBusinessResponse。 */
public final class E10ItemQueryResponse extends E10GatewayResponse {
    /** 已解析响应及可选原分类异常。 */
    private E10ItemQueryResponse(E10Response response, E10Exception failure) {
        super(response, failure, response == null ? null : new E10ItemBusinessResponse(response));
    }

    /** HTTP/业务成功响应；成功rows必须满足已见schema。 */
    public static E10ItemQueryResponse from(E10Response response) {
        if (response == null) throw new IllegalArgumentException("transport response is required");
        return new E10ItemQueryResponse(response, null);
    }

    /** HTTP或可解析业务失败；不把失败响应要求为成功rows结构。 */
    public static E10ItemQueryResponse fromFailure(E10Exception failure) {
        E10GatewayResponse validated = E10GatewayResponse.fromFailure(failure);
        return new E10ItemQueryResponse(validated.getBusinessResponse().isPresent() ? failure.getResponse() : null, failure);
    }

    /** HTTP成功后取得品号内层；HTTP失败仍抛原HTTP_STATUS异常。 */
    @Override public E10ItemBusinessResponse requireBusinessResponse() {
        return (E10ItemBusinessResponse) super.requireBusinessResponse();
    }

    /** 兼容旧行读取；新调用方应先检查内层isSuccess再读取rows。 */
    public List<E10Item> getRows() { return requireBusinessResponse().getRows(); }
}
