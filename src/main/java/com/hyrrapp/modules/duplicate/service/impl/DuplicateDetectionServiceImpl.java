package com.hyrrapp.modules.duplicate.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.dto.*;
import com.hyrrapp.modules.duplicate.entity.DuplicateFindingEntity;
import com.hyrrapp.modules.duplicate.entity.DuplicateMatchEntity;
import com.hyrrapp.modules.duplicate.entity.ResumeContentFingerprintEntity;
import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateDetectionStatus;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.duplicate.repository.DuplicateFindingRepository;
import com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository;
import com.hyrrapp.modules.duplicate.repository.ResumeContentFingerprintRepository;
import com.hyrrapp.modules.duplicate.service.DuplicateDetectionService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralRiskAssessmentService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeFingerprintService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DuplicateDetectionServiceImpl implements DuplicateDetectionService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ResumeExtractionResultRepository extractionResultRepository;
    private final ResumeFingerprintService fingerprintService;

    private final DuplicateDetectionCaseRepository caseRepository;
    private final DuplicateMatchRepository matchRepository;
    private final DuplicateFindingRepository findingRepository;
    private final ResumeContentFingerprintRepository fingerprintRepository;

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralRiskAssessmentService riskAssessmentService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;

    private static final String ALGORITHM_VERSION = "v1.0.0";
    private static final String NORMALIZATION_VERSION = "v1.0.0";

    // =========================================================================
    // 1. CANDIDATE DUPLICATE EVALUATION
    // =========================================================================

    @Override
    @Transactional
    public DuplicateDetectionSummaryDto evaluateCandidateDuplicates(
            UserPrincipal principal, Long candidateId, Long companyId, String correlationId) {

        if (candidateId == null) {
            throw new BadRequestException("Candidate ID cannot be null");
        }

        User sourceCandidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate #" + candidateId + " not found"));

        validateCandidateAccess(principal, sourceCandidate, companyId);

        String ref = UUID.randomUUID().toString();
        List<DuplicateMatchEntity> matches = new ArrayList<>();
        List<DuplicateFindingEntity> findings = new ArrayList<>();

        UserProfile sourceProfile = userProfileRepository.findByUserId(candidateId).orElse(null);
        String sourceEmail = normalizeEmail(sourceCandidate.getEmail());
        String sourcePhone = normalizePhone(sourceCandidate.getPhone() != null ? sourceCandidate.getPhone() :
                (sourceProfile != null ? sourceProfile.getPhone() : null));

        // Evaluate across eligible candidates
        List<User> candidatePool = userRepository.findAll();
        for (User targetUser : candidatePool) {
            if (targetUser.getId().equals(candidateId) || targetUser.isDeleted()) {
                continue;
            }

            UserProfile targetProfile = userProfileRepository.findByUserId(targetUser.getId()).orElse(null);
            String targetEmail = normalizeEmail(targetUser.getEmail());
            String targetPhone = normalizePhone(targetUser.getPhone() != null ? targetUser.getPhone() :
                    (targetProfile != null ? targetProfile.getPhone() : null));

            boolean matched = false;
            DuplicateMatchCategory category = null;
            DuplicateConfidence confidence = DuplicateConfidence.NO_MATCH;
            double score = 0.0;
            List<String> signals = new ArrayList<>();
            String rationale = "";

            // Signal 1: Exact Verified Email Match
            if (sourceEmail != null && sourceEmail.equalsIgnoreCase(targetEmail)) {
                matched = true;
                category = DuplicateMatchCategory.EXACT_ACCOUNT_MATCH;
                confidence = DuplicateConfidence.HIGH_CONFIDENCE;
                score = 0.95;
                signals.add("EXACT_EMAIL_MATCH");
                rationale = "Target candidate shares identical normalized primary email address.";
            }
            // Signal 2: Verified Phone Match (if 2FA or verified attribute)
            else if (sourcePhone != null && !sourcePhone.isBlank() && sourcePhone.equals(targetPhone)) {
                matched = true;
                category = DuplicateMatchCategory.VERIFIED_CONTACT_MATCH;
                confidence = (Boolean.TRUE.equals(sourceCandidate.getTwoFactorEnabled()) && Boolean.TRUE.equals(targetUser.getTwoFactorEnabled()))
                        ? DuplicateConfidence.HIGH_CONFIDENCE : DuplicateConfidence.MEDIUM_CONFIDENCE;
                score = (confidence == DuplicateConfidence.HIGH_CONFIDENCE) ? 0.85 : 0.65;
                signals.add("PHONE_ATTRIBUTE_MATCH");
                rationale = "Target candidate shares matching phone number contact attribute.";
            }
            // Signal 3: Secondary Name & Profile Similarity Match
            else if (sourceProfile != null && targetProfile != null) {
                String srcName = normalizeName(sourceCandidate.getFirstName(), sourceCandidate.getLastName());
                String tgtName = normalizeName(targetUser.getFirstName(), targetUser.getLastName());

                if (!srcName.isBlank() && srcName.equalsIgnoreCase(tgtName)) {
                    boolean sameLocation = isSameLocation(sourceProfile, targetProfile);
                    matched = true;
                    category = DuplicateMatchCategory.UNVERIFIED_PROFILE_OVERLAP;
                    confidence = sameLocation ? DuplicateConfidence.MEDIUM_CONFIDENCE : DuplicateConfidence.LOW_CONFIDENCE;
                    score = sameLocation ? 0.50 : 0.35;
                    signals.add("NAME_HEURISTIC_OVERLAP");
                    if (sameLocation) signals.add("LOCATION_HEURISTIC_OVERLAP");
                    rationale = "Target candidate shares matching full name" + (sameLocation ? " and geographic region." : ".");
                }
            }

            if (matched) {
                DuplicateMatchEntity matchEntity = DuplicateMatchEntity.builder()
                        .companyId(companyId)
                        .sourceRecordType(DuplicateSubjectType.CANDIDATE)
                        .sourceRecordId(candidateId)
                        .matchedRecordType(DuplicateSubjectType.CANDIDATE)
                        .matchedRecordId(targetUser.getId())
                        .matchCategory(category)
                        .confidenceLevel(confidence)
                        .confidenceScore(score)
                        .evidenceSummary(rationale)
                        .matchedSignals(String.join(",", signals))
                        .matchStatus(confidence == DuplicateConfidence.HIGH_CONFIDENCE ?
                                DuplicateReviewStatus.POTENTIAL_DUPLICATE : DuplicateReviewStatus.REVIEW_REQUIRED)
                        .build();

                matches.add(matchEntity);

                // Add corresponding finding
                findings.add(DuplicateFindingEntity.builder()
                        .reasonCode(category.name())
                        .evidenceCategory("IDENTITY_ATTRIBUTE")
                        .evidenceReference("CandidateId:" + targetUser.getId())
                        .matchingMethod(category == DuplicateMatchCategory.EXACT_ACCOUNT_MATCH ? "EXACT_HASH" : "NORMALIZED_HEURISTIC")
                        .explanation(rationale + " Evaluated against candidate record #" + targetUser.getId() + ".")
                        .confidenceContribution(score)
                        .algorithmVersion(ALGORITHM_VERSION)
                        .detectionTimestamp(LocalDateTime.now())
                        .build());
            }
        }

        // Determine overall classification
        DuplicateReviewStatus overallStatus = DuplicateReviewStatus.NOT_DUPLICATE;
        DuplicateConfidence overallConfidence = DuplicateConfidence.NO_MATCH;
        double maxScore = 0.0;
        DuplicateMatchCategory primaryCategory = null;

        if (!matches.isEmpty()) {
            overallStatus = DuplicateReviewStatus.POTENTIAL_DUPLICATE;
            for (DuplicateMatchEntity m : matches) {
                if (m.getConfidenceScore() > maxScore) {
                    maxScore = m.getConfidenceScore();
                    overallConfidence = m.getConfidenceLevel();
                    primaryCategory = m.getMatchCategory();
                }
            }
        }

        String summaryText = matches.isEmpty()
                ? "No duplicate candidate records detected across eligible database profiles."
                : "Identified " + matches.size() + " potential duplicate candidate match(es) requiring review.";

        // Persist Case
        DuplicateDetectionCaseEntity caseEntity = DuplicateDetectionCaseEntity.builder()
                .companyId(companyId)
                .detectionReference(ref)
                .subjectType(DuplicateSubjectType.CANDIDATE.name())
                .subjectId(candidateId)
                .sourceCandidate(sourceCandidate)
                .targetCandidate(!matches.isEmpty() ? userRepository.findById(matches.get(0).getMatchedRecordId()).orElse(null) : null)
                .category(primaryCategory != null ? mapToDuplicateCategory(primaryCategory) : DuplicateCategory.POTENTIAL_CANDIDATE)
                .confidenceLevel(mapToConfidenceLevel(overallConfidence))
                .confidenceScore(maxScore)
                .matchRationale(summaryText)
                .evidenceSummary("Matched candidates count: " + matches.size())
                .detectionStatus(DuplicateDetectionStatus.COMPLETED.name())
                .overallClassification(overallStatus.name())
                .algorithmVersion(ALGORITHM_VERSION)
                .normalizationVersion(NORMALIZATION_VERSION)
                .correlationId(correlationId)
                .totalMatchesCount(matches.size())
                .totalFindingsCount(findings.size())
                .summaryOutcome(summaryText)
                .reviewStatus(overallStatus)
                .reconciliationStatus(ReconciliationStatus.NOT_RECONCILED)
                .build();

        DuplicateDetectionCaseEntity savedCase = caseRepository.save(caseEntity);

        // Persist matches and findings linked to case
        for (DuplicateMatchEntity m : matches) {
            m.setCaseId(savedCase.getId());
            DuplicateMatchEntity savedMatch = matchRepository.save(m);
            for (DuplicateFindingEntity f : findings) {
                if (f.getEvidenceReference().contains("CandidateId:" + m.getMatchedRecordId())) {
                    f.setCaseId(savedCase.getId());
                    f.setMatchId(savedMatch.getId());
                    findingRepository.save(f);
                }
            }
        }

        return DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.CANDIDATE)
                .subjectId(candidateId)
                .hasDuplicates(!matches.isEmpty())
                .primaryMatchCategory(primaryCategory)
                .confidenceLevel(overallConfidence)
                .confidenceScore(maxScore)
                .overallClassification(overallStatus)
                .summary(summaryText)
                .totalMatches(matches.size())
                .totalFindings(findings.size())
                .evaluationTimestamp(savedCase.getCreatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DuplicateDetectionCaseDto> getCandidateDuplicateResults(
            UserPrincipal principal, Long candidateId, Pageable pageable) {

        if (candidateId == null) {
            throw new BadRequestException("Candidate ID cannot be null");
        }

        User candidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate #" + candidateId + " not found"));

        validateCandidateAccess(principal, candidate, null);

        Page<DuplicateDetectionCaseEntity> page = caseRepository.findBySourceCandidateId(candidateId, pageable);
        List<DuplicateDetectionCaseDto> dtos = page.getContent().stream()
                .map(this::mapToCaseDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 2. APPLICATION DUPLICATE EVALUATION
    // =========================================================================

    @Override
    @Transactional
    public DuplicateDetectionSummaryDto evaluateApplicationDuplicates(
            UserPrincipal principal, ApplicationDuplicateCheckRequest request) {

        if (request == null || request.getCandidateId() == null || request.getJobId() == null) {
            throw new BadRequestException("Candidate ID and Job ID must not be null");
        }

        User candidate = userRepository.findById(request.getCandidateId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate #" + request.getCandidateId() + " not found"));

        // Check for existing applications by the same candidate for the same job
        List<JobApplication> existingApps = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(
                request.getJobId(), request.getCandidateId());

        Long companyId = request.getCompanyId();
        if (companyId == null && !existingApps.isEmpty() && existingApps.get(0).getCompanyId() != null) {
            companyId = existingApps.get(0).getCompanyId();
        }

        validateCandidateAccess(principal, candidate, companyId);

        String ref = UUID.randomUUID().toString();
        List<DuplicateMatchEntity> matches = new ArrayList<>();
        List<DuplicateFindingEntity> findings = new ArrayList<>();

        boolean hasActiveApplication = false;
        JobApplication activeApp = null;

        for (JobApplication app : existingApps) {
            if (app.getStatus() != null && app.getStatus().isActive()) {
                hasActiveApplication = true;
                activeApp = app;
                break;
            }
        }

        if (hasActiveApplication && activeApp != null) {
            DuplicateMatchEntity match = DuplicateMatchEntity.builder()
                    .companyId(companyId)
                    .sourceRecordType(DuplicateSubjectType.JOB_APPLICATION)
                    .sourceRecordId(request.getJobId())
                    .matchedRecordType(DuplicateSubjectType.JOB_APPLICATION)
                    .matchedRecordId(activeApp.getId())
                    .matchCategory(DuplicateMatchCategory.ACTIVE_APPLICATION_DUPLICATE)
                    .confidenceLevel(DuplicateConfidence.HIGH_CONFIDENCE)
                    .confidenceScore(0.95)
                    .evidenceSummary("Active application #" + activeApp.getId() + " already exists in state " + activeApp.getStatus())
                    .matchedSignals("ACTIVE_STATUS_COLLISION,SAME_CANDIDATE_SAME_JOB")
                    .matchStatus(DuplicateReviewStatus.CONFIRMED_DUPLICATE)
                    .build();

            matches.add(match);

            findings.add(DuplicateFindingEntity.builder()
                    .reasonCode("ACTIVE_APPLICATION_DUPLICATE")
                    .evidenceCategory("APPLICATION_LIFECYCLE")
                    .evidenceReference("JobApplicationId:" + activeApp.getId())
                    .matchingMethod("EXACT_KEY_MATCH")
                    .explanation("Candidate #" + request.getCandidateId() + " already has active application #" +
                            activeApp.getId() + " for job #" + request.getJobId() + " in status " + activeApp.getStatus() +
                            ". Concurrent submissions are prevented.")
                    .confidenceContribution(0.95)
                    .algorithmVersion(ALGORITHM_VERSION)
                    .detectionTimestamp(LocalDateTime.now())
                    .build());
        } else if (!existingApps.isEmpty()) {
            // Historical application exists, but in terminal state (withdrawn or rejected) -> Permitted reapplication
            JobApplication pastApp = existingApps.get(0);
            findings.add(DuplicateFindingEntity.builder()
                    .reasonCode("PERMITTED_REAPPLICATION_CYCLE")
                    .evidenceCategory("APPLICATION_LIFECYCLE")
                    .evidenceReference("JobApplicationId:" + pastApp.getId())
                    .matchingMethod("LIFECYCLE_EVALUATION")
                    .explanation("Prior application #" + pastApp.getId() + " is in terminal status " + pastApp.getStatus() +
                            ". Reapplication permitted according to recruitment lifecycle policy.")
                    .confidenceContribution(0.0)
                    .algorithmVersion(ALGORITHM_VERSION)
                    .detectionTimestamp(LocalDateTime.now())
                    .build());
        }

        DuplicateReviewStatus overallStatus = hasActiveApplication
                ? DuplicateReviewStatus.CONFIRMED_DUPLICATE
                : DuplicateReviewStatus.NOT_DUPLICATE;

        String summaryText = hasActiveApplication
                ? "Duplicate submission prevented: Candidate has an existing active application (#" + activeApp.getId() + ") for this job."
                : "Application permitted: No active concurrent application detected for candidate #" + request.getCandidateId() + " on job #" + request.getJobId() + ".";

        // Persist detection case
        DuplicateDetectionCaseEntity caseEntity = DuplicateDetectionCaseEntity.builder()
                .companyId(companyId)
                .detectionReference(ref)
                .subjectType(DuplicateSubjectType.JOB_APPLICATION.name())
                .subjectId(request.getJobId())
                .sourceCandidate(candidate)
                .category(DuplicateCategory.ACTIVE_APPLICATION)
                .confidenceLevel(hasActiveApplication ? DuplicateConfidenceLevel.EXACT_MATCH : DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE)
                .confidenceScore(hasActiveApplication ? 0.95 : 0.0)
                .matchRationale(summaryText)
                .evidenceSummary("Existing applications for job: " + existingApps.size())
                .detectionStatus(DuplicateDetectionStatus.COMPLETED.name())
                .overallClassification(overallStatus.name())
                .algorithmVersion(ALGORITHM_VERSION)
                .normalizationVersion(NORMALIZATION_VERSION)
                .correlationId(request.getCorrelationId())
                .totalMatchesCount(matches.size())
                .totalFindingsCount(findings.size())
                .summaryOutcome(summaryText)
                .reviewStatus(overallStatus)
                .reconciliationStatus(ReconciliationStatus.NOT_RECONCILED)
                .build();

        DuplicateDetectionCaseEntity savedCase = caseRepository.save(caseEntity);

        for (DuplicateMatchEntity m : matches) {
            m.setCaseId(savedCase.getId());
            DuplicateMatchEntity savedMatch = matchRepository.save(m);
            for (DuplicateFindingEntity f : findings) {
                if (f.getReasonCode().equals("ACTIVE_APPLICATION_DUPLICATE")) {
                    f.setCaseId(savedCase.getId());
                    f.setMatchId(savedMatch.getId());
                    findingRepository.save(f);
                }
            }
        }

        // Save informational findings
        for (DuplicateFindingEntity f : findings) {
            if (f.getCaseId() == null) {
                f.setCaseId(savedCase.getId());
                findingRepository.save(f);
            }
        }

        return DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.JOB_APPLICATION)
                .subjectId(request.getJobId())
                .hasDuplicates(hasActiveApplication)
                .primaryMatchCategory(hasActiveApplication ? DuplicateMatchCategory.ACTIVE_APPLICATION_DUPLICATE : null)
                .confidenceLevel(hasActiveApplication ? DuplicateConfidence.HIGH_CONFIDENCE : DuplicateConfidence.NO_MATCH)
                .confidenceScore(hasActiveApplication ? 0.95 : 0.0)
                .overallClassification(overallStatus)
                .summary(summaryText)
                .totalMatches(matches.size())
                .totalFindings(findings.size())
                .evaluationTimestamp(savedCase.getCreatedAt())
                .build();
    }

    // =========================================================================
    // 3. RESUME FINGERPRINTING & SIMILARITY EVALUATION
    // =========================================================================

    @Override
    @Transactional
    public DuplicateDetectionSummaryDto evaluateResumeDuplicates(
            UserPrincipal principal, Long resumeId, Long companyId, String correlationId) {

        if (resumeId == null) {
            throw new BadRequestException("Resume document ID cannot be null");
        }

        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume Document #" + resumeId + " not found"));

        User candidate = userRepository.findById(doc.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate owner for resume #" + resumeId + " not found"));

        validateCandidateAccess(principal, candidate, companyId);

        String ref = UUID.randomUUID().toString();
        List<DuplicateMatchEntity> matches = new ArrayList<>();
        List<DuplicateFindingEntity> findings = new ArrayList<>();

        // Resolve or create ResumeContentFingerprintEntity
        ResumeContentFingerprintEntity fingerprint = fingerprintRepository.findByDocumentId(resumeId)
                .orElseGet(() -> {
                    String binSha = doc.getFileChecksum() != null ? doc.getFileChecksum() :
                            fingerprintService.generateBinaryChecksum(doc.getOriginalFilename().getBytes());

                    ResumeExtractionResultEntity extraction = extractionResultRepository.findByDocumentId(resumeId).orElse(null);
                    String normText = extraction != null && extraction.getNormalizedText() != null
                            ? extraction.getNormalizedText() : doc.getOriginalFilename();
                    String normSha = fingerprintService.generateTextNormalizedHash(normText);
                    int tokenCount = normText.split("\\s+").length;

                    ResumeContentFingerprintEntity fp = ResumeContentFingerprintEntity.builder()
                            .documentId(resumeId)
                            .candidateId(doc.getUserId())
                            .companyId(companyId)
                            .binarySha256(binSha)
                            .normalizedTextSha256(normSha)
                            .tokenCount(tokenCount)
                            .normalizationVersion(NORMALIZATION_VERSION)
                            .build();

                    return fingerprintRepository.save(fp);
                });

        // 1. Exact normalized text fingerprint collision check
        List<ResumeContentFingerprintEntity> collisions =
                fingerprintRepository.findByNormalizedTextSha256AndCandidateIdNot(
                        fingerprint.getNormalizedTextSha256(), doc.getUserId());

        for (ResumeContentFingerprintEntity otherFp : collisions) {
            DuplicateMatchEntity match = DuplicateMatchEntity.builder()
                    .companyId(companyId)
                    .sourceRecordType(DuplicateSubjectType.RESUME)
                    .sourceRecordId(resumeId)
                    .matchedRecordType(DuplicateSubjectType.RESUME)
                    .matchedRecordId(otherFp.getDocumentId())
                    .matchCategory(DuplicateMatchCategory.EXACT_RESUME_FINGERPRINT)
                    .confidenceLevel(DuplicateConfidence.HIGH_CONFIDENCE)
                    .confidenceScore(0.85)
                    .evidenceSummary("Identical normalized resume text fingerprint detected with candidate #" + otherFp.getCandidateId())
                    .matchedSignals("EXACT_NORMALIZED_TEXT_SHA256")
                    .matchStatus(DuplicateReviewStatus.POTENTIAL_DUPLICATE)
                    .build();

            matches.add(match);

            findings.add(DuplicateFindingEntity.builder()
                    .reasonCode("EXACT_RESUME_FINGERPRINT")
                    .evidenceCategory("CONTENT_SIMILARITY")
                    .evidenceReference("ResumeDocumentId:" + otherFp.getDocumentId())
                    .matchingMethod("DETERMINISTIC_SHA256_HASH")
                    .explanation("Identical normalized text fingerprint detected against resume #" + otherFp.getDocumentId() +
                            " (Candidate #" + otherFp.getCandidateId() + "). Note: Shared boilerplate or templates do not prove fraudulent identity.")
                    .confidenceContribution(0.85)
                    .algorithmVersion(ALGORITHM_VERSION)
                    .detectionTimestamp(LocalDateTime.now())
                    .build());
        }

        // 2. High Similarity Check (via Jaccard similarity of extracted text if not exact collision)
        if (collisions.isEmpty()) {
            ResumeExtractionResultEntity sourceExtraction = extractionResultRepository.findByDocumentId(resumeId).orElse(null);
            if (sourceExtraction != null && sourceExtraction.getNormalizedText() != null) {
                String srcText = sourceExtraction.getNormalizedText();
                List<ResumeContentFingerprintEntity> allOthers = fingerprintRepository.findAll().stream()
                        .filter(fp -> !fp.getCandidateId().equals(doc.getUserId()) && !fp.getDocumentId().equals(resumeId))
                        .limit(20)
                        .toList();

                for (ResumeContentFingerprintEntity otherFp : allOthers) {
                    ResumeExtractionResultEntity targetExtraction = extractionResultRepository.findByDocumentId(otherFp.getDocumentId()).orElse(null);
                    if (targetExtraction != null && targetExtraction.getNormalizedText() != null) {
                        double similarity = fingerprintService.calculateTextSimilarity(srcText, targetExtraction.getNormalizedText());
                        if (similarity >= 0.80) {
                            DuplicateMatchEntity simMatch = DuplicateMatchEntity.builder()
                                    .companyId(companyId)
                                    .sourceRecordType(DuplicateSubjectType.RESUME)
                                    .sourceRecordId(resumeId)
                                    .matchedRecordType(DuplicateSubjectType.RESUME)
                                    .matchedRecordId(otherFp.getDocumentId())
                                    .matchCategory(DuplicateMatchCategory.HIGH_RESUME_SIMILARITY)
                                    .confidenceLevel(DuplicateConfidence.MEDIUM_CONFIDENCE)
                                    .confidenceScore(Math.round(similarity * 100.0) / 100.0)
                                    .evidenceSummary(String.format("High resume content similarity (%.1f%%) with candidate #%d", similarity * 100, otherFp.getCandidateId()))
                                    .matchedSignals("JACCARD_TOKEN_SIMILARITY_OVER_THRESHOLD")
                                    .matchStatus(DuplicateReviewStatus.REVIEW_REQUIRED)
                                    .build();

                            matches.add(simMatch);

                            findings.add(DuplicateFindingEntity.builder()
                                    .reasonCode("HIGH_RESUME_SIMILARITY")
                                    .evidenceCategory("CONTENT_SIMILARITY")
                                    .evidenceReference("ResumeDocumentId:" + otherFp.getDocumentId())
                                    .matchingMethod("TOKEN_SET_JACCARD")
                                    .explanation(String.format("Resume exhibits %.1f%% content similarity with resume #%d. Human review recommended to assess context.",
                                            similarity * 100, otherFp.getDocumentId()))
                                    .confidenceContribution(similarity)
                                    .algorithmVersion(ALGORITHM_VERSION)
                                    .detectionTimestamp(LocalDateTime.now())
                                    .build());
                        }
                    }
                }
            }
        }

        DuplicateReviewStatus overallStatus = matches.isEmpty()
                ? DuplicateReviewStatus.NOT_DUPLICATE
                : DuplicateReviewStatus.POTENTIAL_DUPLICATE;

        DuplicateConfidence overallConfidence = matches.isEmpty()
                ? DuplicateConfidence.NO_MATCH
                : matches.get(0).getConfidenceLevel();

        double maxScore = matches.stream().mapToDouble(DuplicateMatchEntity::getConfidenceScore).max().orElse(0.0);
        DuplicateMatchCategory primaryCategory = matches.isEmpty() ? null : matches.get(0).getMatchCategory();

        String summaryText = matches.isEmpty()
                ? "No duplicate resume fingerprint or high content similarity detected."
                : "Detected " + matches.size() + " resume content similarity match(es).";

        DuplicateDetectionCaseEntity caseEntity = DuplicateDetectionCaseEntity.builder()
                .companyId(companyId)
                .detectionReference(ref)
                .subjectType(DuplicateSubjectType.RESUME.name())
                .subjectId(resumeId)
                .sourceCandidate(candidate)
                .sourceDocument(doc)
                .category(DuplicateCategory.NORMALIZED_CONTENT)
                .confidenceLevel(mapToConfidenceLevel(overallConfidence))
                .confidenceScore(maxScore)
                .matchRationale(summaryText)
                .evidenceSummary("Resume comparisons evaluated: " + (collisions.size() + matches.size()))
                .detectionStatus(DuplicateDetectionStatus.COMPLETED.name())
                .overallClassification(overallStatus.name())
                .algorithmVersion(ALGORITHM_VERSION)
                .normalizationVersion(NORMALIZATION_VERSION)
                .correlationId(correlationId)
                .totalMatchesCount(matches.size())
                .totalFindingsCount(findings.size())
                .summaryOutcome(summaryText)
                .reviewStatus(overallStatus)
                .reconciliationStatus(ReconciliationStatus.NOT_RECONCILED)
                .build();

        DuplicateDetectionCaseEntity savedCase = caseRepository.save(caseEntity);

        for (DuplicateMatchEntity m : matches) {
            m.setCaseId(savedCase.getId());
            DuplicateMatchEntity savedMatch = matchRepository.save(m);
            for (DuplicateFindingEntity f : findings) {
                if (f.getEvidenceReference().contains("ResumeDocumentId:" + m.getMatchedRecordId())) {
                    f.setCaseId(savedCase.getId());
                    f.setMatchId(savedMatch.getId());
                    findingRepository.save(f);
                }
            }
        }

        return DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.RESUME)
                .subjectId(resumeId)
                .hasDuplicates(!matches.isEmpty())
                .primaryMatchCategory(primaryCategory)
                .confidenceLevel(overallConfidence)
                .confidenceScore(maxScore)
                .overallClassification(overallStatus)
                .summary(summaryText)
                .totalMatches(matches.size())
                .totalFindings(findings.size())
                .evaluationTimestamp(savedCase.getCreatedAt())
                .build();
    }

    // =========================================================================
    // 4. FINDING DETAILS & OVERVIEW
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public DuplicateFindingDto getDuplicateFindingDetails(UserPrincipal principal, Long findingId) {
        if (findingId == null) {
            throw new BadRequestException("Finding ID cannot be null");
        }

        DuplicateFindingEntity finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate Finding #" + findingId + " not found"));

        DuplicateDetectionCaseEntity detectionCase = caseRepository.findById(finding.getCaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated Detection Case #" + finding.getCaseId() + " not found"));

        validateCaseAccess(principal, detectionCase);

        return DuplicateFindingDto.builder()
                .id(finding.getId())
                .caseId(finding.getCaseId())
                .matchId(finding.getMatchId())
                .reasonCode(finding.getReasonCode())
                .evidenceCategory(finding.getEvidenceCategory())
                .evidenceReference(finding.getEvidenceReference())
                .matchingMethod(finding.getMatchingMethod())
                .explanation(finding.getExplanation())
                .confidenceContribution(finding.getConfidenceContribution())
                .algorithmVersion(finding.getAlgorithmVersion())
                .detectionTimestamp(finding.getDetectionTimestamp())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyDuplicateOverviewDto getCompanyDuplicateOverview(
            UserPrincipal principal, Long companyId, DuplicateReviewStatus status, DuplicateMatchCategory category, Pageable pageable) {

        if (companyId == null) {
            throw new BadRequestException("Company ID cannot be null");
        }

        validateCompanyAccess(principal, companyId);

        Page<DuplicateMatchEntity> matchPage = matchRepository.searchMatches(companyId, status, category, pageable);

        long totalCases = caseRepository.countByCompanyId(companyId);
        long pendingReview = caseRepository.countByCompanyIdAndReviewStatus(companyId, DuplicateReviewStatus.PENDING_REVIEW);
        long confirmed = caseRepository.countByCompanyIdAndReviewStatus(companyId, DuplicateReviewStatus.CONFIRMED_DUPLICATE);
        long resolved = caseRepository.countByCompanyIdAndReviewStatus(companyId, DuplicateReviewStatus.RESOLVED_NOT_DUPLICATE);

        long activeApps = matchRepository.countByCompanyIdAndMatchCategory(companyId, DuplicateMatchCategory.ACTIVE_APPLICATION_DUPLICATE);
        long resumeCollisions = matchRepository.countByCompanyIdAndMatchCategory(companyId, DuplicateMatchCategory.EXACT_RESUME_FINGERPRINT);
        long candidateMatches = matchRepository.countByCompanyIdAndMatchCategory(companyId, DuplicateMatchCategory.EXACT_ACCOUNT_MATCH);

        Page<DuplicateDetectionCaseEntity> recentCases = caseRepository.findByCompanyId(companyId, pageable);
        List<DuplicateDetectionCaseDto> caseDtos = recentCases.getContent().stream()
                .map(this::mapToCaseDto)
                .collect(Collectors.toList());

        return CompanyDuplicateOverviewDto.builder()
                .companyId(companyId)
                .totalCases(totalCases)
                .pendingReviewCases(pendingReview)
                .confirmedDuplicateCases(confirmed)
                .resolvedCases(resolved)
                .activeApplicationDuplicates(activeApps)
                .resumeCollisions(resumeCollisions)
                .candidateProfileMatches(candidateMatches)
                .recentCases(caseDtos)
                .build();
    }

    // =========================================================================
    // 5. REFERRAL INTEGRATION
    // =========================================================================

    @Override
    @Transactional
    public DuplicateDetectionSummaryDto evaluateReferralDuplicateSignals(Long referralId, Long companyId) {
        if (referralId == null) {
            throw new BadRequestException("Referral ID cannot be null");
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral Submission #" + referralId + " not found"));

        Long candidateUserId = submission.getCandidateUserId();
        if (candidateUserId == null && submission.getCandidateEmail() != null) {
            userRepository.findByEmail(submission.getCandidateEmail())
                    .ifPresent(u -> submission.setCandidateUserId(u.getId()));
            candidateUserId = submission.getCandidateUserId();
        }

        boolean hasAnyDuplicate = false;
        DuplicateConfidence overallConf = DuplicateConfidence.NO_MATCH;
        DuplicateMatchCategory primaryCategory = null;
        double maxScore = 0.0;
        int totalMatches = 0;
        int totalFindings = 0;

        if (candidateUserId != null) {
            // Evaluate Candidate duplicates
            DuplicateDetectionSummaryDto candSummary = evaluateCandidateDuplicates(
                    null, candidateUserId, submission.getCompanyId(), "REF-" + referralId);
            if (candSummary.isHasDuplicates()) {
                hasAnyDuplicate = true;
                totalMatches += candSummary.getTotalMatches();
                totalFindings += candSummary.getTotalFindings();
                if (candSummary.getConfidenceScore() > maxScore) {
                    maxScore = candSummary.getConfidenceScore();
                    overallConf = candSummary.getConfidenceLevel();
                    primaryCategory = candSummary.getPrimaryMatchCategory();
                }
            }

            // Evaluate Application duplicates if job ID is present
            if (submission.getJobId() != null) {
                ApplicationDuplicateCheckRequest appReq = ApplicationDuplicateCheckRequest.builder()
                        .candidateId(candidateUserId)
                        .jobId(submission.getJobId())
                        .companyId(submission.getCompanyId())
                        .correlationId("REF-" + referralId)
                        .build();

                DuplicateDetectionSummaryDto appSummary = evaluateApplicationDuplicates(null, appReq);
                if (appSummary.isHasDuplicates()) {
                    hasAnyDuplicate = true;
                    totalMatches += appSummary.getTotalMatches();
                    totalFindings += appSummary.getTotalFindings();
                    if (appSummary.getConfidenceScore() > maxScore) {
                        maxScore = appSummary.getConfidenceScore();
                        overallConf = appSummary.getConfidenceLevel();
                        primaryCategory = appSummary.getPrimaryMatchCategory();
                    }
                }
            }

            // Trigger Risk Reassessment
            try {
                riskAssessmentService.assessReferralRisk(
                        null, submission.getCompanyId(), referralId,
                        com.hyrrapp.modules.referral.dto.AssessReferralRiskRequest.builder()
                                .note("Triggered automated duplicate signals assessment for candidate #" + candidateUserId)
                                .build()
                );
            } catch (Exception ex) {
                log.warn("Failed to trigger referral risk reassessment for referral #{}: {}", referralId, ex.getMessage());
            }
        }

        return DuplicateDetectionSummaryDto.builder()
                .subjectType(DuplicateSubjectType.REFERRAL_SUBMISSION)
                .subjectId(referralId)
                .hasDuplicates(hasAnyDuplicate)
                .primaryMatchCategory(primaryCategory)
                .confidenceLevel(overallConf)
                .confidenceScore(maxScore)
                .overallClassification(hasAnyDuplicate ? DuplicateReviewStatus.POTENTIAL_DUPLICATE : DuplicateReviewStatus.NOT_DUPLICATE)
                .summary(hasAnyDuplicate ? "Detected potential duplicate signals for referral #" + referralId
                        : "No duplicate candidate, application, or resume collisions detected for referral #" + referralId)
                .totalMatches(totalMatches)
                .totalFindings(totalFindings)
                .evaluationTimestamp(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    // HELPER & MAPPING UTILITIES
    // =========================================================================

    private void validateCandidateAccess(UserPrincipal principal, User candidate, Long companyId) {
        if (principal == null) {
            return; // Internal service or system evaluation permitted
        }

        boolean isPlatformAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (isPlatformAdmin) {
            return;
        }

        // Candidate accessing their own record
        if (principal.getId() != null && principal.getId().equals(candidate.getId())) {
            return;
        }

        // Recruiter checking candidate with company context
        if (companyId != null) {
            Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (authorizationService.hasCompanyPermission(auth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)) {
                return;
            }
        }

        throw new ReferralAccessDeniedException("User lacks authorization to inspect duplicate records for candidate #" + candidate.getId());
    }

    private void validateCompanyAccess(UserPrincipal principal, Long companyId) {
        if (principal == null) return;

        boolean isPlatformAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (isPlatformAdmin) return;

        Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (!authorizationService.hasCompanyPermission(auth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId)) {
            throw new ReferralAccessDeniedException("User lacks authorization to view duplicate detections for company #" + companyId);
        }
    }

    private void validateCaseAccess(UserPrincipal principal, DuplicateDetectionCaseEntity c) {
        if (principal == null) return;

        boolean isPlatformAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (isPlatformAdmin) return;

        if (c.getSourceCandidateId() != null && c.getSourceCandidateId().equals(principal.getId())) {
            return;
        }

        if (c.getCompanyId() != null) {
            Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (authorizationService.hasCompanyPermission(auth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, c.getCompanyId())) {
                return;
            }
        }

        throw new ReferralAccessDeniedException("Access denied for duplicate case #" + c.getId());
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) return null;
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        return phone.replaceAll("[^0-9]", "").trim();
    }

    private String normalizeName(String first, String last) {
        String f = first != null ? first.trim().toLowerCase(Locale.ROOT) : "";
        String l = last != null ? last.trim().toLowerCase(Locale.ROOT) : "";
        return (f + " " + l).trim();
    }

    private boolean isSameLocation(UserProfile p1, UserProfile p2) {
        if (p1 == null || p2 == null) return false;
        if (p1.getCountry() != null && p2.getCountry() != null &&
                p1.getCountry().equalsIgnoreCase(p2.getCountry())) {
            if (p1.getCity() != null && p2.getCity() != null &&
                    p1.getCity().equalsIgnoreCase(p2.getCity())) {
                return true;
            }
            return p1.getState() != null && p2.getState() != null &&
                    p1.getState().equalsIgnoreCase(p2.getState());
        }
        return false;
    }

    private DuplicateCategory mapToDuplicateCategory(DuplicateMatchCategory cat) {
        if (cat == null) return DuplicateCategory.POTENTIAL_CANDIDATE;
        return switch (cat) {
            case EXACT_ACCOUNT_MATCH, VERIFIED_CONTACT_MATCH, UNVERIFIED_PROFILE_OVERLAP -> DuplicateCategory.POTENTIAL_CANDIDATE;
            case ACTIVE_APPLICATION_DUPLICATE -> DuplicateCategory.ACTIVE_APPLICATION;
            case EXACT_RESUME_FINGERPRINT -> DuplicateCategory.EXACT_DOCUMENT;
            case HIGH_RESUME_SIMILARITY -> DuplicateCategory.NORMALIZED_CONTENT;
            default -> DuplicateCategory.UNCERTAIN_MATCH;
        };
    }

    private DuplicateConfidenceLevel mapToConfidenceLevel(DuplicateConfidence conf) {
        if (conf == null) return DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE;
        return switch (conf) {
            case HIGH_CONFIDENCE -> DuplicateConfidenceLevel.EXACT_MATCH;
            case MEDIUM_CONFIDENCE -> DuplicateConfidenceLevel.STRONG_DUPLICATE;
            case LOW_CONFIDENCE -> DuplicateConfidenceLevel.POSSIBLE_DUPLICATE;
            case NO_MATCH -> DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE;
        };
    }

    private DuplicateDetectionCaseDto mapToCaseDto(DuplicateDetectionCaseEntity c) {
        List<DuplicateMatchDto> matchDtos = matchRepository.findByCaseId(c.getId()).stream()
                .map(m -> DuplicateMatchDto.builder()
                        .id(m.getId())
                        .caseId(m.getCaseId())
                        .companyId(m.getCompanyId())
                        .sourceRecordType(m.getSourceRecordType())
                        .sourceRecordId(m.getSourceRecordId())
                        .matchedRecordType(m.getMatchedRecordType())
                        .matchedRecordId(m.getMatchedRecordId())
                        .matchCategory(m.getMatchCategory())
                        .confidenceLevel(m.getConfidenceLevel())
                        .confidenceScore(m.getConfidenceScore())
                        .evidenceSummary(m.getEvidenceSummary())
                        .matchedSignals(m.getMatchedSignals() != null ? Arrays.asList(m.getMatchedSignals().split(",")) : Collections.emptyList())
                        .matchStatus(m.getMatchStatus())
                        .createdAt(m.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<DuplicateFindingDto> findingDtos = findingRepository.findByCaseId(c.getId()).stream()
                .map(f -> DuplicateFindingDto.builder()
                        .id(f.getId())
                        .caseId(f.getCaseId())
                        .matchId(f.getMatchId())
                        .reasonCode(f.getReasonCode())
                        .evidenceCategory(f.getEvidenceCategory())
                        .evidenceReference(f.getEvidenceReference())
                        .matchingMethod(f.getMatchingMethod())
                        .explanation(f.getExplanation())
                        .confidenceContribution(f.getConfidenceContribution())
                        .algorithmVersion(f.getAlgorithmVersion())
                        .detectionTimestamp(f.getDetectionTimestamp())
                        .build())
                .collect(Collectors.toList());

        DuplicateSubjectType subjType = DuplicateSubjectType.RESUME;
        try {
            if (c.getSubjectType() != null) {
                subjType = DuplicateSubjectType.valueOf(c.getSubjectType());
            }
        } catch (Exception ignored) {}

        DuplicateConfidence confLevel = DuplicateConfidence.NO_MATCH;
        if (c.getConfidenceLevel() != null) {
            confLevel = switch (c.getConfidenceLevel()) {
                case EXACT_MATCH, STRONG_DUPLICATE -> DuplicateConfidence.HIGH_CONFIDENCE;
                case POSSIBLE_DUPLICATE -> DuplicateConfidence.MEDIUM_CONFIDENCE;
                case UNCERTAIN_REVIEW_REQUIRED -> DuplicateConfidence.LOW_CONFIDENCE;
                case INSUFFICIENT_EVIDENCE -> DuplicateConfidence.NO_MATCH;
            };
        }

        return DuplicateDetectionCaseDto.builder()
                .id(c.getId())
                .detectionReference(c.getDetectionReference())
                .companyId(c.getCompanyId())
                .subjectType(subjType)
                .subjectId(c.getSubjectId())
                .detectionStatus(c.getDetectionStatus())
                .overallClassification(c.getReviewStatus())
                .confidenceLevel(confLevel)
                .confidenceScore(c.getConfidenceScore())
                .matchRationale(c.getMatchRationale())
                .evidenceSummary(c.getEvidenceSummary())
                .summaryOutcome(c.getSummaryOutcome())
                .algorithmVersion(c.getAlgorithmVersion())
                .normalizationVersion(c.getNormalizationVersion())
                .correlationId(c.getCorrelationId())
                .totalMatchesCount(c.getTotalMatchesCount())
                .totalFindingsCount(c.getTotalFindingsCount())
                .createdAt(c.getCreatedAt())
                .matches(matchDtos)
                .findings(findingDtos)
                .build();
    }
}
