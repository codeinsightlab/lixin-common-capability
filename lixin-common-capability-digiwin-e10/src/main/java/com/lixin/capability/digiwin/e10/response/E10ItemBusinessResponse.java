package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10Response;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 品号Query的内层业务结果；失败时保留execution/parameter，不强制成功数据rows存在。 */
public final class E10ItemBusinessResponse extends E10BusinessResponse {
    /** 仅业务成功时已验证的只读rows；失败时不生成空数据。 */
    private final List<E10Item> rows;

    /** 成功时严格解析rows，业务失败时仅保留原始结果。 */
    public E10ItemBusinessResponse(E10Response response) {
        super(response);
        if (!isSuccess()) { rows = null; return; }
        JsonNode records = response.getParameter().path("rows");
        if (!records.isArray()) throw new IllegalArgumentException("parameter.rows must be an array");
        List<E10Item> values = new ArrayList<>();
        for (JsonNode row : records) values.add(E10Item.from(row));
        rows = Collections.unmodifiableList(values);
    }

    /** 已验证的成功数据；必须先检查isSuccess，业务失败不伪装成空列表。 */
    public List<E10Item> getRows() {
        if (rows == null) throw new IllegalStateException("item rows are unavailable for unsuccessful business response");
        return rows;
    }
}
