package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.oauth")
public class OAuthProperties {
    private ProviderConfig google = new ProviderConfig();
    private ProviderConfig microsoft = new ProviderConfig();

    @Data
    public static class ProviderConfig {
        private boolean enabled = false;
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "";
        private String tenant = "common";
    }
}