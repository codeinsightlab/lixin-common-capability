package com.lixin.capability.digiwin.e10.gateway;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Catalog服务类型层：OAPI分组之下、Query/Read等操作之上。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface E10OapiType {
    /** 鼎捷原始分组。 */
    String group();
    /** 鼎捷原始类型。 */
    String type();
}
