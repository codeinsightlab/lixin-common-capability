package com.lixin.capability.digiwin.e10;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 手工维护的 E10 DTO。生成器只核对契约，不改写或删除该类。 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface E10ManualMapping {
    /** 经核对的生成契约摘要。首次标注后运行 --check 获取待核对的摘要。 */
    String value() default "";
}
