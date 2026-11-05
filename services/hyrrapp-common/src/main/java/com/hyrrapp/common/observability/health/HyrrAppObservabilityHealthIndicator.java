package com.hyrrapp.common.observability.health;

import com.hyrrapp.config.HyrrappObservabilityProperties;
import com.hyrrapp.config.redis.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared observability and dependency health contributor for HirrApp (Module 12).
 * Integrates with /actuator/health without leaking database secrets or internal infrastructure details.
 */
@Component("observability")
@Slf4j
public class HyrrAppObservabilityHealthIndicator implements HealthIndicator {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;
    private final HyrrappObservabilityProperties observabilityProperties;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    public HyrrAppObservabilityHealthIndicator(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<CacheService> cacheServiceProvider,
            ObjectProvider<HyrrappObservabilityProperties> observabilityPropertiesProvider) {
        this.dataSourceProvider = dataSourceProvider;
        this.cacheServiceProvider = cacheServiceProvider;
        this.observabilityProperties = observabilityPropertiesProvider.getIfAvailable(HyrrappObservabilityProperties::new);
    }

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        // 1. Observability Subsystems Status
        details.put("requestCorrelation", observabilityProperties.isRequestTrackingEnabled() ? "ENABLED" : "DISABLED");
        details.put("w3cTracing", observabilityProperties.isW3cTracingEnabled() ? "READY" : "DISABLED");
        details.put("metricsCollection", observabilityProperties.isMetricsEnabled() ? "ACTIVE" : "DISABLED");
        details.put("sensitiveDataRedaction", observabilityProperties.isRedactionEnabled() ? "ACTIVE" : "DISABLED");

        // 2. Database Health Assessment
        boolean dbHealthy = checkDatabaseHealth();
        details.put("databaseConnectivity", dbHealthy ? "UP" : "DOWN");

        // 3. Redis / Cache Health Assessment
        boolean cacheHealthy = checkCacheHealth();
        details.put("cacheSubsystem", cacheHealthy ? (redisEnabled ? "REDIS_CONNECTED" : "IN_MEMORY_FALLBACK") : "DEGRADED");

        if (!dbHealthy) {
            return Health.down().withDetails(details).build();
        }

        return Health.up().withDetails(details).build();
    }

    private boolean checkDatabaseHealth() {
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        if (dataSource == null) {
            return true; // Test environment or mock
        }
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            log.warn("Database health check probe failed: {}", ex.getMessage());
            return false;
        }
    }

    private boolean checkCacheHealth() {
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService == null) {
            return true;
        }
        try {
            return cacheService.isAvailable();
        } catch (Exception ex) {
            log.debug("Cache health probe encountered degraded state: {}", ex.getMessage());
            return true; // Fallback to memory is operational
        }
    }
}
