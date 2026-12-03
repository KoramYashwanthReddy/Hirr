package com.hyrrapp.config;

import com.hyrrapp.config.redis.CacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class ProductionHealthIndicator implements HealthIndicator {

    private final JdbcTemplate jdbcTemplate;
    private final CacheService cacheService;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    @Override
    public Health health() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);

            long freeMemory = Runtime.getRuntime().freeMemory() / (1024 * 1024);
            long totalMemory = Runtime.getRuntime().totalMemory() / (1024 * 1024);

            Map<String, Object> redisHealth;
            if (!redisEnabled) {
                redisHealth = Map.of("enabled", false, "status", "DISABLED");
            } else {
                boolean isUp = cacheService.isAvailable();
                redisHealth = Map.of("enabled", true, "status", isUp ? "UP" : "DOWN");
                if (!isUp) {
                    return Health.down()
                            .withDetail("database", "UP")
                            .withDetail("redis", redisHealth)
                            .withDetail("system", "HYRRAPP Redis dependency unavailable")
                            .withDetail("freeMemoryMB", freeMemory)
                            .withDetail("totalMemoryMB", totalMemory)
                            .build();
                }
            }

            return Health.up()
                    .withDetail("database", "UP")
                    .withDetail("redis", redisHealth)
                    .withDetail("system", "HYRRAPP Operational")
                    .withDetail("freeMemoryMB", freeMemory)
                    .withDetail("totalMemoryMB", totalMemory)
                    .build();
        } catch (Exception ex) {
            return Health.down(ex)
                    .withDetail("database", "DOWN")
                    .withDetail("error", "Database check failed")
                    .build();
        }
    }
}
