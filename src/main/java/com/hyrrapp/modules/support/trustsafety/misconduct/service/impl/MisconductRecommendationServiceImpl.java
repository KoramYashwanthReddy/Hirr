package com.hyrrapp.modules.support.trustsafety.misconduct.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.CreateMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.ExecuteMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.MisconductRecommendationResponse;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.ReviewMisconductRecommendationRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyMisconductRecommendationEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyMisconductReportEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.TrustSafetyMisconductRecommendationRepository;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.TrustSafetyMisconductReportRepository;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductRecommendationService;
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
public class MisconductRecommendationServiceImpl implements MisconductRecommendationService {

    private final TrustSafetyMisconductRecommendationRepository recommendationRepository;
    private final TrustSafetyMisconductReportRepository reportRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final ObjectProvider<SuperAdminJobService> jobServiceProvider;
    private final ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Override
    @Transactional
    public MisconductRecommendationResponse createRecommendation(Long reportId, CreateMisconductRecommendationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCreateMisconductRecommendation()) {
            throw new AccessDeniedException("Unauthorized to create misconduct protective recommendations");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        String actorId = String.valueOf(principal.getId());
        String actorName = principal.getUsername() != null ? principal.getUsername() : "Trust & Safety Specialist";

        TrustSafetyMisconductRecommendationEntity entity = TrustSafetyMisconductRecommendationEntity.builder()
                .reportId(report.getId())
                .reportReference(report.getReportReference())
                .investigationId(report.getInvestigationId())
                .recommendationType(request.getRecommendationType())
                .justification(request.getJustification())
                .targetType(request.getTargetType())
                .targetId(request.getTargetId())
                .status("SUBMITTED")
                .requestedById(actorId)
                .requestedByName(actorName)
                .build();

        TrustSafetyMisconductRecommendationEntity saved = recommendationRepository.save(entity);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "MISCONDUCT_RECOMMENDATION_CREATED",
                    "DRAFT",
                    "SUBMITTED",
                    actorId,
                    actorName,
                    "Proposed protective action: " + request.getRecommendationType(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for recommendation creation: {}", e.getMessage());
        }

        return mapRecommendation(saved);
    }

