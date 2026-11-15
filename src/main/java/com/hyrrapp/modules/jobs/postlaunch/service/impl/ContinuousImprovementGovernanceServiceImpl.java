package com.hyrrapp.modules.jobs.postlaunch.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.jobs.postlaunch.dto.*;
import com.hyrrapp.modules.jobs.postlaunch.entity.ContinuousImprovementProposalAuditEntity;
import com.hyrrapp.modules.jobs.postlaunch.entity.ContinuousImprovementProposalEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import com.hyrrapp.modules.jobs.postlaunch.repository.ContinuousImprovementProposalAuditRepository;
import com.hyrrapp.modules.jobs.postlaunch.repository.ContinuousImprovementProposalRepository;
import com.hyrrapp.modules.jobs.postlaunch.service.ContinuousImprovementGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContinuousImprovementGovernanceServiceImpl implements ContinuousImprovementGovernanceService {

    private final ContinuousImprovementProposalRepository proposalRepository;
    private final ContinuousImprovementProposalAuditRepository auditRepository;

    @Override
    @Transactional
    public ProposalDto submitProposal(CreateProposalRequest request, String authorEmail) {
        String proposalRef = "CIP-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        ContinuousImprovementProposalEntity entity = ContinuousImprovementProposalEntity.builder()
                .proposalRef(proposalRef)
                .title(request.getTitle().trim())
                .problemStatement(SensitiveDataRedactor.redact(request.getProblemStatement().trim()))
                .supportingEvidence(SensitiveDataRedactor.redact(request.getSupportingEvidence().trim()))
                .affectedFunctionality(request.getAffectedFunctionality().trim())
                .expectedBenefit(SensitiveDataRedactor.redact(request.getExpectedBenefit().trim()))
                .proposedChange(SensitiveDataRedactor.redact(request.getProposedChange().trim()))
                .riskAssessment(SensitiveDataRedactor.redact(request.getRiskAssessment().trim()))
                .acceptanceCriteria(SensitiveDataRedactor.redact(request.getAcceptanceCriteria().trim()))
                .authorEmail(authorEmail != null ? authorEmail : "author@hyrrapp.com")
                .status(ProposalStatus.SUBMITTED)
                .build();

        ContinuousImprovementProposalEntity saved = proposalRepository.save(entity);

        auditRepository.save(ContinuousImprovementProposalAuditEntity.builder()
                .proposalId(saved.getId())
                .fromStatus(null)
                .toStatus(ProposalStatus.SUBMITTED)
                .actorEmail(entity.getAuthorEmail())
                .decisionRationale("Proposal submitted for review")
                .build());

        log.info("[CIP] Improvement proposal submitted {} by {}", saved.getProposalRef(), saved.getAuthorEmail());
        return mapToDto(saved, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public ProposalDto getProposalByRef(String proposalRef) {
        ContinuousImprovementProposalEntity entity = proposalRepository.findByProposalRef(proposalRef)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with ref: " + proposalRef));

        List<ProposalAuditDto> audits = auditRepository.findByProposalIdOrderByCreatedAtDesc(entity.getId()).stream()
                .map(this::mapAuditToDto)
                .toList();

        return mapToDto(entity, audits);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProposalDto> getProposals(ProposalStatus status, Pageable pageable) {
        Page<ContinuousImprovementProposalEntity> page = (status != null)
                ? proposalRepository.findByStatus(status, pageable)
                : proposalRepository.findAll(pageable);
        return page.map(e -> mapToDto(e, List.of()));
    }

    @Override
    @Transactional
    public ProposalDto reviewProposal(String proposalRef, ReviewProposalRequest request, String reviewerEmail) {
        ContinuousImprovementProposalEntity entity = proposalRepository.findByProposalRef(proposalRef)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with ref: " + proposalRef));

        // 1. Separation of duties enforcement: author cannot approve their own proposal
        if (reviewerEmail != null && reviewerEmail.equalsIgnoreCase(entity.getAuthorEmail())) {
            throw new IllegalArgumentException("Separation of duties violation: Proposal author cannot review or approve their own proposal.");
        }

        ProposalStatus current = entity.getStatus();
        ProposalStatus target = request.getTargetStatus();

        if (!Set.of(ProposalStatus.APPROVED, ProposalStatus.REJECTED, ProposalStatus.DEFERRED).contains(target)) {
            throw new IllegalArgumentException("Review target status must be APPROVED, REJECTED, or DEFERRED.");
        }

        if (request.getDecisionRationale() == null || request.getDecisionRationale().trim().isEmpty()) {
            throw new IllegalArgumentException("Decision rationale is mandatory when reviewing a proposal.");
        }

        entity.setStatus(target);
        entity.setReviewerEmail(reviewerEmail != null ? reviewerEmail : "reviewer@hyrrapp.com");
        entity.setDecisionRationale(SensitiveDataRedactor.redact(request.getDecisionRationale().trim()));
        entity.setReviewedAt(LocalDateTime.now());

        ContinuousImprovementProposalEntity updated = proposalRepository.save(entity);

        auditRepository.save(ContinuousImprovementProposalAuditEntity.builder()
                .proposalId(updated.getId())
                .fromStatus(current)
                .toStatus(target)
                .actorEmail(reviewerEmail != null ? reviewerEmail : "reviewer@hyrrapp.com")
                .decisionRationale(request.getDecisionRationale())
                .build());

        log.info("[CIP] Proposal {} reviewed: {} by {}", proposalRef, target, reviewerEmail);

        List<ProposalAuditDto> audits = auditRepository.findByProposalIdOrderByCreatedAtDesc(updated.getId()).stream()
                .map(this::mapAuditToDto)
                .toList();

        return mapToDto(updated, audits);
    }

    @Override
    @Transactional
    public ProposalDto updateProposalProgress(String proposalRef, UpdateProposalProgressRequest request, String actorEmail) {
        ContinuousImprovementProposalEntity entity = proposalRepository.findByProposalRef(proposalRef)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with ref: " + proposalRef));

        ProposalStatus current = entity.getStatus();
        ProposalStatus target = request.getTargetStatus();

        if (!current.canTransitionTo(target)) {
            throw new IllegalArgumentException("Invalid proposal transition from " + current + " to " + target);
        }

        if (target == ProposalStatus.COMPLETED) {
            if (request.getValidationOutcome() == null || request.getValidationOutcome().trim().isEmpty()) {
                throw new IllegalArgumentException("Validation outcome and verification evidence are mandatory before completing proposal.");
            }
            entity.setCompletedAt(LocalDateTime.now());
        }

        entity.setStatus(target);
        if (request.getImplementationReference() != null) {
            entity.setImplementationReference(request.getImplementationReference().trim());
        }
        if (request.getValidationOutcome() != null) {
            entity.setValidationOutcome(SensitiveDataRedactor.redact(request.getValidationOutcome().trim()));
        }

        ContinuousImprovementProposalEntity updated = proposalRepository.save(entity);

        auditRepository.save(ContinuousImprovementProposalAuditEntity.builder()
                .proposalId(updated.getId())
                .fromStatus(current)
                .toStatus(target)
                .actorEmail(actorEmail != null ? actorEmail : "admin@hyrrapp.com")
                .decisionRationale(request.getValidationOutcome() != null ? request.getValidationOutcome() : "Transitioned to " + target)
                .build());

        log.info("[CIP] Proposal {} progress updated to {} by {}", proposalRef, target, actorEmail);

        List<ProposalAuditDto> audits = auditRepository.findByProposalIdOrderByCreatedAtDesc(updated.getId()).stream()
                .map(this::mapAuditToDto)
                .toList();

        return mapToDto(updated, audits);
    }

    private ProposalDto mapToDto(ContinuousImprovementProposalEntity e, List<ProposalAuditDto> audits) {
        return ProposalDto.builder()
                .id(e.getId())
                .proposalRef(e.getProposalRef())
                .title(e.getTitle())
                .problemStatement(e.getProblemStatement())
                .supportingEvidence(e.getSupportingEvidence())
                .affectedFunctionality(e.getAffectedFunctionality())
                .expectedBenefit(e.getExpectedBenefit())
                .proposedChange(e.getProposedChange())
                .riskAssessment(e.getRiskAssessment())
                .acceptanceCriteria(e.getAcceptanceCriteria())
                .authorEmail(e.getAuthorEmail())
                .reviewerEmail(e.getReviewerEmail())
                .decisionRationale(e.getDecisionRationale())
                .status(e.getStatus())
                .implementationReference(e.getImplementationReference())
                .validationOutcome(e.getValidationOutcome())
                .reviewedAt(e.getReviewedAt())
                .completedAt(e.getCompletedAt())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .auditHistory(audits)
                .build();
    }

    private ProposalAuditDto mapAuditToDto(ContinuousImprovementProposalAuditEntity a) {
        return ProposalAuditDto.builder()
                .id(a.getId())
                .fromStatus(a.getFromStatus())
                .toStatus(a.getToStatus())
                .actorEmail(a.getActorEmail())
                .decisionRationale(a.getDecisionRationale())
                .createdAt(a.getCreatedAt())
                .build();
    }
}

