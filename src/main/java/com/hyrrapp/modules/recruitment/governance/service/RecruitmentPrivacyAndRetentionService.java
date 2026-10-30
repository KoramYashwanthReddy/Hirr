package com.hyrrapp.modules.recruitment.governance.service;

import com.hyrrapp.modules.recruitment.governance.dto.*;
import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldScopeType;
import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestType;

import java.util.List;

public interface RecruitmentPrivacyAndRetentionService {

    CandidatePrivacyRequestDto submitPrivacyRequest(Long candidateId, String candidateEmail, Long tenantId, PrivacyRequestType requestType);

    List<CandidatePrivacyRequestDto> getCandidateRequests(Long candidateId);

    CandidateDataExportDto exportCandidatePersonalData(Long candidateId, Long tenantId);

    CandidatePrivacyRequestDto processCandidateDeletion(String requestRef, String approvedByEmail);

    LegalHoldDto placeLegalHold(LegalHoldRequestDto request, String placedByEmail);

    LegalHoldDto releaseLegalHold(String holdRef, String releasedByEmail);

    boolean isUnderLegalHold(LegalHoldScopeType scopeType, Long targetId);

    List<LegalHoldDto> getActiveLegalHolds();

    RetentionExecutionSummaryDto executeRetentionSweep();

    List<RetentionPolicyDto> getRetentionPolicies();

    RetentionPolicyDto updateRetentionPolicy(String dataCategory, int durationDays, boolean active);
}

