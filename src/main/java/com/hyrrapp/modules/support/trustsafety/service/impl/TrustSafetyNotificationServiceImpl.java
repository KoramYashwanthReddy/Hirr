package com.hyrrapp.modules.support.trustsafety.service.impl;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyNotificationServiceImpl implements TrustSafetyNotificationService {

    @Override
    public void notifyInvestigatorAssigned(TrustSafetyInvestigationEntity investigation, String actorName) {
        // Redacted confidential notification: reference, priority, and role only. No victim PII or sensitive payload.
        log.info("DISPATCH_NOTIFICATION [INVESTIGATOR_ASSIGNED]: Investigation '{}' (Priority: {}) assigned to investigator '{}' by '{}'.",
                investigation.getInvestigationReference(),
                investigation.getPriority(),
                investigation.getAssignedInvestigatorId(),
                actorName);
    }

    @Override
    public void notifyInvestigationEscalated(TrustSafetyInvestigationEntity investigation, String reason, String targetRole) {
        log.warn("DISPATCH_NOTIFICATION [INVESTIGATION_ESCALATED]: Investigation '{}' escalated to role '{}'. Reason: '{}'",
                investigation.getInvestigationReference(),
                targetRole != null ? targetRole : "MANAGEMENT",
                reason);
    }

    @Override
    public void notifyConflictFlagged(TrustSafetyInvestigationEntity investigation, String investigatorId, String details) {
        log.warn("DISPATCH_NOTIFICATION [CONFLICT_OF_INTEREST]: Potential conflict detected for investigator '{}' on investigation '{}'. Details: {}",
                investigatorId,
                investigation.getInvestigationReference(),
                details);
    }
}

