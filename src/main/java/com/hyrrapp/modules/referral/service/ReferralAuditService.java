package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Map;

/**
 * Service contract for Module 07: Referral Audit Logging & Administrative Action History.
 * Provides centralized transactional audit event recording, sensitive-field redaction,
 * referral lifecycle instrumentation, and tenant-isolated history retrieval.
 */
public interface ReferralAuditService {

    ReferralAuditOverviewDto getAuditOverview(Authentication authentication, Long companyId);

    List<ReferralAuditEventTypeDto> getEventCatalogue(ReferralAuditEventCategory category);

    ReferralAuditEventDto recordEvent(
            Authentication authentication,
            ReferralAuditEventType eventType,
            String resourceType,
            Long resourceId,
            Long referralId,
            Long campaignId,
            Long companyId,
            ReferralAuditOutcome outcome,
            String changeSummary,
            Map<String, Object> previousState,
            Map<String, Object> resultingState,
            String adminReason,
            String idempotencyKey,
            String sourceChannel,
            Map<String, Object> metadata);

    ReferralAuditEventDto recordSecurityOrRejectionEvent(
            Authentication authentication,
            ReferralAuditEventType eventType,
            Long referralId,
            Long companyId,
            ReferralAuditOutcome outcome,
            String summary,
            String reason);

    ReferralSubmissionEntity submitReferralWithAudit(
            Authentication authentication,
            Long companyId,
            ReferralSubmissionEntity submissionPayload,
            String sourceChannel);

    ReferralAuditEventDto executeReferralActionWithAudit(
            Authentication authentication,
            Long referralId,
            ReferralAdminActionRequest request);

    Page<ReferralAuditEventDto> getReferralAuditHistory(
            Authentication authentication,
            Long referralId,
            Long companyId,
            Pageable pageable);

    ReferralAuditEventDto getReferralAuditEventById(
            Authentication authentication,
            Long referralId,
            Long auditId,
            Long companyId);

    Page<ReferralAuditEventDto> searchAdminAuditHistory(
            Authentication authentication,
            ReferralAuditSearchRequest searchRequest);

    void rejectAuditMutationAttempt(
            Authentication authentication,
            Long auditId,
            String attemptedOperation);
}

