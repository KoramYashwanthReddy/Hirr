package com.hyrrapp.notification.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.email")
public class NotificationEmailProperties {

    private boolean enabled = false;
    private String from = "no-reply@hyrrapp.com";
    private String fromName = "HirrApp Enterprise Workspace";
    private int maxRetries = 3;
    private int connectionTimeoutMs = 5000;
    private int readTimeoutMs = 5000;
}
