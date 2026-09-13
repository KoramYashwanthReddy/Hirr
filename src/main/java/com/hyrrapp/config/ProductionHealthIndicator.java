package com.hyrrapp.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProductionHealthIndicator implements HealthIndicator {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Health health() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);

            long freeMemory = Runtime.getRuntime().freeMemory() / (1024 * 1024);
            long totalMemory = Runtime.getRuntime().totalMemory() / (1024 * 1024);

            return Health.up()
                    .withDetail("database", "UP")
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
