package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** 显式公共结果解析的安全错误转换，不发送HTTP或覆盖原始状态。 */
final class E10ContractSupport {
    private E10ContractSupport() { }
    /** 复制额外字段，跳过已映射的数组，不保留对原始父树的引用。 */
    static ObjectNode without(JsonNode object, String excluded) {
        ObjectNode extra = JsonNodeFactory.instance.objectNode();
        object.fields().forEachRemaining(entry -> {
            if (!excluded.equals(entry.getKey())) extra.set(entry.getKey(), entry.getValue().deepCopy());
        });
        return extra;
    }

    /** 只使用固定本地消息；原execution、parameter和完整原文仍可从response读取。 */
    static E10Exception malformed(E10Response response, String safeMessage) {
        return malformed(response, safeMessage, null);
    }
    /** 保留本地解析异常链，所有消息仍不含远端诊断数据。 */
    static E10Exception malformed(E10Response response, String safeMessage, Throwable cause) {
        return new E10Exception(E10Exception.Reason.PROTOCOL, E10Exception.Outcome.RESPONSE_RECEIVED,
                response.getHttpStatus(), response.getRawResponse(), response.getCorrelationId(), response,
                new IllegalArgumentException(safeMessage, cause));
    }
    /** 解析器不能使用null作为空成功响应。 */
    static E10Response required(E10Response response) {
        if (response == null) throw new IllegalArgumentException("parsed E10 response is required");
        return response;
    }
}
