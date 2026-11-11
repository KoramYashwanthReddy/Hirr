package com.hyrrapp.modules.fraudqueue.service;

import com.hyrrapp.modules.fraudqueue.dto.*;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.EnforcementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface FraudReviewQueueService {

    InvestigationCaseDto createCase(Authentication authentication, Long companyId, CreateCaseRequest request);

    Page<InvestigationCaseDto> getCases(
            Authentication authentication, Long companyId, CaseStatus status, CasePriority priority, Pageable pageable);

    InvestigationCaseDetailDto getCaseDetail(Authentication authentication, Long companyId, String caseReference);

    InvestigationCaseDto assignCase(
            Authentication authentication, Long companyId, String caseReference, AssignCaseRequest request);

    InvestigationCaseDto updateCaseStatus(
            Authentication authentication, Long companyId, String caseReference, UpdateCaseStatusRequest request);

    CaseNoteDto addNote(
            Authentication authentication, Long companyId, String caseReference, AddNoteRequest request);

    CaseDecisionDto recordDecision(
            Authentication authentication, Long companyId, String caseReference, RecordDecisionRequest request);

    EnforcementActionDto proposeEnforcement(
            Authentication authentication, Long companyId, String caseReference, ProposeEnforcementRequest request);

    EnforcementActionDto approveEnforcement(
            Authentication authentication, Long companyId, String actionReference, ApproveEnforcementRequest request);

    EnforcementActionDto rejectEnforcement(
            Authentication authentication, Long companyId, String actionReference, RejectEnforcementRequest request);

    EnforcementActionDto revokeEnforcement(
            Authentication authentication, Long companyId, String actionReference, RevokeEnforcementRequest request);

    Page<EnforcementActionDto> getEnforcementActions(
            Authentication authentication, Long companyId, EnforcementStatus status, Pageable pageable);

    FraudQueueMetricsDto getMetrics(Authentication authentication, Long companyId);

    List<FraudQueuePolicyDto> getPolicies();
}

