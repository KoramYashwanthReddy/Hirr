package com.hyrrapp.modules.billing.module59;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.observability.alert.BillingAlertEvent;
import com.hyrrapp.modules.billing.observability.alert.BillingAlertService;
import com.hyrrapp.modules.billing.observability.alert.BillingAlertSeverity;
import com.hyrrapp.modules.billing.observability.controller.BillingObservabilityController;
import com.hyrrapp.modules.billing.observability.health.BillingSubsystemHealthIndicator;
import com.hyrrapp.modules.billing.observability.metrics.BillingOperationalMetrics;
import com.hyrrapp.modules.billing.observability.metrics.BillingOperationalSummaryDto;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Module 59 — Test Suite 5: Observability Controller Contracts & Security RBAC Enforcement
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 59 — Observability Controller Contracts & Security RBAC Enforcement")
class BillingObservabilityControllerSecurityTest {

    @Mock
    private BillingOperationalMetrics operationalMetrics;

    @Mock
    private BillingSubsystemHealthIndicator healthIndicator;

    @Mock
    private BillingAlertService alertService;

    @Mock
    private BillingWebhookEventRepository webhookEventRepository;

    @Mock
    private SubscriptionRenewalRepository renewalRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    private BillingObservabilityController controller;
    private UserPrincipal adminPrincipal;
    private UserPrincipal companyOwnerPrincipal;

    @BeforeEach
    void setUp() {
        controller = new BillingObservabilityController(operationalMetrics, healthIndicator, alertService);
        ReflectionTestUtils.setField(controller, "webhookEventRepository", webhookEventRepository);
        ReflectionTestUtils.setField(controller, "renewalRepository", renewalRepository);
        ReflectionTestUtils.setField(controller, "subscriptionRepository", subscriptionRepository);

        User adminUser = User.builder().id(1L).email("admin@hyrrapp.com").role(Role.ADMIN).build();
        adminPrincipal = UserPrincipal.create(adminUser, Collections.emptyList());

        User ownerUser = User.builder().id(2L).email("owner@company.com").role(Role.COMPANY_OWNER).build();
        companyOwnerPrincipal = UserPrincipal.create(ownerUser, Collections.emptyList());
    }

    @Nested
    @DisplayName("RBAC PreAuthorize Annotations Verification")
    class SecurityAnnotationTests {

        @Test
        @DisplayName("All observability endpoints require ADMIN or SUPER_ADMIN role")
        void testControllerSecurityAnnotations() throws NoSuchMethodException {
            Method summaryMethod = BillingObservabilityController.class.getMethod("getOperationalSummary", UserPrincipal.class);
            Method healthMethod = BillingObservabilityController.class.getMethod("getSubsystemHealth", UserPrincipal.class);
            Method alertsMethod = BillingObservabilityController.class.getMethod("getAlerts", UserPrincipal.class);
            Method backlogMethod = BillingObservabilityController.class.getMethod("getQueueBacklog", UserPrincipal.class);

            assertPreAuthorizeAdmin(summaryMethod);
            assertPreAuthorizeAdmin(healthMethod);
            assertPreAuthorizeAdmin(alertsMethod);
            assertPreAuthorizeAdmin(backlogMethod);
        }

        private void assertPreAuthorizeAdmin(Method method) {
            PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
            assertNotNull(preAuthorize, "Method " + method.getName() + " must have @PreAuthorize annotation");
            assertTrue(preAuthorize.value().contains("ADMIN"),
                    "Method " + method.getName() + " must require ADMIN role in: " + preAuthorize.value());
            assertTrue(preAuthorize.value().contains("SUPER_ADMIN"),
                    "Method " + method.getName() + " must require SUPER_ADMIN role in: " + preAuthorize.value());
        }
    }

    @Nested
    @DisplayName("Endpoint Data Contracts")
    class EndpointContractTests {

        @Test
        @DisplayName("GET /summary returns operational telemetry summary successfully")
        void testGetOperationalSummary() {
            BillingOperationalSummaryDto mockSummary = BillingOperationalSummaryDto.builder()
                    .paymentAttempts(100L)
                    .paymentSuccesses(95L)
                    .paymentFailures(5L)
                    .paymentSuccessRate(95.0)
                    .avgPaymentLatencyMs(185.0)
                    .webhooksReceived(250L)
                    .webhooksProcessed(248L)
                    .build();

            when(operationalMetrics.getOperationalSummary()).thenReturn(mockSummary);

            ResponseEntity<ApiResponse<BillingOperationalSummaryDto>> response =
                    controller.getOperationalSummary(adminPrincipal);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertTrue(response.getBody().isSuccess());
            assertEquals(95.0, response.getBody().getData().getPaymentSuccessRate());
            assertEquals(185.0, response.getBody().getData().getAvgPaymentLatencyMs());
        }

        @Test
        @DisplayName("GET /health returns detailed subsystem health")
        void testGetSubsystemHealth() {
            Health mockHealth = Health.up()
                    .withDetail("database", "UP")
                    .withDetail("redis", "UP")
                    .withDetail("webhookStatus", "HEALTHY")
                    .build();

            when(healthIndicator.health()).thenReturn(mockHealth);

            ResponseEntity<ApiResponse<Map<String, Object>>> response =
                    controller.getSubsystemHealth(adminPrincipal);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals("UP", response.getBody().getData().get("status"));
            assertEquals("UP", response.getBody().getData().get("database"));
        }

        @Test
        @DisplayName("GET /alerts returns active alerts and recent incident history")
        void testGetAlerts() {
            BillingAlertEvent activeAlert = BillingAlertEvent.builder()
                    .alertId("alert_123")
                    .alertName("PaymentFailureRateElevated")
                    .severity(BillingAlertSeverity.WARNING)
                    .summary("Elevated failure rate")
                    .build();

            when(alertService.getActiveAlerts()).thenReturn(List.of(activeAlert));
            when(alertService.getAlertHistory()).thenReturn(List.of(activeAlert));

            ResponseEntity<ApiResponse<Map<String, Object>>> response =
                    controller.getAlerts(adminPrincipal);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().get("activeCount"));
            assertEquals(1, response.getBody().getData().get("historyCount"));
        }

        @Test
        @DisplayName("GET /queue-backlog returns queue depth across webhooks, renewals, and grace periods")
        void testGetQueueBacklog() {
            when(webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED)).thenReturn(12L);
            when(webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING)).thenReturn(3L);
            when(webhookEventRepository.countByStatus(WebhookProcessingStatus.DEAD_LETTERED)).thenReturn(1L);
            when(renewalRepository.findAbandonedProcessingLeases(any(LocalDateTime.class))).thenReturn(Collections.emptyList());
            when(subscriptionRepository.findDueGracePeriodExpirations(any(LocalDateTime.class))).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<Map<String, Object>>> response =
                    controller.getQueueBacklog(adminPrincipal);

            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            Map<String, Object> data = response.getBody().getData();
            assertEquals(15L, data.get("pendingWebhooks"));
            assertEquals(1L, data.get("deadLetterWebhooks"));
            assertEquals(0, data.get("abandonedRenewalLeases"));
        }
    }
}
