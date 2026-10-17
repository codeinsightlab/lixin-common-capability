package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.function.Function;
import com.lixin.capability.digiwin.e10.E10Response;

/** Query外层HTTP响应；内层字段类型由已观察记录决定，HTTP/业务失败语义不变。 */
public final class E10QueryGatewayResponse<T> extends E10GatewayResponse {
    /** 将既有接收结果转换为Query视图，不重发HTTP或关闭共享Client。 */
    public E10QueryGatewayResponse(E10GatewayResponse received, Function<JsonNode, T> mapper) {
        super(source(received),
                received.getFailure().orElse(null), received.getBusinessResponse().isPresent()
                        ? new E10QueryBusinessResponse<T>(received.getTransportResponse(), mapper) : null);
    }
    /** 显式验证构造输入，不把null伪装成HTTP或业务失败。 */
    private static E10Response source(E10GatewayResponse received) {
        if (received == null) throw new IllegalArgumentException("received response is required");
        return received.getBusinessResponse().isPresent() ? received.getTransportResponse() : null;
    }
    /** 先检查HTTP成功，再读取具体类型的业务结果。 */
    @SuppressWarnings("unchecked")
    @Override public E10QueryBusinessResponse<T> requireBusinessResponse() {
        return (E10QueryBusinessResponse<T>) super.requireBusinessResponse();
    }
}
