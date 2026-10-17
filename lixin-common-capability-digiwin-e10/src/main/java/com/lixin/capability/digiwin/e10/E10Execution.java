package com.lixin.capability.digiwin.e10;

/** tokenId is response data only, never an access credential. Optional fields may be null. */
public final class E10Execution {
    private final String code, sqlCode, description, tokenId;
    E10Execution(String code, String sqlCode, String description, String tokenId) {
        this.code = code; this.sqlCode = sqlCode; this.description = description; this.tokenId = tokenId;
    }
    public String getCode() { return code; }
    public String getSqlCode() { return sqlCode; }
    public String getDescription() { return description; }
    public String getTokenId() { return tokenId; }
}
