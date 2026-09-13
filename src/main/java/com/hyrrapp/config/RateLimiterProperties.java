package com.hyrrapp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.rate-limit")
public class RateLimiterProperties {
    private boolean enabled = true;
    private int requestsPerMinute = 1000;
    private int authRequestsPerMinute = 60;
}
