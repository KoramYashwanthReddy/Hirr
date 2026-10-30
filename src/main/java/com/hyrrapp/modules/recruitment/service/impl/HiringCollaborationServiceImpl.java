package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class HiringCollaborationServiceImpl implements HiringCollaborationService {

    private final HiringDecisionEngine hiringDecisionEngine;
    private final HiringDecisionRepository hiringDecisionRepository;

    @Override
    @Transactional
    public HiringDecisionDto recordDecision(Long companyId, HiringDecisionRequest request, String username) {
        return hiringDecisionEngine.submitDecision(companyId, request, username);
    }

    @Override
    @Transactional
    public HiringDecisionDto approveDecision(Long companyId, Long decisionId, HiringApprovalRequest request, String username) {
        return hiringDecisionEngine.approveDecision(companyId, decisionId, request, username);
    }

    @Override
    @Transactional
    public HiringDecisionDto overrideDecision(Long companyId, Long decisionId, HiringDecisionOverrideRequest request, String username) {
        return hiringDecisionEngine.overrideDecision(companyId, decisionId, request, username);
    }

    @Override
    @Transactional(readOnly = true)
    public HiringDecisionDto getDecisionByApplication(Long companyId, Long applicationId) {
        // Find active un-superseded decision
        return hiringDecisionEngine.getActiveDecisionForApplication(companyId, applicationId, "system");
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HiringDecisionDto> getDecisions(Long companyId, HiringDecisionStatus decision, ApprovalStatus approvalStatus, Pageable pageable) {
        Page<HiringDecision> page;
        if (approvalStatus != null) {
            page = hiringDecisionRepository.findByCompanyIdAndApprovalStatus(companyId, approvalStatus, pageable);
        } else if (decision != null) {
            page = hiringDecisionRepository.findByCompanyIdAndDecision(companyId, decision, pageable);
        } else {
            page = hiringDecisionRepository.findByCompanyId(companyId, pageable);
        }

        return PageResponse.of(page.map(d -> HiringDecisionDto.builder()
                .id(d.getId())
                .applicationId(d.getApplicationId())
                .jobId(d.getJobId())
                .companyId(d.getCompanyId())
                .decisionMakerId(d.getDecisionMakerId())
                .decisionMakerName(d.getDecisionMakerName())
                .decision(d.getDecision())
                .workflowStatus(d.getWorkflowStatus())
                .decisionType(d.getDecisionType())
                .recommendation(d.getRecommendation())
                .rationale(d.getRationale())
                .notes(d.getNotes())
                .requiresApproval(d.getRequiresApproval())
                .approvalStatus(d.getApprovalStatus())
                .approverId(d.getApproverId())
                .approverName(d.getApproverName())
                .approvalNotes(d.getApprovalNotes())
                .approvedAt(d.getApprovedAt())
                .isOverride(d.getIsOverride())
                .isOverridden(d.getIsOverride())
                .overrideReason(d.getOverrideReason())
                .originalDecision(d.getOriginalDecision())
                .overrideActorId(d.getOverrideActorId())
                .decidedAt(d.getDecidedAt())
                .submittedAt(d.getSubmittedAt())
                .submittedByUserId(d.getSubmittedByUserId())
                .isSuperseded(d.getIsSuperseded())
                .supersededById(d.getSupersededById())
                .supersededDecisionId(d.getSupersededDecisionId())
                .recommendedSalary(d.getRecommendedSalary())
                .recommendedCurrency(d.getRecommendedCurrency())
                .recommendedTitle(d.getRecommendedTitle())
                .evidenceSummary(d.getEvidenceSummary())
                .aggregateEvaluationScore(d.getAggregateEvaluationScore())
                .consensusRecommendation(d.getConsensusRecommendation())
                .version(d.getVersion())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build()));
    }
}
