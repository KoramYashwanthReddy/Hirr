package com.hyrrapp.config.redis;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.redis")
public class RedisProperties {

    private boolean enabled = true;
    private boolean fallbackToMemory = true;
    private Ttl ttl = new Ttl();

    @Data
    public static class Ttl {
        private long otpSeconds = 300;
        private long loginRateSeconds = 900;
        private long pwdResetSeconds = 1800;
        private long emailVerifySeconds = 1800;
        private long dashboardSeconds = 120;
        private long jobSeconds = 300;
        private long candidateSeconds = 180;
        private long availabilitySeconds = 120;
        private long lockSeconds = 30;
    }
}
