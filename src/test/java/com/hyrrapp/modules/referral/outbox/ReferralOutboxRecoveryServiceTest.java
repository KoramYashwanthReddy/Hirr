package com.hyrrapp.modules.referral.outbox;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxEventItemDto;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventResponse;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.outbox.service.impl.ReferralOutboxRecoveryServiceImpl;
import com.hyrrapp.modules.referral.security.ReferralSecurityInputValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 92: Referral Outbox Recovery Service Tests")
class ReferralOutboxRecoveryServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ReliableOutboxEventPublisher reliableOutboxEventPublisher;

    @Mock
    private ReferralSecurityInputValidator inputValidator;

    @Mock
    private Authentication authentication;

    private ReferralOutboxRecoveryService recoveryService;

    @BeforeEach
    void setUp() {
        recoveryService = new ReferralOutboxRecoveryServiceImpl(
                outboxEventRepository,
                reliableOutboxEventPublisher,
                inputValidator
        );
    }

    @Test
    @DisplayName("getMetrics gathers telemetry from repository and publisher counters")
    void testGetMetrics() {
        when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(12L);
        when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSING)).thenReturn(2L);
        when(outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER)).thenReturn(3L);
        when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSED)).thenReturn(1500L);

        OutboxEvent oldestPending = OutboxEvent.builder()
                .eventId("evt-oldest")
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .build();
        when(outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING))
                .thenReturn(Optional.of(oldestPending));

        when(reliableOutboxEventPublisher.getPublishedSuccessCount()).thenReturn(new AtomicLong(1500));
        when(reliableOutboxEventPublisher.getReplayedEventCount()).thenReturn(new AtomicLong(7));

        ReferralOutboxMetricsDto metrics = recoveryService.getMetrics();

        assertThat(metrics).isNotNull();
        assertThat(metrics.getPendingCount()).isEqualTo(12L);
        assertThat(metrics.getProcessingCount()).isEqualTo(2L);
        assertThat(metrics.getDeadLetterCount()).isEqualTo(3L);
        assertThat(metrics.getProcessedCount()).isEqualTo(1500L);
        assertThat(metrics.getOldestUnpublishedAgeSeconds()).isNotNull().isGreaterThanOrEqualTo(290L);
        assertThat(metrics.getTotalPublishedSuccessCount()).isEqualTo(1500L);
        assertThat(metrics.getTotalReplayedCount()).isEqualTo(7L);
    }

    @Test
    @DisplayName("getOutboxEvents by status queries repository with sanitized pageable")
    void testGetOutboxEventsByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inputValidator.validateAndSanitizePageable(eq(pageable), anySet())).thenReturn(pageable);

        OutboxEvent event = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-001")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateType("REFERRAL_CREDIT_AWARD")
                .aggregateId(50L)
                .status(OutboxStatus.DEAD_LETTER)
                .attemptCount(5)
                .failureReason("Timeout communicating with subscriber")
                .createdAt(LocalDateTime.now())
                .build();

        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(OutboxStatus.DEAD_LETTER, pageable))
                .thenReturn(new PageImpl<>(List.of(event), pageable, 1));

        Page<ReferralOutboxEventItemDto> result = recoveryService.getOutboxEvents(OutboxStatus.DEAD_LETTER, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        ReferralOutboxEventItemDto item = result.getContent().get(0);
        assertThat(item.getEventId()).isEqualTo("evt-001");
        assertThat(item.getStatus()).isEqualTo("DEAD_LETTER");
        assertThat(item.getAttemptCount()).isEqualTo(5);
        assertThat(item.getFailureReason()).isEqualTo("Timeout communicating with subscriber");
    }

    @Test
    @DisplayName("getOutboxEvents with invalid eventType throws ReferralValidationException")
    void testGetOutboxEventsInvalidEventType() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inputValidator.validateAndSanitizePageable(eq(pageable), anySet())).thenReturn(pageable);

        assertThatThrownBy(() -> recoveryService.getOutboxEvents(null, "INVALID_NON_EXISTENT_TYPE", pageable))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Invalid event type");
    }

    @Test
    @DisplayName("replayEvent successfully resets DEAD_LETTER event to PENDING via publisher")
    void testReplayDeadLetterEventSuccess() {
        String eventId = "evt-poisoned-01";
        OutboxEvent event = OutboxEvent.builder()
                .eventId(eventId)
                .status(OutboxStatus.DEAD_LETTER)
                .attemptCount(5)
                .failureReason("Transient database lock error")
                .build();

        when(outboxEventRepository.findByEventId(eventId)).thenReturn(Optional.of(event));

        UserPrincipal principal = mock(UserPrincipal.class);
        when(principal.getEmail()).thenReturn("admin@hirrapp.com");
        when(authentication.getPrincipal()).thenReturn(principal);

        when(reliableOutboxEventPublisher.replayPoisonedEvent(eq(eventId), anyString(), eq("admin@hirrapp.com")))
                .thenReturn(true);

        ReplayOutboxEventResponse response = recoveryService.replayEvent(eventId, "Manual retry after bug fix", authentication);

        assertThat(response).isNotNull();
        assertThat(response.isReplayed()).isTrue();
        assertThat(response.getEventId()).isEqualTo(eventId);
        assertThat(response.getStatus()).isEqualTo("PENDING");
        verify(reliableOutboxEventPublisher).replayPoisonedEvent(eq(eventId), eq("Manual retry after bug fix"), eq("admin@hirrapp.com"));
    }

    @Test
    @DisplayName("replayEvent rejects replaying events that are already PROCESSED or PENDING")
    void testReplayNonDeadLetterEventRejected() {
        String eventId = "evt-processed-01";
        OutboxEvent event = OutboxEvent.builder()
                .eventId(eventId)
                .status(OutboxStatus.PROCESSED)
                .build();

        when(outboxEventRepository.findByEventId(eventId)).thenReturn(Optional.of(event));

        assertThatThrownBy(() -> recoveryService.replayEvent(eventId, "Replay attempt", authentication))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Only DEAD_LETTER or FAILED outbox events can be replayed");

        verify(reliableOutboxEventPublisher, never()).replayPoisonedEvent(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("replayEvent with missing eventId or non-existent event throws appropriate exception")
    void testReplayMissingOrNonExistentEvent() {
        assertThatThrownBy(() -> recoveryService.replayEvent("", "reason", authentication))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Event ID is required");

        when(outboxEventRepository.findByEventId("non-existent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recoveryService.replayEvent("non-existent", "reason", authentication))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Outbox event not found");
    }
}

