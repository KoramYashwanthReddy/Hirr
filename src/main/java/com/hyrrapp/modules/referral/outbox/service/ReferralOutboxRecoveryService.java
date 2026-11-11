package com.hyrrapp.modules.referral.outbox.service;

import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxEventItemDto;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service for Referral Outbox Inspection, Failure Recovery, and Authorized Event Replay (Module 92).
 */
public interface ReferralOutboxRecoveryService {

    ReferralOutboxMetricsDto getMetrics();

    Page<ReferralOutboxEventItemDto> getOutboxEvents(OutboxStatus status, String eventType, Pageable pageable);

    ReplayOutboxEventResponse replayEvent(String eventId, String reason, Authentication authentication);
}

