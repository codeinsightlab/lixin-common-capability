package com.lixin.capability.digiwin.e10;

/** Immutable caller identity. Timestamp is generated for each execution, never stored here. */
public final class E10Host {
    private final String ver, prod, timezone, ip, id, lang, acct;

    public E10Host(String ver, String prod, String timezone, String ip, String id, String lang, String acct) {
        this.ver = E10OapiClient.required(ver, "host.ver");
        this.prod = E10OapiClient.required(prod, "host.prod");
        this.timezone = E10OapiClient.required(timezone, "host.timezone");
        this.ip = E10OapiClient.required(ip, "host.ip");
        if (id == null) throw E10OapiClient.configuration("host.id must be explicit (empty is allowed)");
        this.id = id;
        this.lang = E10OapiClient.required(lang, "host.lang");
        this.acct = E10OapiClient.required(acct, "host.acct");
    }
    public String getVer() { return ver; }
    public String getProd() { return prod; }
    public String getTimezone() { return timezone; }
    public String getIp() { return ip; }
    public String getId() { return id; }
    public String getLang() { return lang; }
    public String getAcct() { return acct; }
}
