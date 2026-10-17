package com.lixin.capability.digiwin.e10;

/** Immutable service identity. ip may be a logical identifier; id is sent without suffix changes. */
public final class E10Service {
    private final String prod, ip, id;
    public E10Service(String prod, String ip, String id) {
        this.prod = E10OapiClient.required(prod, "service.prod");
        this.ip = E10OapiClient.required(ip, "service.ip");
        this.id = E10OapiClient.required(id, "service.id");
    }
    public String getProd() { return prod; }
    public String getIp() { return ip; }
    public String getId() { return id; }
}