    @Override
    @Transactional
    public MisconductRecommendationResponse reviewRecommendation(Long recommendationId, ReviewMisconductRecommendationRequest request, UserPrincipal principal) {
        TrustSafetyMisconductRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found: " + recommendationId));

        // Enforce Separation of Duties: requester cannot self-approve
        if (!securityEvaluator.canReviewMisconductRecommendation(recommendation.getRequestedById())) {
            throw new AccessDeniedException("Separation of Duties: Caller is unauthorized or attempted self-approval of recommendation");
        }

        String actorId = String.valueOf(principal.getId());
        String actorName = principal.getUsername() != null ? principal.getUsername() : "Manager / Administrator";
        String newStatus = Boolean.TRUE.equals(request.getApproved()) ? "APPROVED" : "REJECTED";

        recommendation.setStatus(newStatus);
        recommendation.setReviewedById(actorId);
        recommendation.setReviewedByName(actorName);
        recommendation.setReviewNotes(request.getReviewNotes());
        recommendation.setReviewedAt(LocalDateTime.now());

        TrustSafetyMisconductRecommendationEntity saved = recommendationRepository.save(recommendation);

        try {
            auditService.recordAuditEvent(
                    recommendation.getInvestigationId(),
                    recommendation.getReportReference(),
                    "MISCONDUCT_RECOMMENDATION_REVIEWED",
                    "SUBMITTED",
                    newStatus,
                    actorId,
                    actorName,
                    "Recommendation " + recommendation.getRecommendationType() + " adjudicated as " + newStatus,
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for recommendation review: {}", e.getMessage());
        }

        return mapRecommendation(saved);
    }

    @Override
    @Transactional
    public MisconductRecommendationResponse executeRecommendation(Long recommendationId, ExecuteMisconductRecommendationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canExecuteMisconductProtectiveAction()) {
            throw new AccessDeniedException("Unauthorized to execute protective actions");
        }

        TrustSafetyMisconductRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found: " + recommendationId));

        if (!"APPROVED".equalsIgnoreCase(recommendation.getStatus())) {
            throw new IllegalStateException("Only APPROVED recommendations can be executed. Current status: " + recommendation.getStatus());
        }

        String actorId = String.valueOf(principal.getId());
        String actorName = principal.getUsername() != null ? principal.getUsername() : "Administrator";
        String actorEmail = principal.getEmail() != null ? principal.getEmail() : "admin@careertrack.internal";

        // Execute protective hooks if applicable
        try {
            if ("REFER_JOB_FOR_MODERATION".equalsIgnoreCase(recommendation.getRecommendationType())
                    || "RESTRICT_JOB_POSTING".equalsIgnoreCase(recommendation.getRecommendationType())) {
                SuperAdminJobService jobService = jobServiceProvider.getIfAvailable();
                if (jobService != null && "JOB_POSTING".equalsIgnoreCase(recommendation.getTargetType())) {
                    jobService.updateJobStatus(recommendation.getTargetId(), "SUSPENDED", actorEmail);
                    log.info("SuperAdminJobService hook executed: Job {} status updated to SUSPENDED", recommendation.getTargetId());
                }
            } else if ("REFER_COMPANY_FOR_VERIFICATION".equalsIgnoreCase(recommendation.getRecommendationType())) {
                SuperAdminCompanyService companyService = companyServiceProvider.getIfAvailable();
                if (companyService != null && "COMPANY".equalsIgnoreCase(recommendation.getTargetType())) {
                    companyService.updateCompanyStatus(recommendation.getTargetId(), "UNDER_REVIEW", actorEmail);
                    log.info("SuperAdminCompanyService hook executed: Company {} status updated to UNDER_REVIEW", recommendation.getTargetId());
                }
            }
        } catch (Exception e) {
            log.warn("Moderation hook execution error: {}", e.getMessage());
        }

        recommendation.setStatus("EXECUTED");
        recommendation.setExecutedById(actorId);
        recommendation.setExecutedByName(actorName);
        recommendation.setExecutionNotes(request != null ? request.getExecutionNotes() : "Action executed by authorized personnel");
        recommendation.setExecutedAt(LocalDateTime.now());

        TrustSafetyMisconductRecommendationEntity saved = recommendationRepository.save(recommendation);

        try {
            auditService.recordAuditEvent(
                    recommendation.getInvestigationId(),
                    recommendation.getReportReference(),
                    "MISCONDUCT_RECOMMENDATION_EXECUTED",
                    "APPROVED",
                    "EXECUTED",
                    actorId,
                    actorName,
                    "Executed protective action: " + recommendation.getRecommendationType(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for recommendation execution: {}", e.getMessage());
        }

        return mapRecommendation(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MisconductRecommendationResponse> getRecommendationsByReportId(Long reportId) {
        return recommendationRepository.findByReportIdOrderByCreatedAtDesc(reportId)
                .stream().map(this::mapRecommendation).collect(Collectors.toList());
    }

    private MisconductRecommendationResponse mapRecommendation(TrustSafetyMisconductRecommendationEntity rec) {
        return MisconductRecommendationResponse.builder()
                .id(rec.getId())
                .reportId(rec.getReportId())
                .reportReference(rec.getReportReference())
                .investigationId(rec.getInvestigationId())
                .recommendationType(rec.getRecommendationType())
                .justification(rec.getJustification())
                .targetType(rec.getTargetType())
                .targetId(rec.getTargetId())
                .status(rec.getStatus())
                .requestedById(rec.getRequestedById())
                .requestedByName(rec.getRequestedByName())
                .reviewedById(rec.getReviewedById())
                .reviewedByName(rec.getReviewedByName())
                .reviewNotes(rec.getReviewNotes())
                .reviewedAt(rec.getReviewedAt())
                .executedById(rec.getExecutedById())
                .executedByName(rec.getExecutedByName())
                .executionNotes(rec.getExecutionNotes())
                .executedAt(rec.getExecutedAt())
                .createdAt(rec.getCreatedAt())
                .updatedAt(rec.getUpdatedAt())
                .build();
    }
}
