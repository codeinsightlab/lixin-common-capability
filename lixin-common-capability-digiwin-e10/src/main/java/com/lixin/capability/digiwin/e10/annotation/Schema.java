package com.lixin.capability.digiwin.e10.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** E10 document generation metadata. All paths are SDK JSON aliases relative to a single operation record. */
public final class Schema {
    private Schema() {}

    @Retention(RetentionPolicy.RUNTIME)
    public @interface Document {
        String group();
        String object();
        String code();
        String module();
        String title();
        String permission();
        String path();
        String identity();
        String site();
        String order();
        /** ERP program number used to resolve document categories. */
        String program() default "";
        String kind() default "";
        int pageSize() default 20;
        Op[] ops();
        Field[] fields();
    }

    @Retention(RetentionPolicy.RUNTIME)
    public @interface Op {
        String value();
        String source() default "SDK";
        /** Only standard SDK operations are generated. Legacy overrides are rejected by validation. */
        String implementation() default "";
        /** Legacy attribute kept for explicit migration diagnostics. */
        String hook() default "";
        String permission() default "";
        String label() default "";
        /** Verified ERP request paths, independent of UI validation. Only for write operations. */
        String[] requiredInputs() default {};
        /** Material picking tools and their editor model field names. */
        String[] lineTools() default {};
        String quantityField() default "";
        String warehouseField() default "";
        String saveLabel() default "";
        String continueLabel() default "";
        /** Print only. The existing HiPrint template name and its table binding. */
        String templateName() default "";
        String detailField() default "";
    }

    @Retention(RetentionPolicy.RUNTIME)
    public @interface Field {
        String area();
        String path();
        String label();
        String type();
        String operator() default "";
        String[] options() default {};
        String dictType() default "";
        String optionSource() default "";
        String placeholder() default "";
        String initial() default "";
        /** 新增时只读展示当前工厂名称，仅用于 header 文本字段。 */
        boolean currentFactoryName() default false;
        int width() default 0;
        int minWidth() default 0;
        String fixed() default "";
        boolean required() default false;
        boolean readonly() default false;
        /** 是否在单据打印中展示该字段，不影响页面和读写契约。 */
        boolean print() default true;
        Picker picker() default @Picker;
    }

    @Retention(RetentionPolicy.RUNTIME)
    public @interface Picker {
        String source() default "";
        String rowKey() default "";
        String valueField() default "";
        String displayField() default "";
        /** Omission uses the component's visible row contract. An explicit empty list is invalid. */
        String[] fields() default {"@columns"};
        String[] fill() default {};
        String[] fixedFilters() default {};
        String[] hiddenFilters() default {};
        int pageSize() default 20;
        boolean allowPageSizeChange() default true;
        boolean multiple() default false;
        boolean splitItem() default false;
        boolean lotFilter() default false;
        boolean showAvailable() default false;
        boolean keywordOnly() default false;
        String[] typeOptions() default {};
        String[] categoryOptions() default {};
    }
}
