package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Enterprise typed configuration properties for outbound webhook delivery and replay recovery.
 */
@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.webhooks")
public class WebhookProperties {

    /**
     * Whether unencrypted HTTP endpoints are permitted for webhook delivery (strictly false in production).
     */
    private boolean allowHttp = false;

    private Delivery delivery = new Delivery();
    private Recovery recovery = new Recovery();

    @Data
    public static class Delivery {
        private int maxAttempts = 5;
        private long connectTimeoutSeconds = 5;
        private long requestTimeoutSeconds = 10;
    }

    @Data
    public static class Recovery {
        private int maxManualReplays = 3;
    }
}
