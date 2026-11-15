package com.hyrrapp.modules.support.trustsafety.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.GenerateRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecordAllegationRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RecruitmentAllegationResponse;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.UpdateAllegationStatusRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RecruitmentAllegationEntity;
import com.hyrrapp.modules.support.trustsafety.recruitment.repository.RecruitmentAllegationRepository;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RecruitmentAllegationService;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RiskIndicatorService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAllegationServiceImpl implements RecruitmentAllegationService {

    private final RecruitmentAllegationRepository allegationRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final TrustSafetySecretSanitizer secretSanitizer;
    private final SupportSecurityEvaluator securityEvaluator;

    @Lazy
    private final RiskIndicatorService riskIndicatorService;

    @Override
    @Transactional
    public RecruitmentAllegationResponse recordAllegation(Long investigationId, RecordAllegationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageAllegations()) {
            throw new AccessDeniedException("Access denied: cannot record recruitment allegation");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String sanitizedDesc = secretSanitizer.sanitize(request.getDescription());
        String sanitizedSupp = secretSanitizer.sanitize(request.getSupportingEvidenceNotes());
        String sanitizedContr = secretSanitizer.sanitize(request.getContradictingEvidenceNotes());

        RecruitmentAllegationEntity entity = RecruitmentAllegationEntity.builder()
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .allegationCategory(request.getAllegationCategory())
                .description(sanitizedDesc)
                .targetJobId(request.getTargetJobId())
                .targetCompanyId(request.getTargetCompanyId())
                .sourceReportId(request.getSourceReportId())
                .isPaymentRequested(Boolean.TRUE.equals(request.getIsPaymentRequested()))
                .reportedPaymentAmount(request.getReportedPaymentAmount())
                .reportedPaymentCurrency(request.getReportedPaymentCurrency() != null ? request.getReportedPaymentCurrency() : "USD")
                .reportedPaymentPurpose(request.getReportedPaymentPurpose())
                .allegationStatus("UNVERIFIED") // Honest system behavior: always initially unverified
                .supportingEvidenceNotes(sanitizedSupp)
                .contradictingEvidenceNotes(sanitizedContr)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        RecruitmentAllegationEntity saved = allegationRepository.save(entity);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "ALLEGATION_RECORDED",
                investigation.getStatus(),
                investigation.getStatus(),
                actorId,
                principal != null ? principal.getUsername() : "System",
                "Recorded recruitment allegation: " + request.getAllegationCategory(),
                String.format("{\"allegationId\":%d,\"isPaymentRequested\":%b}", saved.getId(), saved.getIsPaymentRequested())
        );

        // Automated Risk Indicator trigger if payment requested
        if (Boolean.TRUE.equals(saved.getIsPaymentRequested())) {
            try {
                riskIndicatorService.generateRiskIndicator(investigation.getId(), GenerateRiskIndicatorRequest.builder()
                        .indicatorType("PAYMENT_REQUEST_ALLEGED")
                        .indicatorDescription("Allegation reported applicant payment request for recruitment")
                        .plainLanguageExplanation(String.format("Allegation #%d alleges an applicant payment request of %s %s for '%s'.",
                                saved.getId(),
                                saved.getReportedPaymentAmount() != null ? saved.getReportedPaymentAmount().toString() : "unspecified",
                                saved.getReportedPaymentCurrency(),
                                saved.getReportedPaymentPurpose() != null ? saved.getReportedPaymentPurpose() : "recruitment onboarding"))
                        .severity("HIGH")
                        .originatingRecordRef("ALG-" + saved.getId())
                        .build(), principal);
            } catch (Exception ex) {
                log.warn("Could not automatically generate risk indicator for allegation: {}", ex.getMessage());
            }
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentAllegationResponse> getAllegationsByInvestigationId(Long investigationId, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        if (!securityEvaluator.canViewTrustSafetyInvestigation(investigation.getId(), investigation.getConfidentialityLevel(), investigation.getAssignedInvestigatorId())) {
            throw new AccessDeniedException("Access denied to view recruitment allegations for investigation");
        }

        return allegationRepository.findByInvestigationId(investigationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RecruitmentAllegationResponse updateAllegationStatus(Long investigationId, Long allegationId, UpdateAllegationStatusRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageAllegations()) {
            throw new AccessDeniedException("Access denied: cannot update recruitment allegation status");
        }

        RecruitmentAllegationEntity allegation = allegationRepository.findById(allegationId)
                .orElseThrow(() -> new ResourceNotFoundException("Allegation not found with id: " + allegationId));

        String fromStatus = allegation.getAllegationStatus();
        allegation.setAllegationStatus(request.getAllegationStatus());

        if (request.getSupportingEvidenceNotes() != null) {
            allegation.setSupportingEvidenceNotes(secretSanitizer.sanitize(request.getSupportingEvidenceNotes()));
        }
        if (request.getContradictingEvidenceNotes() != null) {
            allegation.setContradictingEvidenceNotes(secretSanitizer.sanitize(request.getContradictingEvidenceNotes()));
        }
        if (request.getInvestigatorConclusion() != null) {
            allegation.setInvestigatorConclusion(secretSanitizer.sanitize(request.getInvestigatorConclusion()));
        }

        allegation.setUpdatedAt(LocalDateTime.now());
        RecruitmentAllegationEntity updated = allegationRepository.save(allegation);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        auditService.recordAuditEvent(
                allegation.getInvestigationId(),
                allegation.getInvestigationReference(),
                "ALLEGATION_STATUS_UPDATED",
                fromStatus,
                updated.getAllegationStatus(),
                actorId,
                principal != null ? principal.getUsername() : "System",
                String.format("Updated allegation #%d status from %s to %s", allegation.getId(), fromStatus, updated.getAllegationStatus()),
                String.format("{\"allegationId\":%d,\"newStatus\":\"%s\"}", allegation.getId(), updated.getAllegationStatus())
        );

        return mapToResponse(updated);
    }

    private RecruitmentAllegationResponse mapToResponse(RecruitmentAllegationEntity entity) {
        return RecruitmentAllegationResponse.builder()
                .id(entity.getId())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .allegationCategory(entity.getAllegationCategory())
                .description(entity.getDescription())
                .targetJobId(entity.getTargetJobId())
                .targetCompanyId(entity.getTargetCompanyId())
                .sourceReportId(entity.getSourceReportId())
                .isPaymentRequested(entity.getIsPaymentRequested())
                .reportedPaymentAmount(entity.getReportedPaymentAmount())
                .reportedPaymentCurrency(entity.getReportedPaymentCurrency())
                .reportedPaymentPurpose(entity.getReportedPaymentPurpose())
                .allegationStatus(entity.getAllegationStatus())
                .supportingEvidenceNotes(entity.getSupportingEvidenceNotes())
                .contradictingEvidenceNotes(entity.getContradictingEvidenceNotes())
                .investigatorConclusion(entity.getInvestigatorConclusion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

