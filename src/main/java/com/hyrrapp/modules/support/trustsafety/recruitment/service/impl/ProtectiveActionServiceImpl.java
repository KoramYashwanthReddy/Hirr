package com.hyrrapp.modules.support.trustsafety.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.CreateRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ExecuteRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecommendationResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.ProtectiveActionRecommendationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.repository.ProtectiveActionRecommendationRepository;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.ProtectiveActionService;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProtectiveActionServiceImpl implements ProtectiveActionService {

    private final ProtectiveActionRecommendationRepository recommendationRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final ObjectProvider<SuperAdminJobService> jobServiceProvider;
    private final ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Override
    @Transactional
    public RecommendationResponse createRecommendation(Long investigationId, CreateRecommendationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateProtectiveRecommendation()) {
            throw new AccessDeniedException("Access denied: cannot create protective action recommendation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Investigator";

        ProtectiveActionRecommendationEntity entity = ProtectiveActionRecommendationEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .recommendationType(request.getRecommendationType())
                .targetEntityType(request.getTargetEntityType())
                .targetEntityId(request.getTargetEntityId())
                .targetEntityName(request.getTargetEntityName())
                .rationale(request.getRationale())
                .status("DRAFT")
                .requestedById(actorId)
                .requestedByName(actorName)
                .requestedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ProtectiveActionRecommendationEntity saved = recommendationRepository.save(entity);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "RECOMMENDATION_CREATED",
                null,
                "DRAFT",
                actorId,
                actorName,
                "Created protective action recommendation: " + request.getRecommendationType(),
                String.format("{\"recommendationId\":%d,\"type\":\"%s\"}", saved.getId(), saved.getRecommendationType())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecommendationResponse> getRecommendationsByInvestigationId(Long investigationId, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        if (!securityEvaluator.canViewTrustSafetyInvestigation(investigation.getId(), investigation.getConfidentialityLevel(), investigation.getAssignedInvestigatorId())) {
            throw new AccessDeniedException("Access denied to view recommendations for investigation");
        }

        return recommendationRepository.findByInvestigationId(investigationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RecommendationResponse submitRecommendationForReview(Long investigationId, Long recommendationId, UserPrincipal principal) {
        if (!securityEvaluator.canCreateProtectiveRecommendation()) {
            throw new AccessDeniedException("Access denied: cannot submit recommendation for review");
        }

        ProtectiveActionRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + recommendationId));

        recommendation.setStatus("SUBMITTED_FOR_REVIEW");
        recommendation.setUpdatedAt(LocalDateTime.now());
        ProtectiveActionRecommendationEntity updated = recommendationRepository.save(recommendation);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        auditService.recordAuditEvent(
                recommendation.getInvestigationId(),
                recommendation.getInvestigationReference(),
                "RECOMMENDATION_SUBMITTED",
                "DRAFT",
                "SUBMITTED_FOR_REVIEW",
                actorId,
                principal != null ? principal.getUsername() : "Investigator",
                "Submitted protective action recommendation #" + recommendation.getId() + " for review",
                String.format("{\"recommendationId\":%d}", recommendation.getId())
        );

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RecommendationResponse reviewRecommendation(Long investigationId, Long recommendationId, ReviewRecommendationRequest request, UserPrincipal principal) {
        ProtectiveActionRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + recommendationId));

        // Enforce Separation of Duties
        if (!securityEvaluator.canReviewProtectiveRecommendation(recommendation.getRequestedById())) {
            throw new AccessDeniedException("Access denied: Separation of duties violation or insufficient review permissions");
        }

        String decision = request.getDecision().toUpperCase();
        String targetStatus = "APPROVE".equals(decision) || "APPROVED".equals(decision) ? "APPROVED" : "REJECTED";

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Reviewer";

        recommendation.setStatus(targetStatus);
        recommendation.setReviewedById(actorId);
        recommendation.setReviewedByName(actorName);
        recommendation.setReviewedAt(LocalDateTime.now());
        recommendation.setReviewDecisionNotes(request.getReviewDecisionNotes());
        recommendation.setUpdatedAt(LocalDateTime.now());

        ProtectiveActionRecommendationEntity updated = recommendationRepository.save(recommendation);

        auditService.recordAuditEvent(
                recommendation.getInvestigationId(),
                recommendation.getInvestigationReference(),
                "RECOMMENDATION_REVIEWED",
                "SUBMITTED_FOR_REVIEW",
                targetStatus,
                actorId,
                actorName,
                String.format("Reviewed protective action recommendation #%d: %s", recommendation.getId(), targetStatus),
                String.format("{\"recommendationId\":%d,\"decision\":\"%s\"}", recommendation.getId(), targetStatus)
        );

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public RecommendationResponse executeRecommendation(Long investigationId, Long recommendationId, ExecuteRecommendationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canExecuteProtectiveAction()) {
            throw new AccessDeniedException("Access denied: Managerial or Administrator authority required to execute protective actions");
        }

        ProtectiveActionRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + recommendationId));

        if (!"APPROVED".equals(recommendation.getStatus())) {
            throw new IllegalStateException("Only APPROVED protective recommendations can be executed. Current status: " + recommendation.getStatus());
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System";
        String executionRef = "EXEC-" + System.currentTimeMillis();
        String executionOutcome = "Action executed successfully";

        // Invoke existing moderation hook if applicable
        try {
            if ("RESTRICT_JOB_POSTING".equalsIgnoreCase(recommendation.getRecommendationType()) ||
                "REMOVE_JOB_POSTING".equalsIgnoreCase(recommendation.getRecommendationType())) {
                SuperAdminJobService jobService = jobServiceProvider.getIfAvailable();
                if (jobService != null && recommendation.getTargetEntityId() != null) {
                    try {
                        Long targetJobId = Long.parseLong(recommendation.getTargetEntityId());
                        jobService.updateJobStatus(targetJobId, "SUSPENDED", actorName);
                        executionOutcome = "Job #" + targetJobId + " transitioned to SUSPENDED via SuperAdminJobService";
                    } catch (NumberFormatException nfe) {
                        executionOutcome = "Job reference noted for manual suspension: " + recommendation.getTargetEntityId();
                    }
                }
            } else if ("REQUEST_COMPANY_VERIFICATION".equalsIgnoreCase(recommendation.getRecommendationType()) ||
                       "REVIEW_COMPANY_PROFILE".equalsIgnoreCase(recommendation.getRecommendationType())) {
                SuperAdminCompanyService companyService = companyServiceProvider.getIfAvailable();
                if (companyService != null && recommendation.getTargetEntityId() != null) {
                    try {
                        Long targetCompanyId = Long.parseLong(recommendation.getTargetEntityId());
                        companyService.updateCompanyStatus(targetCompanyId, "UNDER_REVIEW", actorName);
                        executionOutcome = "Company #" + targetCompanyId + " updated to UNDER_REVIEW via SuperAdminCompanyService";
                    } catch (NumberFormatException nfe) {
                        executionOutcome = "Company reference noted for review: " + recommendation.getTargetEntityId();
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Integration hook execution warning: {}", ex.getMessage());
            executionOutcome = "Action executed with operational notice: " + ex.getMessage();
        }

        recommendation.setStatus("EXECUTED");
        recommendation.setExecutionActorId(actorId);
        recommendation.setExecutionTimestamp(LocalDateTime.now());
        recommendation.setExecutionReference(executionRef);
        recommendation.setExecutionOutcome(executionOutcome);
        recommendation.setUpdatedAt(LocalDateTime.now());

        ProtectiveActionRecommendationEntity updated = recommendationRepository.save(recommendation);

        auditService.recordAuditEvent(
                recommendation.getInvestigationId(),
                recommendation.getInvestigationReference(),
                "ACTION_EXECUTED",
                "APPROVED",
                "EXECUTED",
                actorId,
                actorName,
                String.format("Executed protective action recommendation #%d: %s", recommendation.getId(), executionOutcome),
                String.format("{\"recommendationId\":%d,\"executionRef\":\"%s\"}", recommendation.getId(), executionRef)
        );

        return mapToResponse(updated);
    }

    private RecommendationResponse mapToResponse(ProtectiveActionRecommendationEntity entity) {
        return RecommendationResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .recommendationType(entity.getRecommendationType())
                .targetEntityType(entity.getTargetEntityType())
                .targetEntityId(entity.getTargetEntityId())
                .targetEntityName(entity.getTargetEntityName())
                .rationale(entity.getRationale())
                .status(entity.getStatus())
                .requestedById(entity.getRequestedById())
                .requestedByName(entity.getRequestedByName())
                .requestedAt(entity.getRequestedAt())
                .reviewedById(entity.getReviewedById())
                .reviewedByName(entity.getReviewedByName())
                .reviewedAt(entity.getReviewedAt())
                .reviewDecisionNotes(entity.getReviewDecisionNotes())
                .executionActorId(entity.getExecutionActorId())
                .executionTimestamp(entity.getExecutionTimestamp())
                .executionReference(entity.getExecutionReference())
                .executionOutcome(entity.getExecutionOutcome())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

