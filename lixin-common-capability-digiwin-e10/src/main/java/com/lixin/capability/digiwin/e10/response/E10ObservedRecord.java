package com.lixin.capability.digiwin.e10.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.function.Function;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.BigInteger;

/** 基于DCXML或实际观察字段的只读记录；保留未知原始字段，不猜必填、日期或枚举。 */
public abstract class E10ObservedRecord {
    /** 原始行的独立快照，可能含敏感业务数据，不写默认日志。 */
    private final JsonNode source;
    /** 原始行必须为对象。 */
    protected E10ObservedRecord(JsonNode node) {
        if (node == null || !node.isObject()) throw new IllegalArgumentException("query row must be an object");
        source = node.deepCopy();
    }
    /** 完整原始行防御性副本，含未知字段、缺失与null的原始区别。 */
    @JsonIgnore public final JsonNode getSource() { return source.deepCopy(); }
    /** 序列化完整原始对象，不将缺失字段补null，也不丢失未知字段。 */
    @JsonValue public final JsonNode toJson() { return source.deepCopy(); }
    /** 只解析定义中有别名的明细数组；缺失/null不伪造空数组。 */
    protected final <T> List<T> records(String field, Function<JsonNode, T> mapper) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isArray()) return mismatch(field, "ARRAY", value);
        List<T> values = new ArrayList<>();
        for (JsonNode item : value) {
            String path = field + "[" + values.size() + "]";
            if (!item.isObject()) {
                values.add(mismatch(path, "OBJECT", item));
                continue;
            }
            T record = at(path, item, mapper);
            if (record == null) throw new IllegalArgumentException("record mapper returned null");
            values.add(record);
        }
        return Collections.unmodifiableList(values);
    }
    /** 原始字段副本，未观察类型时保留JsonNode。 */
    protected final JsonNode value(String field) { return source.path(field).deepCopy(); }
    /** 已观察字符串；缺失/null允许，其他类型明确报错。 */
    protected final String text(String field) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isTextual()) return mismatch(field, "STRING", value);
        return value.textValue();
    }
    /** 已验证返回数字或文本的交换字段，保留 String 接口和原始 JSON 类型。 */
    protected final String numberText(String field) {
        JsonNode node = source.get(field);
        if (node == null || node.isNull()) return null;
        if (!node.isNumber() && !node.isTextual()) return mismatch(field, "NUMBER 或 STRING", node);
        return node.asText();
    }

    /** 已验证返回布尔或文本的交换字段，不将数字解释为布尔。 */
    protected final String booleanText(String field) {
        JsonNode node = source.get(field);
        if (node == null || node.isNull()) return null;
        if (!node.isBoolean() && !node.isTextual()) return mismatch(field, "BOOLEAN 或 STRING", node);
        return node.asText();
    }

    /** 已观察布尔值，不将字符串布尔自动转换。 */
    protected final Boolean bool(String field) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isBoolean()) return mismatch(field, "BOOLEAN", value);
        return value.booleanValue();
    }
    /** 已观察整数，不推定上下界。 */
    protected final BigInteger integer(String field) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isIntegralNumber()) return mismatch(field, "INTEGER", value);
        return value.bigIntegerValue();
    }
    /** 已观察JSON数值，使用BigDecimal保留精度；不接受数字字符串。 */
    protected final BigDecimal decimal(String field) {
        JsonNode value = source.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isNumber()) return mismatch(field, "NUMBER", value);
        return value.decimalValue();
    }
    /** 交换结果允许数字及其十进制字符串。source 和 JSON 回写始终保留原类型。 */
    protected final BigDecimal exchangeDecimal(String field) {
        JsonNode node = source.get(field);
        if (node == null || !node.isTextual()) return decimal(field);
        try {
            return new BigDecimal(node.textValue());
        } catch (NumberFormatException invalid) {
            return mismatch(field, "十进制数字文本", node);
        }
    }

    /** 交换整型允许整数字符串，不截断小数。 */
    protected final BigInteger exchangeInteger(String field) {
        JsonNode node = source.get(field);
        if (node == null || !node.isTextual()) return integer(field);
        try {
            return new BigInteger(node.textValue());
        } catch (NumberFormatException invalid) {
            return mismatch(field, "整数文本", node);
        }
    }

    /** 交换标记允许 JSON 布尔和大小写不同的 true/false 字符串，不猜测数字或枚举。 */
    protected final Boolean exchangeBool(String field) {
        JsonNode node = source.get(field);
        if (node == null || !node.isTextual()) return bool(field);
        if ("true".equalsIgnoreCase(node.textValue())) return Boolean.TRUE;
        if ("false".equalsIgnoreCase(node.textValue())) return Boolean.FALSE;
        return mismatch(field, "true/false 文本", node);
    }

    // DTO 构造器通过方法引用同步嵌套调用。仅在一次响应映射期间收集错误，不返回残缺记录。
    private static final ThreadLocal<Batch> ACTIVE = new ThreadLocal<>();

    /** 按响应收集类型冲突。每行映射结束后立即恢复原线程上下文。 */
    public static final class Batch {
        private String path = "";
        private final LinkedHashMap<String, String> errors = new LinkedHashMap<>();

        /** 在行内继续检查其余字段；返回的记录仅在整批通过后才可交给调用方。 */
        public <T> T map(String row, JsonNode node, Function<JsonNode, T> mapper) {
            Batch previous = ACTIVE.get();
            ACTIVE.set(this);
            try {
                return at(row, node, mapper);
            } finally {
                if (previous == null) ACTIVE.remove();
                else ACTIVE.set(previous);
            }
        }

        /** 每类字段错误保留首次出现的完整位置。 */
        public void verify() {
            if (!errors.isEmpty()) throw new FieldTypeError(String.join("\n", errors.values()));
        }
    }

    private static <T> T at(String segment, JsonNode node, Function<JsonNode, T> mapper) {
        Batch current = ACTIVE.get();
        if (current == null) return mapper.apply(node);
        String parent = current.path;
        current.path = parent + segment + ".";
        try {
            return mapper.apply(node);
        } finally {
            current.path = parent;
        }
    }

    private static <T> T mismatch(String field, String expected, JsonNode actual) {
        Batch current = ACTIVE.get();
        String path = (current == null ? "" : current.path) + field;
        String types = " 类型不匹配，期望 " + expected + "，实际 " + actual.getNodeType();
        String message = "ERP 返回字段 " + path + types;
        if (current == null) throw new FieldTypeError(message);
        current.errors.putIfAbsent(path.replaceAll("\\[\\d+\\]", "[]") + types, message);
        return null;
    }

    /** 只提供字段路径和类型，不含原始字段值。 */
    public static final class FieldTypeError extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        private FieldTypeError(String message) { super(message); }
    }
}
