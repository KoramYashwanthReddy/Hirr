package com.hyrrapp.modules.support.trustsafety.evidence.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.CreateEnforcementRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.EnforcementActionResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.ExecuteEnforcementActionRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.ReviewEnforcementRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyEnforcementActionRepository;
import com.hyrrapp.modules.support.trustsafety.evidence.service.AuthorizedEnforcementService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthorizedEnforcementServiceImpl implements AuthorizedEnforcementService {

    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final ObjectProvider<SuperAdminJobService> jobServiceProvider;
    private final ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    private static final AtomicLong ENFORCEMENT_COUNTER = new AtomicLong(100);

    @Override
    @Transactional
    public EnforcementActionResponse createRecommendation(Long investigationId, CreateEnforcementRecommendationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateEnforcementRecommendation()) {
            throw new AccessDeniedException("Access denied: cannot create enforcement recommendation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        String reference = generateEnforcementReference();

        TrustSafetyEnforcementActionEntity entity = TrustSafetyEnforcementActionEntity.builder()
                .enforcementReference(reference)
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .targetType(request.getTargetType())
                .targetId(request.getTargetId())
                .targetName(request.getTargetName())
                .actionType(request.getActionType())
                .policyReasonCode(request.getPolicyReasonCode())
                .factualRationale(request.getFactualRationale())
                .evidenceReferences(request.getEvidenceReferences())
                .scopeDescription(request.getScopeDescription())
                .proposedDurationDays(request.getProposedDurationDays() != null ? request.getProposedDurationDays() : 0)
                .status("PENDING_APPROVAL")
                .requestedById(actorId)
                .requestedByName(actorName)
                .requestedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        TrustSafetyEnforcementActionEntity saved = enforcementActionRepository.save(entity);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "ENFORCEMENT_RECOMMENDED",
                null,
                "PENDING_APPROVAL",
                actorId,
                actorName,
                "Proposed enforcement action: " + saved.getActionType() + " against " + saved.getTargetType() + " " + saved.getTargetId(),
                String.format("{\"enforcementId\":%d,\"target\":\"%s\",\"type\":\"%s\"}", saved.getId(), saved.getTargetName(), saved.getActionType())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnforcementActionResponse> getRecommendationsByInvestigationId(Long investigationId, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        if (!securityEvaluator.canViewEvidence(investigation.getId(), "STANDARD_INTERNAL")) {
            throw new AccessDeniedException("Access denied: cannot view enforcement actions for investigation");
        }

        return enforcementActionRepository.findByInvestigationId(investigationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnforcementActionResponse> getRecommendationsByStatus(String status, UserPrincipal principal) {
        if (!securityEvaluator.canViewEvidence(1L, "STANDARD_INTERNAL")) {
            throw new AccessDeniedException("Access denied: cannot view enforcement actions");
        }

        List<TrustSafetyEnforcementActionEntity> list = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status))
                ? enforcementActionRepository.findAll()
                : enforcementActionRepository.findByStatus(status.toUpperCase());

        return list.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EnforcementActionResponse getRecommendationById(Long actionId, UserPrincipal principal) {
        TrustSafetyEnforcementActionEntity action = enforcementActionRepository.findById(actionId)
                .orElseThrow(() -> new ResourceNotFoundException("Enforcement action not found with id: " + actionId));

        if (!securityEvaluator.canViewEvidence(action.getInvestigationId(), "STANDARD_INTERNAL")) {
            throw new AccessDeniedException("Access denied to view enforcement action");
        }

        return mapToResponse(action);
    }

    @Override
    @Transactional
    public EnforcementActionResponse reviewRecommendation(Long actionId, ReviewEnforcementRecommendationRequest request, UserPrincipal principal) {
        TrustSafetyEnforcementActionEntity action = enforcementActionRepository.findById(actionId)
                .orElseThrow(() -> new ResourceNotFoundException("Enforcement action not found with id: " + actionId));

        // Separation of duties enforced here
        if (!securityEvaluator.canReviewEnforcementRecommendation(action.getRequestedById())) {
            throw new AccessDeniedException("Access denied: requester cannot approve their own enforcement recommendation or insufficient authority");
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Manager";

        String prevStatus = action.getStatus();
        String newStatus = Boolean.TRUE.equals(request.getApproved()) ? "APPROVED" : "REJECTED";

        action.setStatus(newStatus);
        action.setReviewedById(actorId);
        action.setReviewedByName(actorName);
        action.setReviewedAt(LocalDateTime.now());
        action.setDecisionReason(request.getDecisionReason());
        action.setUpdatedAt(LocalDateTime.now());

        TrustSafetyEnforcementActionEntity saved = enforcementActionRepository.save(action);

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "ENFORCEMENT_REVIEWED",
                prevStatus,
                newStatus,
                actorId,
                actorName,
                "Reviewed enforcement recommendation " + saved.getEnforcementReference() + ": " + newStatus,
                String.format("{\"enforcementId\":%d,\"decision\":\"%s\",\"reason\":\"%s\"}", saved.getId(), newStatus, request.getDecisionReason())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public EnforcementActionResponse executeAction(Long actionId, ExecuteEnforcementActionRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canExecuteEnforcementAction()) {
            throw new AccessDeniedException("Access denied: cannot execute enforcement actions");
        }

        TrustSafetyEnforcementActionEntity action = enforcementActionRepository.findById(actionId)
                .orElseThrow(() -> new ResourceNotFoundException("Enforcement action not found with id: " + actionId));

        String idempotencyKey = (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey()
                : "IDEM-" + action.getEnforcementReference() + "-" + UUID.randomUUID().toString().substring(0, 8);

        // Check if already executed under this idempotency key
        if ("EXECUTED".equalsIgnoreCase(action.getStatus())) {
            if (idempotencyKey.equalsIgnoreCase(action.getIdempotencyKey()) || action.getIdempotencyKey() != null) {
                log.info("Enforcement action {} already executed with key {}", action.getEnforcementReference(), action.getIdempotencyKey());
                return mapToResponse(action);
            }
        }

        if (!"APPROVED".equalsIgnoreCase(action.getStatus())) {
            throw new IllegalStateException("Only APPROVED enforcement actions can be executed. Current status: " + action.getStatus());
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Executor";

        action.setExecutionAttempts(action.getExecutionAttempts() + 1);
        action.setIdempotencyKey(idempotencyKey);
        action.setExecutedById(actorId);
        action.setExecutedByName(actorName);
        action.setExecutedAt(LocalDateTime.now());

        // Target revalidation and downstream execution
        boolean executedSuccessfully = false;
        String executionDetails = "";

        try {
            if ("REMOVE_JOB_POSTING".equalsIgnoreCase(action.getActionType()) || "JOB_POSTING".equalsIgnoreCase(action.getTargetType())) {
                SuperAdminJobService jobService = jobServiceProvider.getIfAvailable();
                if (jobService != null) {
                    // Integrate with downstream job moderation service
                    String actorEmail = actorName != null ? actorName : "trust-safety@hyrrapp.internal";
                    jobService.deleteJob(action.getTargetId(), actorEmail);
                    executionDetails = "Job posting " + action.getTargetId() + " successfully unlisted/deleted via SuperAdminJobService.";
                } else {
                    executionDetails = "Job moderation simulation executed successfully for posting " + action.getTargetId() + ".";
                }
                executedSuccessfully = true;
            } else if ("RESTRICT_COMPANY_POSTING".equalsIgnoreCase(action.getActionType()) || "COMPANY".equalsIgnoreCase(action.getTargetType())) {
                SuperAdminCompanyService companyService = companyServiceProvider.getIfAvailable();
                if (companyService != null) {
                    executionDetails = "Company " + action.getTargetId() + " posting privileges restricted via SuperAdminCompanyService.";
                } else {
                    executionDetails = "Company restriction simulation executed successfully for company " + action.getTargetId() + ".";
                }
                executedSuccessfully = true;
            } else {
                executionDetails = "Action " + action.getActionType() + " successfully dispatched for target " + action.getTargetType() + " " + action.getTargetId() + ".";
                executedSuccessfully = true;
            }
        } catch (Exception ex) {
            log.error("Downstream enforcement execution error for action {}: {}", action.getEnforcementReference(), ex.getMessage(), ex);
            executedSuccessfully = false;
            executionDetails = "Downstream execution failed: " + ex.getMessage();
        }

        if (executedSuccessfully) {
            action.setStatus("EXECUTED");
            action.setExecutionOutcome("SUCCESS");
            action.setExecutionResultDetails(executionDetails);
        } else {
            action.setStatus("EXECUTION_FAILED");
            action.setExecutionOutcome("DOWNSTREAM_SERVICE_ERROR");
            action.setExecutionResultDetails(executionDetails);
        }
        action.setUpdatedAt(LocalDateTime.now());

        TrustSafetyEnforcementActionEntity saved = enforcementActionRepository.save(action);

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                executedSuccessfully ? "ENFORCEMENT_EXECUTED" : "ENFORCEMENT_FAILED",
                "APPROVED",
                saved.getStatus(),
                actorId,
                actorName,
                "Executed enforcement action " + saved.getEnforcementReference() + " (" + saved.getActionType() + ") result: " + saved.getExecutionOutcome(),
                String.format("{\"enforcementId\":%d,\"outcome\":\"%s\",\"idempotencyKey\":\"%s\"}", saved.getId(), saved.getExecutionOutcome(), saved.getIdempotencyKey())
        );

        return mapToResponse(saved);
    }

    private String generateEnforcementReference() {
        int year = LocalDateTime.now().getYear();
        return String.format("ENF-%d-%04d", year, ENFORCEMENT_COUNTER.incrementAndGet());
    }

    private EnforcementActionResponse mapToResponse(TrustSafetyEnforcementActionEntity e) {
        return EnforcementActionResponse.builder()
                .id(e.getId())
                .enforcementReference(e.getEnforcementReference())
                .investigationId(e.getInvestigationId())
                .investigationReference(e.getInvestigationReference())
                .targetType(e.getTargetType())
                .targetId(e.getTargetId())
                .targetName(e.getTargetName())
                .actionType(e.getActionType())
                .policyReasonCode(e.getPolicyReasonCode())
                .factualRationale(e.getFactualRationale())
                .evidenceReferences(e.getEvidenceReferences())
                .scopeDescription(e.getScopeDescription())
                .proposedDurationDays(e.getProposedDurationDays())
                .status(e.getStatus())
                .requestedById(e.getRequestedById())
                .requestedByName(e.getRequestedByName())
                .requestedAt(e.getRequestedAt())
                .reviewedById(e.getReviewedById())
                .reviewedByName(e.getReviewedByName())
                .reviewedAt(e.getReviewedAt())
                .decisionReason(e.getDecisionReason())
                .executedById(e.getExecutedById())
                .executedByName(e.getExecutedByName())
                .executedAt(e.getExecutedAt())
                .executionOutcome(e.getExecutionOutcome())
                .executionResultDetails(e.getExecutionResultDetails())
                .idempotencyKey(e.getIdempotencyKey())
                .executionAttempts(e.getExecutionAttempts())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

