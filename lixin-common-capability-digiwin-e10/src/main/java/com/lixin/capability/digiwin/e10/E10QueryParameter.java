package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** 不可变公共Query参数；默认值是库的本地策略，不代表ERP必填或上限规范。 */
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class E10QueryParameter {
    /** 初始化后只读的JSON映射器。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 每页数量，本地要求正数；默认20，可由调用方覆盖。 */
    @JsonProperty("page_size") private final int pageSize;
    /** 页码，本地要求正数；默认1。 */
    @JsonProperty("page_no") private final int pageNo;
    /** 是否获取schema，默认false。 */
    @JsonProperty("is_get_schema") private final boolean isGetSchema;
    /** 是否获取数量，默认false，不保证响应一定含cnt。 */
    @JsonProperty("is_get_count") private final boolean isGetCount;
    /** 未定义操作符枚举的原始条件JSON快照。 */
    @JsonProperty("conditions") private final JsonNode conditions;
    /** 未定义业务字段的原始排序JSON快照。 */
    @JsonProperty("orders") private final JsonNode orders;

    private E10QueryParameter(Builder builder) {
        if (builder.pageSize <= 0 || builder.pageNo <= 0 || builder.conditions == null || builder.orders == null)
            throw invalid();
        pageSize = builder.pageSize; pageNo = builder.pageNo;
        isGetSchema = builder.isGetSchema; isGetCount = builder.isGetCount;
        conditions = builder.conditions.deepCopy(); orders = builder.orders.deepCopy();
    }
    /** 创建仅供单线程配置的Builder，构造后的参数可并发复用。 */
    public static Builder builder() { return new Builder(); }
    /** 每页数量。 */
    public int getPageSize() { return pageSize; }
    /** 页码。 */
    public int getPageNo() { return pageNo; }
    /** 是否请求schema。 */
    public boolean getIsGetSchema() { return isGetSchema; }
    /** 是否请求数量。 */
    public boolean getIsGetCount() { return isGetCount; }
    /** 条件防御性副本，保留原始字段与值类型。 */
    public JsonNode getConditions() { return conditions.deepCopy(); }
    /** 排序防御性副本。 */
    public JsonNode getOrders() { return orders.deepCopy(); }
    /** 独立可修改的内层parameter；不包含std_data，且不修改原参数。 */
    public JsonNode toParameterNode() { return JSON.valueToTree(this); }
    /** 仅说明本地验证失败，不在异常中输出条件、排序或业务数据。 */
    private static E10Exception invalid() {
        return new E10Exception(E10Exception.Reason.INVALID_REQUEST, E10Exception.Outcome.NOT_SENT,
                null, null, null, null, new IllegalArgumentException("positive pagination and explicit JSON are required"));
    }

    /** 可变Builder不承诺线程安全；条件/排序在设置与build时复制。 */
    public static final class Builder {
        /** 本地默认页长，可覆盖，不是官方固定要求。 */
        private int pageSize = 20;
        /** 本地默认首页。 */
        private int pageNo = 1;
        /** 默认不请求schema。 */
        private boolean isGetSchema;
        /** 默认不请求数量。 */
        private boolean isGetCount;
        /** 默认空条件；不执行本地过滤。 */
        private JsonNode conditions = JSON.createArrayNode();
        /** 默认空排序。 */
        private JsonNode orders = JSON.createArrayNode();
        private Builder() { }
        /** 设置任意正整数页长，不施加未经证实的ERP最大值。 */
        public Builder pageSize(int value) { pageSize = value; return this; }
        /** 设置正整数页码。 */
        public Builder pageNo(int value) { pageNo = value; return this; }
        /** 是否请求schema。 */
        public Builder isGetSchema(boolean value) { isGetSchema = value; return this; }
        /** 是否请求数量。 */
        public Builder isGetCount(boolean value) { isGetCount = value; return this; }
        /** 原始条件JSON；Java null不合法，显式JSON null可用NullNode。 */
        public Builder conditions(JsonNode value) { conditions = value == null ? null : value.deepCopy(); return this; }
        /** 原始排序JSON；不推定字段/操作符约束。 */
        public Builder orders(JsonNode value) { orders = value == null ? null : value.deepCopy(); return this; }
        /** 校验并构建不可变参数。 */
        public E10QueryParameter build() { return new E10QueryParameter(this); }
    }
}
