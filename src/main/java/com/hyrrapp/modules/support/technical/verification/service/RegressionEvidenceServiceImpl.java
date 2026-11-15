package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.verification.dto.AddRegressionEvidenceRequest;
import com.hyrrapp.modules.support.technical.verification.dto.RegressionEvidenceResponse;
import com.hyrrapp.modules.support.technical.verification.dto.ReviewRegressionEvidenceRequest;
import com.hyrrapp.modules.support.technical.verification.entity.SupportRegressionEvidenceEntity;
import com.hyrrapp.modules.support.technical.verification.entity.SupportTechnicalResolutionEntity;
import com.hyrrapp.modules.support.technical.verification.repository.SupportRegressionEvidenceRepository;
import com.hyrrapp.modules.support.technical.verification.repository.SupportTechnicalResolutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegressionEvidenceServiceImpl implements RegressionEvidenceService {

    private final SupportRegressionEvidenceRepository evidenceRepository;
    private final SupportTechnicalResolutionRepository resolutionRepository;
    private final TechnicalResolutionService resolutionService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public RegressionEvidenceResponse addEvidence(Long resolutionId, AddRegressionEvidenceRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        long count = evidenceRepository.count() + 1;
        String evidenceRef = String.format(Locale.ROOT, "REVID-%d-%04d", Year.now().getValue(), count);

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Technical Agent";

        SupportRegressionEvidenceEntity evidence = SupportRegressionEvidenceEntity.builder()
                .evidenceReference(evidenceRef)
                .resolutionId(resolution.getId())
                .planId(request.getPlanId())
                .criterionId(request.getCriterionId())
                .evidenceId(request.getEvidenceId())
                .evidenceCategory(request.getEvidenceCategory() != null ? request.getEvidenceCategory() : "FUNCTIONAL_TEST_LOG")
                .title(secretSanitizer.sanitize(request.getTitle()))
                .description(secretSanitizer.sanitize(request.getDescription()))
                .evidenceSource(request.getEvidenceSource() != null ? request.getEvidenceSource() : "AUTOMATED_CI")
                .testOrBuildReference(secretSanitizer.sanitize(request.getTestOrBuildReference()))
                .appVersion(request.getAppVersion() != null ? request.getAppVersion() : resolution.getFixVersion())
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "STAGING")
                .testOutcome(request.getTestOutcome() != null ? request.getTestOutcome() : "PASSED")
                .payloadOrUrl(secretSanitizer.sanitize(request.getPayloadOrUrl()))
                .reviewStatus("PENDING_REVIEW")
                .submittedById(actorId)
                .submittedByName(actorName)
                .build();

        SupportRegressionEvidenceEntity saved = evidenceRepository.save(evidence);

        resolutionService.logEvent(resolution.getId(), "REGRESSION_EVIDENCE_ATTACHED", null, "PENDING_REVIEW",
                "Attached regression evidence: " + saved.getEvidenceReference() + " (" + saved.getEvidenceCategory() + ")", principal);

        return toResponse(saved);
    }

    @Override
    @Transactional
    public RegressionEvidenceResponse reviewEvidence(Long resolutionId, String evidenceReference, ReviewRegressionEvidenceRequest request, UserPrincipal principal) {
        SupportRegressionEvidenceEntity evidence = evidenceRepository.findByEvidenceReference(evidenceReference)
                .orElseThrow(() -> new IllegalArgumentException("Evidence not found with reference: " + evidenceReference));

        if (!evidence.getResolutionId().equals(resolutionId)) {
            throw new IllegalArgumentException("Evidence " + evidenceReference + " does not belong to resolution " + resolutionId);
        }

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Reviewer";

        String reviewStatus = request.getReviewStatus().trim().toUpperCase(Locale.ROOT);
        String oldStatus = evidence.getReviewStatus();

        evidence.setReviewStatus(reviewStatus);
        evidence.setReviewNotes(secretSanitizer.sanitize(request.getReviewNotes()));
        evidence.setReviewedById(actorId);
        evidence.setReviewedByName(actorName);
        evidence.setReviewedAt(LocalDateTime.now());

        SupportRegressionEvidenceEntity saved = evidenceRepository.save(evidence);

        resolutionService.logEvent(resolutionId, "REGRESSION_EVIDENCE_REVIEWED", oldStatus, reviewStatus,
                "Reviewed evidence " + evidenceReference + ": " + reviewStatus, principal);

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegressionEvidenceResponse> getEvidenceForResolution(Long resolutionId) {
        return evidenceRepository.findByResolutionIdOrderByCreatedAtDesc(resolutionId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private RegressionEvidenceResponse toResponse(SupportRegressionEvidenceEntity e) {
        return RegressionEvidenceResponse.builder()
                .id(e.getId())
                .evidenceReference(e.getEvidenceReference())
                .resolutionId(e.getResolutionId())
                .planId(e.getPlanId())
                .criterionId(e.getCriterionId())
                .evidenceId(e.getEvidenceId())
                .evidenceCategory(e.getEvidenceCategory())
                .title(e.getTitle())
                .description(e.getDescription())
                .evidenceSource(e.getEvidenceSource())
                .testOrBuildReference(e.getTestOrBuildReference())
                .appVersion(e.getAppVersion())
                .environment(e.getEnvironment())
                .testOutcome(e.getTestOutcome())
                .payloadOrUrl(e.getPayloadOrUrl())
                .reviewStatus(e.getReviewStatus())
                .reviewNotes(e.getReviewNotes())
                .reviewedById(e.getReviewedById())
                .reviewedByName(e.getReviewedByName())
                .reviewedAt(e.getReviewedAt())
                .submittedById(e.getSubmittedById())
                .submittedByName(e.getSubmittedByName())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

