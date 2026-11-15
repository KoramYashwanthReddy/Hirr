package com.hyrrapp.modules.support.trustsafety.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.GenerateRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RiskIndicatorResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.TrustSafetyRiskIndicatorEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.repository.TrustSafetyRiskIndicatorRepository;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RiskIndicatorService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiskIndicatorServiceImpl implements RiskIndicatorService {

    private final TrustSafetyRiskIndicatorRepository indicatorRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public RiskIndicatorResponse generateRiskIndicator(Long investigationId, GenerateRiskIndicatorRequest request, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        boolean isSystemGenerated = principal == null || "SYSTEM".equalsIgnoreCase(principal.getUsername());

        TrustSafetyRiskIndicatorEntity entity = TrustSafetyRiskIndicatorEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .indicatorType(request.getIndicatorType())
                .indicatorDescription(request.getIndicatorDescription())
                .plainLanguageExplanation(request.getPlainLanguageExplanation())
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .isSystemGenerated(isSystemGenerated)
                .originatingRecordRef(request.getOriginatingRecordRef())
                .detectionTimestamp(LocalDateTime.now())
                .reviewStatus("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyRiskIndicatorEntity saved = indicatorRepository.save(entity);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "RISK_INDICATOR_GENERATED",
                null,
                "ACTIVE",
                principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM",
                principal != null ? principal.getUsername() : "Automated Detector",
                "Generated explainable risk indicator: " + request.getIndicatorType(),
                String.format("{\"indicatorId\":%d,\"indicatorType\":\"%s\"}", saved.getId(), saved.getIndicatorType())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RiskIndicatorResponse> getIndicatorsByInvestigationId(Long investigationId, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        if (!securityEvaluator.canViewTrustSafetyInvestigation(investigation.getId(), investigation.getConfidentialityLevel(), investigation.getAssignedInvestigatorId())) {
            throw new AccessDeniedException("Access denied to view risk indicators for investigation");
        }

        return indicatorRepository.findByInvestigationId(investigationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RiskIndicatorResponse reviewRiskIndicator(Long investigationId, Long indicatorId, ReviewRiskIndicatorRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canReviewRiskIndicators()) {
            throw new AccessDeniedException("Access denied: cannot review risk indicators");
        }

        TrustSafetyRiskIndicatorEntity indicator = indicatorRepository.findById(indicatorId)
                .orElseThrow(() -> new ResourceNotFoundException("Risk indicator not found with id: " + indicatorId));

        String fromStatus = indicator.getReviewStatus();
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Automated System";

        indicator.setReviewStatus(request.getReviewStatus());
        indicator.setReviewedById(actorId);
        indicator.setReviewedByName(actorName);
        indicator.setReviewedAt(LocalDateTime.now());
        indicator.setReviewerAssessment(request.getReviewerAssessment());
        indicator.setDismissalReason(request.getDismissalReason());

        TrustSafetyRiskIndicatorEntity updated = indicatorRepository.save(indicator);

        auditService.recordAuditEvent(
                indicator.getInvestigationId(),
                indicator.getInvestigationReference(),
                "RISK_INDICATOR_REVIEWED",
                fromStatus,
                updated.getReviewStatus(),
                actorId,
                actorName,
                String.format("Reviewed risk indicator #%d as %s", indicator.getId(), updated.getReviewStatus()),
                String.format("{\"indicatorId\":%d,\"newStatus\":\"%s\"}", indicator.getId(), updated.getReviewStatus())
        );

        return mapToResponse(updated);
    }

    private RiskIndicatorResponse mapToResponse(TrustSafetyRiskIndicatorEntity entity) {
        return RiskIndicatorResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .indicatorType(entity.getIndicatorType())
                .indicatorDescription(entity.getIndicatorDescription())
                .plainLanguageExplanation(entity.getPlainLanguageExplanation())
                .severity(entity.getSeverity())
                .isSystemGenerated(entity.getIsSystemGenerated())
                .originatingRecordRef(entity.getOriginatingRecordRef())
                .detectionTimestamp(entity.getDetectionTimestamp())
                .reviewStatus(entity.getReviewStatus())
                .reviewedById(entity.getReviewedById())
                .reviewedByName(entity.getReviewedByName())
                .reviewedAt(entity.getReviewedAt())
                .reviewerAssessment(entity.getReviewerAssessment())
                .dismissalReason(entity.getDismissalReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

