package com.hyrrapp.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HealthIndicatorTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Should report UP when database is operational")
    void testHealthUp() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);
        ProductionHealthIndicator healthIndicator = new ProductionHealthIndicator(jdbcTemplate);

        Health health = healthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsKey("database");
    }

    @Test
    @DisplayName("Should report DOWN when database query fails")
    void testHealthDown() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenThrow(new RuntimeException("DB Connection Refused"));
        ProductionHealthIndicator healthIndicator = new ProductionHealthIndicator(jdbcTemplate);

        Health health = healthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }
}
