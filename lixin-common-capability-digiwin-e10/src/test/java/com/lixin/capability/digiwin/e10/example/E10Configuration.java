package com.lixin.capability.digiwin.e10.example;

import com.lixin.capability.digiwin.e10.E10GatewayRegistry;
import com.lixin.capability.digiwin.e10.E10Host;
import com.lixin.capability.digiwin.e10.E10OapiClient;
import com.lixin.capability.digiwin.e10.E10Service;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** 放在应用配置包内。配置前缀由应用定义，SDK 不读取 Spring 环境。 */
@Configuration
public class E10Configuration {
    @Bean(destroyMethod = "close")
    public E10GatewayRegistry e10GatewayRegistry(Environment env) {
        String h = "lixin.e10.host.";
        String s = "lixin.e10.service.";
        return E10OapiClient.builder()
                .endpoint(env.getRequiredProperty("lixin.e10.endpoint"))
                .host(new E10Host(env.getRequiredProperty(h + "ver"), env.getRequiredProperty(h + "prod"),
                        env.getRequiredProperty(h + "timezone"), env.getRequiredProperty(h + "ip"),
                        env.getRequiredProperty(h + "id"), env.getRequiredProperty(h + "lang"),
                        env.getRequiredProperty(h + "acct")))
                .service(new E10Service(env.getRequiredProperty(s + "prod"), env.getRequiredProperty(s + "ip"),
                        env.getRequiredProperty(s + "id")))
                .buildRegistry();
    }
}
