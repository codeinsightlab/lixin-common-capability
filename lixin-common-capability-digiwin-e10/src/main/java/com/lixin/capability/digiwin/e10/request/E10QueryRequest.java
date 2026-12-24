package com.lixin.capability.digiwin.e10.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.lixin.capability.digiwin.e10.E10Exception;

/** 不可变公共Query参数；默认值是库的本地策略，不代表ERP必填或上限规范。 */
@JsonDeserialize(builder = E10QueryRequest.Builder.class)
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class E10QueryRequest {
    /** 初始化后只读的JSON映射器。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 可选查询方案，不自动注入默认方案。 */
    @JsonProperty("queryProjectID") private final String queryProjectId;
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

    private E10QueryRequest(Builder builder) {
        if (builder.pageSize <= 0 || builder.pageNo <= 0 || builder.conditions == null || builder.orders == null)
            throw E10Exception.invalidRequest();
        queryProjectId = builder.queryProjectId;
        pageSize = builder.pageSize; pageNo = builder.pageNo;
        isGetSchema = builder.isGetSchema; isGetCount = builder.isGetCount;
        conditions = builder.conditions; orders = builder.orders;
    }
    /** 创建仅供单线程配置的Builder，构造后的参数可并发复用。 */
    public static Builder builder() { return new Builder(); }
    /** 独立可修改的内层parameter；不包含std_data，且不修改原参数。 */
    public JsonNode toParameterNode() { return JSON.valueToTree(this); }
    /** JSON 输入在设置时取快照，构建后不会再修改已保存的节点。 */
    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        /** 显式查询方案。 */
        private String queryProjectId;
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
        /** 指定查询方案，省略时由服务决定。 */
        @JsonProperty("queryProjectID")
        public Builder queryProjectId(String value) { queryProjectId = value; return this; }
        /** 设置任意正整数页长，不施加未经证实的ERP最大值。 */
        @JsonProperty("page_size")
        public Builder pageSize(int value) { pageSize = value; return this; }
        /** 设置正整数页码。 */
        @JsonProperty("page_no")
        public Builder pageNo(int value) { pageNo = value; return this; }
        /** 是否请求schema。 */
        @JsonProperty("is_get_schema")
        public Builder getSchema(boolean value) { isGetSchema = value; return this; }
        /** 是否请求数量。 */
        @JsonProperty("is_get_count")
        public Builder getCount(boolean value) { isGetCount = value; return this; }
        /** 原始条件JSON；Java null不合法，显式JSON null可用NullNode。 */
        public Builder conditions(JsonNode value) { conditions = value == null ? null : value.deepCopy(); return this; }
        /** 原始排序JSON；不推定字段/操作符约束。 */
        public Builder orders(JsonNode value) { orders = value == null ? null : value.deepCopy(); return this; }
        /** 校验并构建不可变参数。 */
        public E10QueryRequest build() { return new E10QueryRequest(this); }
    }
}
