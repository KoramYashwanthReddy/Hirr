package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import org.springframework.data.domain.Pageable;

public interface HiringCollaborationService {

    HiringDecisionDto recordDecision(Long companyId, HiringDecisionRequest request, String username);

    HiringDecisionDto approveDecision(Long companyId, Long decisionId, HiringApprovalRequest request, String username);

    HiringDecisionDto overrideDecision(Long companyId, Long decisionId, HiringDecisionOverrideRequest request, String username);

    HiringDecisionDto getDecisionByApplication(Long companyId, Long applicationId);

    PageResponse<HiringDecisionDto> getDecisions(Long companyId, HiringDecisionStatus decision, ApprovalStatus approvalStatus, Pageable pageable);
}
