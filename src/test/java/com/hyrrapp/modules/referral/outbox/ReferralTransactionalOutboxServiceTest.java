package com.hyrrapp.modules.referral.outbox;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.service.ReferralTransactionalOutboxService;
import com.hyrrapp.modules.referral.outbox.service.impl.ReferralTransactionalOutboxServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 92: Referral Transactional Outbox Service Tests")
class ReferralTransactionalOutboxServiceTest {

    @Mock
    private TransactionalOutboxService transactionalOutboxService;

    private ReferralTransactionalOutboxService outboxService;

    @BeforeEach
    void setUp() {
        outboxService = new ReferralTransactionalOutboxServiceImpl(transactionalOutboxService);
    }

    @Test
    @DisplayName("recordReferralSubmitted delegates to outbox service with REFERRAL_SUBMITTED event")
    void testRecordReferralSubmitted() {
        OutboxEvent mockEvent = OutboxEvent.builder()
                .eventId("evt-ref-001")
                .eventType(EventType.REFERRAL_SUBMITTED)
                .status(OutboxStatus.PENDING)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_SUBMITTED),
                eq("REFERRAL_SUBMISSION"),
                eq(101L),
                eq(500L),
                eq("10"),
                eq("corr-123"),
                anyMap()
        )).thenReturn(mockEvent);

        OutboxEvent result = outboxService.recordReferralSubmitted(
                101L, 500L, 600L, 10L, "corr-123", Map.of("campaignId", 5L)
        );

        assertThat(result).isNotNull();
        assertThat(result.getEventId()).isEqualTo("evt-ref-001");
        assertThat(result.getEventType()).isEqualTo(EventType.REFERRAL_SUBMITTED);
    }

    @Test
    @DisplayName("recordCreditAwardIssued records REFERRAL_CREDIT_AWARD_ISSUED with award metadata")
    void testRecordCreditAwardIssued() {
        OutboxEvent mockEvent = OutboxEvent.builder()
                .eventId("evt-award-001")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .status(OutboxStatus.PENDING)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_CREDIT_AWARD_ISSUED),
                eq("REFERRAL_CREDIT_AWARD"),
                eq(200L),
                eq(500L),
                eq("10"),
                eq("src-evt-99"),
                anyMap()
        )).thenReturn(mockEvent);

        OutboxEvent result = outboxService.recordCreditAwardIssued(
                200L, "AWD-2026-001", 500L, 10L, BigDecimal.valueOf(500), "src-evt-99", "idem-key-1"
        );

        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(EventType.REFERRAL_CREDIT_AWARD_ISSUED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(transactionalOutboxService).recordEvent(
                eq(EventType.REFERRAL_CREDIT_AWARD_ISSUED),
                eq("REFERRAL_CREDIT_AWARD"),
                eq(200L),
                eq(500L),
                eq("10"),
                eq("src-evt-99"),
                payloadCaptor.capture()
        );

        Map<String, Object> payload = payloadCaptor.getValue();
        assertThat(payload.get("awardReference")).isEqualTo("AWD-2026-001");
        assertThat(payload.get("creditQuantity")).isEqualTo("500");
        assertThat(payload.get("idempotencyKey")).isEqualTo("idem-key-1");
    }

    @Test
    @DisplayName("recordCreditConsumed records REFERRAL_CREDIT_CONSUMED with transaction details")
    void testRecordCreditConsumed() {
        OutboxEvent mockEvent = OutboxEvent.builder()
                .eventId("evt-consume-001")
                .eventType(EventType.REFERRAL_CREDIT_CONSUMED)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_CREDIT_CONSUMED),
                eq("HIRR_CREDIT_TRANSACTION"),
                eq(0L),
                eq(500L),
                eq("10"),
                eq("TXN-REF-777"),
                anyMap()
        )).thenReturn(mockEvent);

        OutboxEvent result = outboxService.recordCreditConsumed(
                "TXN-REF-777", "HCA-USR-500", 500L, 10L, BigDecimal.valueOf(150), "RESUME_PARSING"
        );

        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(EventType.REFERRAL_CREDIT_CONSUMED);
    }

    @Test
    @DisplayName("recordCreditRedemptionSucceeded and Failed record appropriate outbox events")
    void testRecordCreditRedemption() {
        OutboxEvent successEvent = OutboxEvent.builder()
                .eventId("evt-red-001")
                .eventType(EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED),
                eq("CREDIT_REDEMPTION"),
                eq(0L),
                eq(500L),
                eq("10"),
                eq("RED-999"),
                anyMap()
        )).thenReturn(successEvent);

        OutboxEvent sResult = outboxService.recordCreditRedemptionSucceeded(
                "RED-999", "HCA-USR-500", 500L, 10L, BigDecimal.valueOf(500), "PRO_PLAN"
        );
        assertThat(sResult.getEventType()).isEqualTo(EventType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED);

        OutboxEvent failEvent = OutboxEvent.builder()
                .eventId("evt-red-002")
                .eventType(EventType.REFERRAL_CREDIT_REDEMPTION_FAILED)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_CREDIT_REDEMPTION_FAILED),
                eq("CREDIT_REDEMPTION"),
                eq(0L),
                eq(500L),
                eq("10"),
                eq("RED-1000"),
                anyMap()
        )).thenReturn(failEvent);

        OutboxEvent fResult = outboxService.recordCreditRedemptionFailed(
                "RED-1000", "HCA-USR-500", 500L, 10L, BigDecimal.valueOf(500), "Insufficient balance"
        );
        assertThat(fResult.getEventType()).isEqualTo(EventType.REFERRAL_CREDIT_REDEMPTION_FAILED);
    }

    @Test
    @DisplayName("recordDisputeAdjusted records REFERRAL_DISPUTE_ADJUSTED with creditDelta")
    void testRecordDisputeAdjusted() {
        OutboxEvent mockEvent = OutboxEvent.builder()
                .eventId("evt-disp-001")
                .eventType(EventType.REFERRAL_DISPUTE_ADJUSTED)
                .build();

        when(transactionalOutboxService.recordEvent(
                eq(EventType.REFERRAL_DISPUTE_ADJUSTED),
                eq("REFERRAL_DISPUTE"),
                eq(42L),
                isNull(),
                eq("10"),
                eq("DSP-2026-42"),
                anyMap()
        )).thenReturn(mockEvent);

        OutboxEvent result = outboxService.recordDisputeAdjusted(
                42L, "DSP-2026-42", 10L, BigDecimal.valueOf(250), "Dispute resolved in favor of referrer"
        );

        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(EventType.REFERRAL_DISPUTE_ADJUSTED);
    }
}

