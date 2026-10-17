package com.lixin.capability.digiwin.e10.gateway;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Catalog来源信息；不表示该服务已在真实ERP验证，也不执行权限或业务判断。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface E10OapiOperation {
    /** 鼎捷原始分组，例如OAPI_IM。 */
    String group();
    /** 鼎捷原始服务类型，例如OAPI_IM_ITEM。 */
    String type();
    /** Catalog操作名称，保留原值。 */
    String operation();
    /** 完整digi-service.name，保留原值。 */
    String serviceName();
    /** Catalog提供的接口说明。 */
    String description();
}
