package com.lixin.capability.digiwin.e10.request;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 用户确认的OAPI_MO审核/删除单据键；不将该别名推广到Read或Create。 */
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class E10DocumentKey {
    /** 外部协议固定DOC_NO，Java使用docNo。 */
    @JsonProperty("DOC_NO") private final String docNo;
    /** 只构造键值，不执行HTTP或业务写入。 */
    public E10DocumentKey(String docNo) {
        if (docNo == null || docNo.trim().isEmpty()) throw new IllegalArgumentException("document key is required");
        this.docNo = docNo;
    }
    /** 原样读取单据号，可能敏感，不用于日志。 */
    public String getDocNo() { return docNo; }
}
