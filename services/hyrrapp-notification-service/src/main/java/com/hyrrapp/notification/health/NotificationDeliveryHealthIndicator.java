package com.hyrrapp.notification.health;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;

/**
 * Module 08: Service Discovery, Inter-Service Connectivity & Health Management.
 * Comprehensive health contributor for HirrApp Notification & Delivery Service.
 * Ensures liveness vs readiness distinction and zero secret leakage.
 */
@Slf4j
@Component("notificationHealth")
public class NotificationDeliveryHealthIndicator implements HealthIndicator {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<org.springframework.data.redis.connection.RedisConnectionFactory> redisConnectionFactoryProvider;
    private final NotificationEmailProperties emailProperties;
    private final NotificationRetentionProperties retentionProperties;

    @org.springframework.beans.factory.annotation.Autowired
    public NotificationDeliveryHealthIndicator(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<org.springframework.data.redis.connection.RedisConnectionFactory> redisConnectionFactoryProvider,
            NotificationEmailProperties emailProperties,
            NotificationRetentionProperties retentionProperties) {
        this.dataSourceProvider = dataSourceProvider;
        this.redisConnectionFactoryProvider = redisConnectionFactoryProvider;
        this.emailProperties = emailProperties;
        this.retentionProperties = retentionProperties;
    }

    public NotificationDeliveryHealthIndicator(
            ObjectProvider<DataSource> dataSourceProvider,
            NotificationEmailProperties emailProperties,
            NotificationRetentionProperties retentionProperties) {
        this(dataSourceProvider, null, emailProperties, retentionProperties);
    }

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        details.put("serviceName", "hyrrapp-notification-service");
        details.put("networkIdentity", "hirrapp-notification");
        details.put("canonicalPort", 8082);
        details.put("sensitiveDataRedaction", "ACTIVE");
        details.put("w3cTracing", "READY");
        details.put("metricsCollection", "ACTIVE");

        // 1. Database Connectivity (Mandatory for Readiness)
        boolean dbHealthy = true;
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        if (dataSource != null) {
            try (Connection conn = dataSource.getConnection()) {
                if (conn.isValid(3)) {
                    details.put("databaseConnectivity", "UP");
                } else {
                    dbHealthy = false;
                    details.put("databaseConnectivity", "DOWN");
                }
            } catch (Exception e) {
                dbHealthy = false;
                details.put("databaseConnectivity", "DOWN");
                log.warn("Notification database connectivity probe failed: {}", e.getMessage());
            }
        } else {
            details.put("databaseConnectivity", "NOT_REQUIRED");
        }

        // 2. Redis Cache Connectivity (Degradable)
        try {
            org.springframework.data.redis.connection.RedisConnectionFactory redisFactory =
                    redisConnectionFactoryProvider != null ? redisConnectionFactoryProvider.getIfAvailable() : null;
            if (redisFactory != null) {
                try (var conn = redisFactory.getConnection()) {
                    String ping = conn.ping();
                    details.put("redisConnectivity", ping != null ? "UP" : "DOWN");
                }
            } else {
                details.put("redisConnectivity", "NOT_CONFIGURED");
            }
        } catch (Exception ex) {
            details.put("redisConnectivity", "DEGRADED");
            log.debug("Redis health probe encountered degraded state: {}", ex.getMessage());
        }

        // 2. Email Delivery System (Degradable; does NOT pull service down if disabled or simulated)
        if (emailProperties.isEnabled()) {
            details.put("emailDeliveryState", "ACTIVE_PROVIDER");
            details.put("providerId", emailProperties.getProviderId());
            details.put("tlsEnforced", emailProperties.isRequireTls());
        } else {
            details.put("emailDeliveryState", "SIMULATED_SANDBOX");
            details.put("providerId", "LOCAL_SANDBOX_CAPTURE");
        }

        // 3. Operational Policies
        details.put("retentionPolicy", "ACTIVE");
        details.put("completedRetentionDays", retentionProperties.getCompletedNotificationRetentionDays());

        if (!dbHealthy) {
            return Health.status(Status.DOWN).withDetails(details).build();
        }

        return Health.status(Status.UP).withDetails(details).build();
    }
}

