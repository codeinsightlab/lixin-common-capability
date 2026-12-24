package com.lixin.capability.digiwin.e10.request;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;

/** 仅用于交换 Alias 为 doc_no 的单字段定位键。 */
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class E10DocumentKey {
    /** 外部字段doc_no，Java使用docNo。 */
    @JsonProperty("doc_no") private final String docNo;
    /** 只构造键值，不执行HTTP或业务写入。 */
    public E10DocumentKey(String docNo) {
        if (docNo == null || docNo.trim().isEmpty()) throw new IllegalArgumentException("document key is required");
        this.docNo = docNo;
    }
    /** 原样读取单据号，可能敏感，不用于日志。 */
    public String getDocNo() { return docNo; }
}
