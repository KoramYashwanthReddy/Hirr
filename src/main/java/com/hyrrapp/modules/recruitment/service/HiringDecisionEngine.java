package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface HiringDecisionEngine {

    DecisionEligibilityResponse evaluateEligibility(Long companyId, Long applicationId, String username);

    HiringDecisionDto saveDraft(Long companyId, HiringDecisionRequest request, String username);

    HiringDecisionDto submitDecision(Long companyId, HiringDecisionRequest request, String username);

    HiringDecisionDto approveDecision(Long companyId, Long decisionId, HiringApprovalRequest request, String username);

    HiringDecisionDto rejectDecisionRequest(Long companyId, Long decisionId, String reason, String username);

    HiringDecisionDto returnForRevision(Long companyId, Long decisionId, String reason, String username);

    HiringDecisionDto supersedeDecision(Long companyId, Long decisionId, HiringDecisionRequest newRequest, String username);

    HiringDecisionDto overrideDecision(Long companyId, Long decisionId, HiringDecisionOverrideRequest request, String username);

    HiringDecisionDto getDecisionById(Long companyId, Long decisionId, String username);

    HiringDecisionDto getActiveDecisionForApplication(Long companyId, Long applicationId, String username);

    List<HiringDecisionActionDto> getDecisionHistory(Long companyId, Long decisionId, String username);

    PageResponse<HiringDecisionDto> getPendingApprovals(Long companyId, Pageable pageable, String username);

    OfferEligibilityResponse getOfferEligibility(Long companyId, Long applicationId, String username);
}

