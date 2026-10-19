package com.hyrrapp.modules.billing.module59;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.observability.health.BillingSubsystemHealthIndicator;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 59 — Test Suite 3: Subsystem Health & Readiness Verification
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 59 — Subsystem Health & Readiness Verification")
class BillingHealthIndicatorTestSuiteTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private CacheService cacheService;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private BillingWebhookEventRepository webhookEventRepository;

    @Mock
    private SubscriptionRenewalRepository renewalRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    private BillingSubsystemHealthIndicator healthIndicator;

    @BeforeEach
    void setUp() {
        healthIndicator = new BillingSubsystemHealthIndicator(jdbcTemplate);
        ReflectionTestUtils.setField(healthIndicator, "cacheService", cacheService);
        ReflectionTestUtils.setField(healthIndicator, "settingRepository", settingRepository);
        ReflectionTestUtils.setField(healthIndicator, "webhookEventRepository", webhookEventRepository);
        ReflectionTestUtils.setField(healthIndicator, "renewalRepository", renewalRepository);
        ReflectionTestUtils.setField(healthIndicator, "subscriptionRepository", subscriptionRepository);
    }

    @Test
    @DisplayName("Returns UP when all critical and non-critical components are healthy")
    void testSubsystemHealthAllHealthy() {
        when(jdbcTemplate.queryForObject(eq("SELECT 1"), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(true);
        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("razorpay_webhook_secret").settingValue("secret_123").build()));
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)).thenReturn(10L);
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING)).thenReturn(5L);
        when(renewalRepository.findAbandonedProcessingLeases(any(LocalDateTime.class))).thenReturn(Collections.emptyList());

        Health health = healthIndicator.health();

        assertEquals(Status.UP, health.getStatus());
        assertEquals("UP", health.getDetails().get("database"));
        assertEquals("UP", health.getDetails().get("redis"));
        assertEquals("CONFIGURED", health.getDetails().get("paymentGatewayConfig"));
        assertEquals("HEALTHY", health.getDetails().get("webhookStatus"));
        assertEquals("HEALTHY", health.getDetails().get("renewalWorkerStatus"));
    }

    @Test
    @DisplayName("Returns DOWN when database connectivity fails")
    void testSubsystemHealthDatabaseDown() {
        when(jdbcTemplate.queryForObject(eq("SELECT 1"), eq(Integer.class)))
                .thenThrow(new RuntimeException("Connection pool exhausted / DB unreachable"));

        Health health = healthIndicator.health();

        assertEquals(Status.DOWN, health.getStatus());
        assertEquals("DOWN", health.getDetails().get("database"));
    }

    @Test
    @DisplayName("Returns DEGRADED when Redis cache is unavailable but database is UP")
    void testSubsystemHealthRedisDegraded() {
        when(jdbcTemplate.queryForObject(eq("SELECT 1"), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(false);
        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("razorpay_webhook_secret").settingValue("secret_123").build()));
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)).thenReturn(0L);
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING)).thenReturn(0L);

        Health health = healthIndicator.health();

        assertEquals("DEGRADED", health.getStatus().getCode());
        assertEquals("DEGRADED_FALLBACK_ACTIVE", health.getDetails().get("redis"));
        assertEquals("UP", health.getDetails().get("database"));
    }

    @Test
    @DisplayName("Returns DEGRADED when webhook queue backlog exceeds 500 events")
    void testSubsystemHealthWebhookBacklogHigh() {
        when(jdbcTemplate.queryForObject(eq("SELECT 1"), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(true);
        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("razorpay_webhook_secret").settingValue("secret_123").build()));
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)).thenReturn(400L);
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING)).thenReturn(150L);

        Health health = healthIndicator.health();

        assertEquals("DEGRADED", health.getStatus().getCode());
        assertEquals("BACKLOG_HIGH", health.getDetails().get("webhookStatus"));
        assertEquals(550L, health.getDetails().get("webhookQueueDepth"));
    }

    @Test
    @DisplayName("Returns DEGRADED when abandoned renewal leases exceed threshold")
    void testSubsystemHealthAbandonedLeases() {
        when(jdbcTemplate.queryForObject(eq("SELECT 1"), eq(Integer.class))).thenReturn(1);
        when(cacheService.isAvailable()).thenReturn(true);
        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder().settingKey("razorpay_webhook_secret").settingValue("secret_123").build()));
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)).thenReturn(0L);
        when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING)).thenReturn(0L);

        // 12 abandoned leases
        List<com.hyrrapp.modules.billing.renewal.SubscriptionRenewalEntity> leases = Collections.nCopies(
                12, com.hyrrapp.modules.billing.renewal.SubscriptionRenewalEntity.builder().build());
        when(renewalRepository.findAbandonedProcessingLeases(any(LocalDateTime.class))).thenReturn(leases);

        Health health = healthIndicator.health();

        assertEquals("DEGRADED", health.getStatus().getCode());
        assertEquals("STALLED_LEASES_DETECTED", health.getDetails().get("renewalWorkerStatus"));
        assertEquals(12, health.getDetails().get("abandonedRenewalLeases"));
    }
}
