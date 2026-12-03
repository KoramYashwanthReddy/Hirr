package com.hyrrapp.config;

import com.hyrrapp.config.redis.CacheService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthIndicatorTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private CacheService cacheService;

    @Test
    @DisplayName("Should report UP when database is operational")
    void testHealthUp() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(true);
        ProductionHealthIndicator healthIndicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);
        ReflectionTestUtils.setField(healthIndicator, "redisEnabled", true);

        Health health = healthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsKey("database");
        assertThat(health.getDetails()).containsKey("redis");
    }

    @Test
    @DisplayName("Should report DOWN when database query fails")
    void testHealthDown() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenThrow(new RuntimeException("DB Connection Refused"));
        ProductionHealthIndicator healthIndicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);

        Health health = healthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    @Test
    @DisplayName("Should report DOWN when required Redis is unavailable")
    void testHealthDownWhenRedisIsUnavailable() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(false);
        ProductionHealthIndicator healthIndicator = new ProductionHealthIndicator(jdbcTemplate, cacheService);
        ReflectionTestUtils.setField(healthIndicator, "redisEnabled", true);

        Health health = healthIndicator.health();

        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
        assertThat(health.getDetails()).containsEntry("database", "UP");
    }
}
