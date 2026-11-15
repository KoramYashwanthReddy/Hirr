package com.hyrrapp.modules.support.trustsafety.service;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;

public interface TrustSafetyNotificationService {

    void notifyInvestigatorAssigned(TrustSafetyInvestigationEntity investigation, String actorName);

    void notifyInvestigationEscalated(TrustSafetyInvestigationEntity investigation, String reason, String targetRole);

    void notifyConflictFlagged(TrustSafetyInvestigationEntity investigation, String investigatorId, String details);
}

