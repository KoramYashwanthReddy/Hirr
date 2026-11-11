package com.hyrrapp.modules.referral.superadmin.fraud.service;

import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.NoteType;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface SuperAdminReferralFraudInvestigationService {

    FraudQueueMetricsDto getInvestigationMetrics();

    Page<InvestigationCaseDto> searchCases(
            CaseStatus status,
            CasePriority priority,
            String riskCategory,
            String query,
            Long companyId,
            Pageable pageable);

    InvestigationCaseDetailDto getCaseDetail(String caseReference);

    CaseEvidenceDossierDto getCaseEvidenceDossier(String caseReference);

    InvestigationCaseDto createCase(CreateCaseRequest request, Authentication authentication);

    InvestigationCaseDto assignCase(String caseReference, AdminAssignCaseRequest request, Authentication authentication);

    InvestigationCaseDto updateCaseStatus(String caseReference, AdminUpdateCaseStatusRequest request, Authentication authentication);

    CaseNoteDto addNote(String caseReference, String content, NoteType noteType, Authentication authentication);

    CaseDecisionDto recordDecision(String caseReference, AdminResolveCaseRequest request, Authentication authentication);

    RiskDetectionSweepResultDto runDeterministicRiskDetectionSweep(Authentication authentication);
}

