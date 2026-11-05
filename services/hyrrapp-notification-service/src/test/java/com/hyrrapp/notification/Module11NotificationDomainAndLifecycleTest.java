package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.exception.InvalidNotificationLifecycleTransitionException;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationDomainEventConsumer;
import com.hyrrapp.notification.service.NotificationLifecycleManager;
import com.hyrrapp.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 11: Notification Service Domain Model, Lifecycle & Multi-Channel Management Tests")
class Module11NotificationDomainAndLifecycleTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationLifecycleManager lifecycleManager;

    @Autowired
    private NotificationDomainEventConsumer eventConsumer;

    @Autowired
    private com.hyrrapp.common.communication.InternalServiceSecurityFilter securityFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(securityFilter)
                .build();
        notificationRepository.deleteAll();
    }

    // =========================================================================
    // 1. CANONICAL DOMAIN MODEL & VALUE OBJECTS
    // =========================================================================
    @Nested
    @DisplayName("1. Canonical Domain Model Tests")
    class DomainModelTests {

        @Test
        @DisplayName("Notification entity persists canonical fields, channel intent, and default lifecycle status")
        void testCanonicalNotificationEntityPersistence() {
            Notification notification = Notification.builder()
                    .tenantId(1001L)
                    .userId(2001L)
                    .userEmail("candidate@example.com")
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .channel(NotificationChannel.IN_APP)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .title("Application Shortlisted")
                    .message("You have progressed to the interview round.")
                    .relatedResourceType(RelatedResourceType.APPLICATION)
                    .relatedResourceId(550L)
                    .sourceEventId("evt-app-550")
                    .correlationId("c-trace-m11-001")
                    .idempotencyKey("idemp-m11-001")
                    .expiresAt(LocalDateTime.now().plusDays(7))
                    .build();

            Notification saved = notificationRepository.saveAndFlush(notification);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getTenantId()).isEqualTo(1001L);
            assertThat(saved.getUserId()).isEqualTo(2001L);
            assertThat(saved.getChannel()).isEqualTo(NotificationChannel.IN_APP);
            assertThat(saved.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.ACCEPTED);
            assertThat(saved.getStatus()).isEqualTo(NotificationStatus.UNREAD);
            assertThat(saved.getSourceEventId()).isEqualTo("evt-app-550");
            assertThat(saved.getCorrelationId()).isEqualTo("c-trace-m11-001");
            assertThat(saved.getVersion()).isZero();
            assertThat(saved.getCreatedAt()).isNotNull();
        }

        @Test
        @DisplayName("Notification entity distinguishes intent acceptance from delivery completion")
        void testIntentVsDeliverySemantics() {
            Notification accepted = Notification.builder()
                    .userId(2002L)
                    .type(NotificationType.GENERAL)
                    .channel(NotificationChannel.EMAIL)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .title("Pending Review")
                    .message("Your verification request has been queued.")
                    .build();

            assertThat(accepted.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.ACCEPTED);
            assertThat(accepted.getLifecycleStatus().isTerminal()).isFalse();
        }
    }

    // =========================================================================
    // 2. LIFECYCLE STATE MACHINE & TRANSITION RULES
    // =========================================================================
    @Nested
    @DisplayName("2. Lifecycle State Machine Tests")
    class LifecycleStateMachineTests {

        @Test
        @DisplayName("Valid lifecycle progression: ACCEPTED -> PENDING -> PROCESSING -> COMPLETED")
        void testValidLifecycleProgression() {
            Notification notification = Notification.builder()
                    .userId(2003L)
                    .type(NotificationType.INTERVIEW_CREATED)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .title("Interview Invite")
                    .message("Interview scheduled.")
                    .build();
            Notification saved = notificationRepository.save(notification);

            // 1. ACCEPTED -> PENDING
            lifecycleManager.transition(saved, NotificationLifecycleStatus.PENDING, "Queued in delivery dispatcher");
            assertThat(saved.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.PENDING);

            // 2. PENDING -> PROCESSING
            lifecycleManager.transition(saved, NotificationLifecycleStatus.PROCESSING, "Dispatcher executing channel sends");
            assertThat(saved.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.PROCESSING);

            // 3. PROCESSING -> COMPLETED
            lifecycleManager.transition(saved, NotificationLifecycleStatus.COMPLETED, "All channel dispatches acknowledged");
            assertThat(saved.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.COMPLETED);
            assertThat(saved.getLifecycleStatus().isTerminal()).isTrue();
        }

        @Test
        @DisplayName("Invalid lifecycle transition throws InvalidNotificationLifecycleTransitionException")
        void testInvalidTransitionThrowsException() {
            Notification completedNotification = Notification.builder()
                    .userId(2004L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .title("Applied")
                    .message("Done.")
                    .build();

            // Attempting COMPLETED -> PENDING must be rejected
            assertThatThrownBy(() ->
                    lifecycleManager.transition(completedNotification, NotificationLifecycleStatus.PENDING, "Re-queue attempt")
            ).isInstanceOf(InvalidNotificationLifecycleTransitionException.class)
                    .hasMessageContaining("cannot transition from COMPLETED to PENDING");

            // Attempting COMPLETED -> ACCEPTED must be rejected
            assertThatThrownBy(() ->
                    lifecycleManager.transition(completedNotification, NotificationLifecycleStatus.ACCEPTED, "Reset attempt")
            ).isInstanceOf(InvalidNotificationLifecycleTransitionException.class);
        }

        @Test
        @DisplayName("Notification with expired deadline automatically transitions to EXPIRED")
        void testExpiredDeadlineTransitionsToExpired() {
            Notification expiredNotice = Notification.builder()
                    .userId(2005L)
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .title("Urgent: Interview in 5 min")
                    .message("Starting now.")
                    .expiresAt(LocalDateTime.now().minusMinutes(10)) // Already expired
                    .build();

            lifecycleManager.transition(expiredNotice, NotificationLifecycleStatus.PROCESSING, "Attempting dispatch");

            assertThat(expiredNotice.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.EXPIRED);
            assertThat(expiredNotice.getLifecycleStatus().isTerminal()).isTrue();
        }
    }

    // =========================================================================
    // 3. MULTI-CHANNEL FOUNDATION & INTENT
    // =========================================================================
    @Nested
    @DisplayName("3. Multi-Channel Intent Tests")
    class MultiChannelIntentTests {

        @Test
        @DisplayName("Channel enum distinguishes operational channels from roadmap-planned channels")
        void testChannelOperationalStatus() {
            assertThat(NotificationChannel.IN_APP.isOperational()).isTrue();
            assertThat(NotificationChannel.EMAIL.isOperational()).isTrue();
            assertThat(NotificationChannel.WEBSOCKET.isOperational()).isTrue();
            assertThat(NotificationChannel.WEBHOOK.isOperational()).isTrue();

            // Planned future channels (SMS, PUSH) are recognized but marked non-operational in Module 11
            assertThat(NotificationChannel.SMS.isOperational()).isFalse();
            assertThat(NotificationChannel.PUSH.isOperational()).isFalse();
        }
    }

    // =========================================================================
    // 4. CANONICAL EVENT-DRIVEN INTEGRATION
    // =========================================================================
    @Nested
    @DisplayName("4. Event-Driven Integration Tests")
    class EventDrivenIntegrationTests {

        @Test
        @DisplayName("Canonical EventEnvelope is ingested, maps recipient/metadata, and creates notification")
        void testCanonicalEventEnvelopeIngestion() {
            String eventId = UUID.randomUUID().toString();

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId(eventId)
                    .eventType("APPLICATION_STATUS_CHANGED")
                    .eventVersion(1)
                    .producer("hyrrapp-application-service")
                    .tenantId(3001L)
                    .aggregateType("APPLICATION")
                    .aggregateId("888")
                    .correlationId("c-trace-envelope-11")
                    .causationId("cmd-hire-approve-99")
                    .payload(Map.of(
                            "userId", 2006L,
                            "email", "developer@example.com",
                            "jobTitle", "Principal Engineer",
                            "company", "HirrApp Cloud Corp",
                            "status", "OFFER_EXTENDED"
                    ))
                    .build();

            eventConsumer.handleCanonicalEventEnvelope(envelope);

            var storedOpt = notificationRepository.findByIdempotencyKey("notif-envelope-" + eventId);
            assertThat(storedOpt).isPresent();

            Notification notif = storedOpt.get();
            assertThat(notif.getTenantId()).isEqualTo(3001L);
            assertThat(notif.getUserId()).isEqualTo(2006L);
            assertThat(notif.getSourceEventId()).isEqualTo(eventId);
            assertThat(notif.getCorrelationId()).isEqualTo("c-trace-envelope-11");
            assertThat(notif.getTitle()).isEqualTo("Application Status Updated");
            assertThat(notif.getMessage()).contains("Principal Engineer").contains("HirrApp Cloud Corp");

            // Deduplication test: re-delivering identical envelope does not duplicate notification
            eventConsumer.handleCanonicalEventEnvelope(envelope);
            assertThat(notificationRepository.countByUserIdAndStatus(2006L, NotificationStatus.UNREAD)).isEqualTo(1);
        }

        @Test
        @DisplayName("Malformed or unmapped EventEnvelope is discarded gracefully without exception")
        void testMalformedEventEnvelopeDiscardedGracefully() {
            EventEnvelope<Map<String, Object>> malformed = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-unknown")
                    .eventType("UNMAPPED_DOMAIN_EVENT_TYPE")
                    .build();

            // Must not throw any exception
            eventConsumer.handleCanonicalEventEnvelope(malformed);
            assertThat(notificationRepository.findAll()).isEmpty();
        }
    }

    // =========================================================================
    // 5. SECURE INTERNAL API & TENANT ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("5. Secure Internal API & Tenant Isolation Tests")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Internal notification creation enforces S2S key and binds tenant context")
        void testInternalNotificationCreationWithTenant() throws Exception {
            CreateNotificationCommand command = CreateNotificationCommand.builder()
                    .tenantId(4001L)
                    .userId(2007L)
                    .userEmail("tenant-user@example.com")
                    .type(NotificationType.COMPANY_APPROVED)
                    .channel(NotificationChannel.IN_APP)
                    .title("Company Verified")
                    .message("Workspace activated.")
                    .idempotencyKey("idemp-s2s-1101")
                    .build();

            mockMvc.perform(post("/internal/notifications/create")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header(InternalTenantContext.HEADER_INTERNAL_KEY, "internal-service-secret-key-min-32-chars-long")
                            .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hyrrapp-gateway")
                            .header(InternalTenantContext.HEADER_TENANT_ID, "4001")
                            .content(objectMapper.writeValueAsString(command)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.tenantId").value(4001))
                    .andExpect(jsonPath("$.data.userId").value(2007))
                    .andExpect(jsonPath("$.data.channel").value("IN_APP"))
                    .andExpect(jsonPath("$.data.lifecycleStatus").value("COMPLETED"));

            Notification stored = notificationRepository.findByIdempotencyKey("idemp-s2s-1101").orElseThrow();
            assertThat(stored.getTenantId()).isEqualTo(4001L);
            assertThat(stored.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.COMPLETED);
        }

        @Test
        @DisplayName("Unauthorized internal request without service key is rejected with 403 Forbidden")
        void testUnauthorizedInternalCallRejected() throws Exception {
            CreateNotificationCommand command = CreateNotificationCommand.builder()
                    .userId(2008L)
                    .type(NotificationType.GENERAL)
                    .title("Unauthorized")
                    .message("Should fail.")
                    .build();

            mockMvc.perform(post("/internal/notifications/create")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(command)))
                    .andExpect(status().isForbidden());
        }
    }
}

