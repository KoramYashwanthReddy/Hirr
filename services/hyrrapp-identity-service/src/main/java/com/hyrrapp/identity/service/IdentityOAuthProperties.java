package com.hyrrapp.identity.service;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.oauth")
public class IdentityOAuthProperties {
    private Provider google = new Provider();
    private Provider microsoft = new Provider();
    private Provider apple = new Provider();

    @Data
    public static class Provider {
        private boolean enabled;
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "";
        private String tenant = "common";
    }
}
