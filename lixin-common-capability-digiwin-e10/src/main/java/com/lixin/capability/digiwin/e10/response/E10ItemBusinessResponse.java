package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 成功品号Query数据；外部直接读取rows，失败响应由E10Exception保留。 */
public final class E10ItemBusinessResponse extends E10BusinessResponse {
    /** 已验证的只读rows，合法空查询结果保留为空列表。 */
    private final List<E10Item> rows;

    /** 严格解析成功rows；构造参数必须为成功响应。 */
    public E10ItemBusinessResponse(E10Response response) {
        super(response);
        JsonNode records = response.getParameter().path("rows");
        if (!records.isArray()) throw new IllegalArgumentException("parameter.rows must be an array");
        List<E10Item> values = new ArrayList<>();
        for (JsonNode row : records) values.add(E10Item.from(row));
        rows = Collections.unmodifiableList(values);
    }

    /** 直接读取成功数据，不需要调用方检查HTTP或execution。 */
    public List<E10Item> getRows() {
        return rows;
    }
}
