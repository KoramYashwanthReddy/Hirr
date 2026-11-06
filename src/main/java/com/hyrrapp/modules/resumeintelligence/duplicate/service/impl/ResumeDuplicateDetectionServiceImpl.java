package com.hyrrapp.modules.resumeintelligence.duplicate.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.CandidateReconciliationAuditRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeDuplicateDetectionService;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeFingerprintService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class ResumeDuplicateDetectionServiceImpl implements ResumeDuplicateDetectionService {

    private final DuplicateDetectionCaseRepository duplicateCaseRepository;
    private final CandidateReconciliationAuditRepository auditRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final ResumeExtractionResultRepository extractionResultRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final ResumeFingerprintService fingerprintService;
    private final RecommendationSecurityValidator securityValidator;

    private final ObjectProvider<ResumeContactExtractionRepository> contactRepoProvider;
    private final ObjectProvider<com.hyrrapp.modules.application.repository.JobApplicationRepository> applicationRepoProvider;

    public ResumeDuplicateDetectionServiceImpl(
            DuplicateDetectionCaseRepository duplicateCaseRepository,
            CandidateReconciliationAuditRepository auditRepository,
            UserDocumentRepository userDocumentRepository,
            ResumeVersionRepository resumeVersionRepository,
            ResumeExtractionResultRepository extractionResultRepository,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            UserSkillRepository userSkillRepository,
            UserExperienceRepository userExperienceRepository,
            UserEducationRepository userEducationRepository,
            ResumeFingerprintService fingerprintService,
            RecommendationSecurityValidator securityValidator,
            ObjectProvider<ResumeContactExtractionRepository> contactRepoProvider,
            ObjectProvider<com.hyrrapp.modules.application.repository.JobApplicationRepository> applicationRepoProvider
    ) {
        this.duplicateCaseRepository = duplicateCaseRepository;
        this.auditRepository = auditRepository;
        this.userDocumentRepository = userDocumentRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.extractionResultRepository = extractionResultRepository;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.userSkillRepository = userSkillRepository;
        this.userExperienceRepository = userExperienceRepository;
        this.userEducationRepository = userEducationRepository;
        this.fingerprintService = fingerprintService;
        this.securityValidator = securityValidator;
        this.contactRepoProvider = contactRepoProvider;
        this.applicationRepoProvider = applicationRepoProvider;
    }

    @Override
    @Transactional
    public DuplicateDetectionResultDto evaluateDocumentDuplicate(UserPrincipal principal, Long documentId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (documentId == null) {
            throw new BadRequestException("Document ID cannot be null");
        }

        UserDocument sourceDoc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found: " + documentId));

        User sourceCandidate = sourceDoc.getUser() != null ? sourceDoc.getUser() :
                userRepository.findById(sourceDoc.getUserId())
                        .orElseThrow(() -> new ResourceNotFoundException("Candidate not found for document: " + documentId));

        String checksum = sourceDoc.getFileChecksum();
        if (checksum == null) {
            return DuplicateDetectionResultDto.builder()
                    .duplicateDetected(false)
                    .category(DuplicateCategory.UNCERTAIN_MATCH)
                    .confidenceLevel(DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE)
                    .confidenceScore(0.0)
                    .matchRationale("Document has no cryptographic checksum; unable to evaluate exact duplicate.")
                    .evidencePoints(List.of("Missing SHA-256 fingerprint"))
                    .build();
        }

        // Tier 1: Exact File Checksum Match across documents
        List<UserDocument> matchingDocs = userDocumentRepository.findByFileChecksum(checksum);
        UserDocument exactMatchDoc = null;
        for (UserDocument m : matchingDocs) {
            if (!m.getId().equals(sourceDoc.getId())) {
                exactMatchDoc = m;
                break;
            }
        }

        if (exactMatchDoc != null) {
            boolean sameCandidate = Objects.equals(exactMatchDoc.getUserId(), sourceCandidate.getId());
            if (sameCandidate) {
                return DuplicateDetectionResultDto.builder()
                        .duplicateDetected(true)
                        .category(DuplicateCategory.RELATED_RESUME_VERSION)
                        .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                        .confidenceScore(1.0)
                        .fileChecksum(checksum)
                        .matchedDocumentId(exactMatchDoc.getId())
                        .matchedDocumentFilename(exactMatchDoc.getOriginalFilename())
                        .matchedCandidateId(sourceCandidate.getId())
                        .sameCandidateAccount(true)
                        .matchRationale("Candidate previously uploaded an identical file in resume document #" + exactMatchDoc.getId() + ".")
                        .evidencePoints(List.of(
                                "Identical SHA-256 binary checksum: " + checksum,
                                "Both documents belong to candidate account #" + sourceCandidate.getId()
                        ))
                        .build();
            } else {
                // Different candidate accounts sharing the exact same file!
                User targetCandidate = exactMatchDoc.getUser() != null ? exactMatchDoc.getUser() :
                        userRepository.findById(exactMatchDoc.getUserId()).orElse(null);

                String targetName = targetCandidate != null ? targetCandidate.getName() : "Candidate #" + exactMatchDoc.getUserId();
                String rationale = String.format("Exact binary file match (SHA-256: %s) with document #%d previously uploaded under candidate %s (ID #%d).",
                        checksum, exactMatchDoc.getId(), targetName, exactMatchDoc.getUserId());

                DuplicateDetectionCaseEntity caseEntity = recordOrUpdateCase(
                        DuplicateCategory.EXACT_DOCUMENT,
                        DuplicateConfidenceLevel.EXACT_MATCH,
                        1.0,
                        sourceCandidate,
                        targetCandidate,
                        sourceDoc,
                        exactMatchDoc,
                        checksum,
                        rationale,
                        "Identical cryptographic checksum detected across distinct candidate accounts."
                );

                return DuplicateDetectionResultDto.builder()
                        .duplicateDetected(true)
                        .category(DuplicateCategory.EXACT_DOCUMENT)
                        .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                        .confidenceScore(1.0)
                        .fileChecksum(checksum)
                        .matchedDocumentId(exactMatchDoc.getId())
                        .matchedDocumentFilename(exactMatchDoc.getOriginalFilename())
                        .matchedCandidateId(exactMatchDoc.getUserId())
                        .sameCandidateAccount(false)
                        .matchRationale(rationale)
                        .evidencePoints(List.of(
                                "Identical SHA-256 binary checksum: " + checksum,
                                "Different candidate user accounts (Source: #" + sourceCandidate.getId() + ", Target: #" + exactMatchDoc.getUserId() + ")",
                                "Distinguish identical file contents from candidate identity"
                        ))
                        .caseId(caseEntity.getId())
                        .build();
            }
        }

        // Tier 2: Extracted Contact Identity Match (Module 06)
        ResumeContactExtractionRepository contactRepo = contactRepoProvider.getIfAvailable();
        if (contactRepo != null) {
            Optional<ResumeContactExtractionEntity> contactOpt = contactRepo.findByDocumentId(sourceDoc.getId());
            if (contactOpt.isPresent()) {
                ResumeContactExtractionEntity contact = contactOpt.get();
                String primaryEmail = contact.getPrimaryEmail();
                if (primaryEmail != null && !primaryEmail.isBlank()) {
                    Optional<User> emailUserOpt = userRepository.findByEmail(primaryEmail.trim().toLowerCase());
                    if (emailUserOpt.isPresent() && !emailUserOpt.get().getId().equals(sourceCandidate.getId())) {
                        User otherUser = emailUserOpt.get();
                        String rationale = String.format("Extracted verified primary email '%s' matches existing candidate account %s (ID #%d).",
                                primaryEmail, otherUser.getName(), otherUser.getId());

                        DuplicateDetectionCaseEntity caseEntity = recordOrUpdateCase(
                                DuplicateCategory.POTENTIAL_CANDIDATE,
                                DuplicateConfidenceLevel.STRONG_DUPLICATE,
                                0.92,
                                sourceCandidate,
                                otherUser,
                                sourceDoc,
                                null,
                                checksum,
                                rationale,
                                "Verified email match between extracted resume contact and candidate account."
                        );

                        return DuplicateDetectionResultDto.builder()
                                .duplicateDetected(true)
                                .category(DuplicateCategory.POTENTIAL_CANDIDATE)
                                .confidenceLevel(DuplicateConfidenceLevel.STRONG_DUPLICATE)
                                .confidenceScore(0.92)
                                .fileChecksum(checksum)
                                .matchedCandidateId(otherUser.getId())
                                .sameCandidateAccount(false)
                                .matchRationale(rationale)
                                .evidencePoints(List.of(
                                        "Extracted primary email: " + primaryEmail,
                                        "Registered candidate email matches on account #" + otherUser.getId()
                                ))
                                .caseId(caseEntity.getId())
                                .build();
                    }
                }

                // Phone identity match
                String phone = contact.getPrimaryPhone();
                if (phone != null && phone.replaceAll("\\D", "").length() >= 10) {
                    String normPhone = phone.replaceAll("\\D", "");
                    List<User> phoneUsers = userRepository.findByPhone(phone);
                    for (User pu : phoneUsers) {
                        if (!pu.getId().equals(sourceCandidate.getId())) {
                            String rationale = String.format("Extracted primary phone '%s' matches existing candidate account %s (ID #%d).",
                                    phone, pu.getName(), pu.getId());

                            DuplicateDetectionCaseEntity caseEntity = recordOrUpdateCase(
                                    DuplicateCategory.POTENTIAL_CANDIDATE,
                                    DuplicateConfidenceLevel.STRONG_DUPLICATE,
                                    0.88,
                                    sourceCandidate,
                                    pu,
                                    sourceDoc,
                                    null,
                                    checksum,
                                    rationale,
                                    "Primary phone number match between extracted resume contact and candidate account."
                            );

                            return DuplicateDetectionResultDto.builder()
                                    .duplicateDetected(true)
                                    .category(DuplicateCategory.POTENTIAL_CANDIDATE)
                                    .confidenceLevel(DuplicateConfidenceLevel.STRONG_DUPLICATE)
                                    .confidenceScore(0.88)
                                    .fileChecksum(checksum)
                                    .matchedCandidateId(pu.getId())
                                    .sameCandidateAccount(false)
                                    .matchRationale(rationale)
                                    .evidencePoints(List.of(
                                            "Extracted primary phone: " + phone,
                                            "Candidate account phone matches on account #" + pu.getId()
                                    ))
                                    .caseId(caseEntity.getId())
                                    .build();
                        }
                    }
                }
            }
        }

        // Tier 3: Normalized Text Similarity
        Optional<ResumeExtractionResultEntity> extractOpt = extractionResultRepository.findByDocumentId(sourceDoc.getId());
        if (extractOpt.isPresent() && extractOpt.get().getNormalizedText() != null) {
            String sourceText = extractOpt.get().getNormalizedText();
            List<ResumeExtractionResultEntity> recentExtractions = extractionResultRepository.findAll();
            for (ResumeExtractionResultEntity re : recentExtractions) {
                if (re.getDocument() != null && !re.getDocument().getId().equals(sourceDoc.getId()) && re.getNormalizedText() != null) {
                    double sim = fingerprintService.calculateTextSimilarity(sourceText, re.getNormalizedText());
                    if (sim >= 0.85) {
                        User otherUser = re.getCandidate();
                        Long otherUserId = otherUser != null ? otherUser.getId() : (re.getDocument() != null ? re.getDocument().getUserId() : null);
                        boolean isSameCandidate = Objects.equals(otherUserId, sourceCandidate.getId());

                        DuplicateCategory cat = isSameCandidate ? DuplicateCategory.RELATED_RESUME_VERSION : DuplicateCategory.NORMALIZED_CONTENT;
                        DuplicateConfidenceLevel conf = sim >= 0.95 ? DuplicateConfidenceLevel.EXACT_MATCH : DuplicateConfidenceLevel.POSSIBLE_DUPLICATE;

                        String rationale = String.format("Substantially identical normalized text content (%.1f%% token overlap) detected with document #%d.",
                                sim * 100, re.getDocument().getId());

                        DuplicateDetectionCaseEntity caseEntity = null;
                        if (!isSameCandidate && otherUser != null) {
                            caseEntity = recordOrUpdateCase(
                                    cat,
                                    conf,
                                    sim,
                                    sourceCandidate,
                                    otherUser,
                                    sourceDoc,
                                    re.getDocument(),
                                    checksum,
                                    rationale,
                                    "High token Jaccard similarity across normalized resume text extractions."
                            );
                        }

                        return DuplicateDetectionResultDto.builder()
                                .duplicateDetected(true)
                                .category(cat)
                                .confidenceLevel(conf)
                                .confidenceScore(sim)
                                .fileChecksum(checksum)
                                .matchedDocumentId(re.getDocument().getId())
                                .matchedDocumentFilename(re.getDocument().getOriginalFilename())
                                .matchedCandidateId(otherUserId)
                                .sameCandidateAccount(isSameCandidate)
                                .matchRationale(rationale)
                                .evidencePoints(List.of(
                                        String.format("Normalized text similarity: %.1f%%", sim * 100),
                                        "Shared document structure and career description tokens"
                                ))
                                .caseId(caseEntity != null ? caseEntity.getId() : null)
                                .build();
                    }
                }
            }
        }

        return DuplicateDetectionResultDto.builder()
                .duplicateDetected(false)
                .category(null)
                .confidenceLevel(DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE)
                .confidenceScore(0.0)
                .fileChecksum(checksum)
                .matchRationale("No duplicate resume or candidate relationship identified across verified evidence.")
                .evidencePoints(List.of("No matching cryptographic checksum", "No shared contact identifiers", "Distinct career text"))
                .build();
    }

    @Override
    @Transactional
    public DuplicateDetectionResultDto evaluateUploadedBytes(UserPrincipal principal, byte[] fileBytes, String filename) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (fileBytes == null || fileBytes.length == 0) {
            throw new BadRequestException("File bytes cannot be empty");
        }

        String checksum = fingerprintService.generateBinaryChecksum(fileBytes);
        List<UserDocument> matchingDocs = userDocumentRepository.findByFileChecksum(checksum);
        if (matchingDocs.isEmpty()) {
            return DuplicateDetectionResultDto.builder()
                    .duplicateDetected(false)
                    .category(null)
                    .confidenceLevel(DuplicateConfidenceLevel.INSUFFICIENT_EVIDENCE)
                    .confidenceScore(0.0)
                    .fileChecksum(checksum)
                    .matchRationale("Unique document fingerprint: no duplicate file contents detected.")
                    .evidencePoints(List.of("SHA-256 binary hash unique"))
                    .build();
        }

        UserDocument match = matchingDocs.get(0);
        boolean sameCandidate = Objects.equals(match.getUserId(), principal.getId());

        DuplicateCategory cat = sameCandidate ? DuplicateCategory.RELATED_RESUME_VERSION : DuplicateCategory.EXACT_DOCUMENT;
        String rationale = sameCandidate ?
                "Candidate previously uploaded an identical file in resume document #" + match.getId() + "." :
                "Exact binary file match (SHA-256: " + checksum + ") with document #" + match.getId() + " uploaded by another candidate.";

        return DuplicateDetectionResultDto.builder()
                .duplicateDetected(true)
                .category(cat)
                .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                .confidenceScore(1.0)
                .fileChecksum(checksum)
                .matchedDocumentId(match.getId())
                .matchedDocumentFilename(match.getOriginalFilename())
                .matchedCandidateId(match.getUserId())
                .sameCandidateAccount(sameCandidate)
                .matchRationale(rationale)
                .evidencePoints(List.of("SHA-256 checksum matched: " + checksum))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CandidatePreUploadCheckResponse preUploadCheck(UserPrincipal principal, CandidatePreUploadCheckRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        if (request == null || request.getFileChecksum() == null || request.getFileChecksum().isBlank()) {
            return CandidatePreUploadCheckResponse.builder()
                    .duplicateInOwnAccount(false)
                    .suggestedAction("PROCEED_NORMAL")
                    .message("File fingerprint check skipped (no checksum supplied).")
                    .build();
        }

        String checksum = request.getFileChecksum().trim();
        Optional<UserDocument> ownDocOpt = userDocumentRepository
                .findByUserIdAndCategoryAndFileChecksumAndActiveTrue(principal.getId(), "RESUME", checksum);

        if (ownDocOpt.isPresent()) {
            UserDocument doc = ownDocOpt.get();
            return CandidatePreUploadCheckResponse.builder()
                    .duplicateInOwnAccount(true)
                    .existingDocumentId(doc.getId())
                    .existingFilename(doc.getOriginalFilename())
                    .suggestedAction("REUSE_EXISTING")
                    .message(String.format("You already have an active resume with identical contents ('%s'). You can reuse your existing resume or upload a revised version.",
                            doc.getOriginalFilename()))
                    .build();
        }

        return CandidatePreUploadCheckResponse.builder()
                .duplicateInOwnAccount(false)
                .suggestedAction("PROCEED_NORMAL")
                .message("Resume fingerprint verified. Ready to proceed with upload.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DuplicateCaseSummaryDto> listCases(
            UserPrincipal principal,
            DuplicateReviewStatus status,
            DuplicateCategory category,
            String search,
            Pageable pageable) {
        assertReviewerAccess(principal);

        Page<DuplicateDetectionCaseEntity> page = duplicateCaseRepository.searchCases(status, category, search, pageable);
        return page.map(this::mapToSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public DuplicateCaseDetailDto getCaseDetail(UserPrincipal principal, Long caseId) {
        assertReviewerAccess(principal);
        DuplicateDetectionCaseEntity c = duplicateCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate detection case not found: " + caseId));

        return mapToDetail(c);
    }

    @Override
    @Transactional
    public DuplicateCaseDetailDto reviewCase(UserPrincipal principal, Long caseId, DuplicateReviewActionRequest request) {
        assertReviewerAccess(principal);
        if (request == null || request.getAction() == null) {
            throw new BadRequestException("Review action is required");
        }

        DuplicateDetectionCaseEntity c = duplicateCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate detection case not found: " + caseId));

        User reviewer = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer user not found"));

        c.setReviewStatus(request.getAction());
        c.setReviewedByUser(reviewer);
        c.setReviewedAt(LocalDateTime.now());
        if (request.getNotes() != null) {
            c.setReviewNotes(request.getNotes().trim());
        }

        if (request.getAction() == DuplicateReviewStatus.CONFIRMED_DUPLICATE && request.getTargetRootDocumentId() != null) {
            if (c.getSourceDocument() != null) {
                c.getSourceDocument().setParentDocumentId(request.getTargetRootDocumentId());
                userDocumentRepository.save(c.getSourceDocument());
            }
        }

        DuplicateDetectionCaseEntity saved = duplicateCaseRepository.save(c);
        log.info("Duplicate case #{} reviewed by user #{} with status {}", caseId, principal.getId(), request.getAction());
        return mapToDetail(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateReconciliationAuditEntity> getCaseAuditHistory(UserPrincipal principal, Long caseId) {
        assertReviewerAccess(principal);
        return auditRepository.findByCaseIdOrderByCreatedAtDesc(caseId);
    }

    private DuplicateDetectionCaseEntity recordOrUpdateCase(
            DuplicateCategory category,
            DuplicateConfidenceLevel confidenceLevel,
            Double confidenceScore,
            User sourceCandidate,
            User targetCandidate,
            UserDocument sourceDoc,
            UserDocument targetDoc,
            String checksum,
            String rationale,
            String evidenceSummary
    ) {
        if (targetCandidate != null && sourceCandidate.getId().equals(targetCandidate.getId())) {
            // Self-case: don't create cross-candidate duplicate case
            return DuplicateDetectionCaseEntity.builder().build();
        }

        Optional<DuplicateDetectionCaseEntity> existing = Optional.empty();
        if (targetCandidate != null) {
            existing = duplicateCaseRepository.findBySourceCandidateIdAndTargetCandidateIdAndReviewStatus(
                    sourceCandidate.getId(), targetCandidate.getId(), DuplicateReviewStatus.PENDING_REVIEW);
        }

        DuplicateDetectionCaseEntity caseEntity = existing.orElseGet(() -> DuplicateDetectionCaseEntity.builder()
                .sourceCandidate(sourceCandidate)
                .targetCandidate(targetCandidate)
                .sourceDocument(sourceDoc)
                .targetDocument(targetDoc)
                .createdAt(LocalDateTime.now())
                .build());

        caseEntity.setCategory(category);
        caseEntity.setConfidenceLevel(confidenceLevel);
        caseEntity.setConfidenceScore(confidenceScore);
        caseEntity.setFileChecksum(checksum);
        caseEntity.setMatchRationale(rationale);
        caseEntity.setEvidenceSummary(evidenceSummary);
        caseEntity.setReviewStatus(DuplicateReviewStatus.PENDING_REVIEW);
        caseEntity.setUpdatedAt(LocalDateTime.now());

        return duplicateCaseRepository.save(caseEntity);
    }

    private void assertReviewerAccess(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean isAuthorized = principal.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_ADMIN") ||
                a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                a.getAuthority().equals("ROLE_RECRUITER")
        );
        if (!isAuthorized) {
            throw new AccessDeniedException("Access denied: only administrators and authorized recruiters may review duplicate cases.");
        }
    }

    private DuplicateCaseSummaryDto mapToSummary(DuplicateDetectionCaseEntity c) {
        return DuplicateCaseSummaryDto.builder()
                .id(c.getId())
                .category(c.getCategory())
                .confidenceLevel(c.getConfidenceLevel())
                .confidenceScore(c.getConfidenceScore())
                .sourceCandidateId(c.getSourceCandidateId())
                .sourceCandidateName(c.getSourceCandidate() != null ? c.getSourceCandidate().getName() : "Candidate #" + c.getSourceCandidateId())
                .sourceCandidateEmail(c.getSourceCandidate() != null ? c.getSourceCandidate().getEmail() : null)
                .targetCandidateId(c.getTargetCandidateId())
                .targetCandidateName(c.getTargetCandidate() != null ? c.getTargetCandidate().getName() : (c.getTargetCandidateId() != null ? "Candidate #" + c.getTargetCandidateId() : "Unassigned"))
                .targetCandidateEmail(c.getTargetCandidate() != null ? c.getTargetCandidate().getEmail() : null)
                .sourceDocumentId(c.getSourceDocumentId())
                .sourceDocumentFilename(c.getSourceDocument() != null ? c.getSourceDocument().getOriginalFilename() : null)
                .targetDocumentId(c.getTargetDocumentId())
                .targetDocumentFilename(c.getTargetDocument() != null ? c.getTargetDocument().getOriginalFilename() : null)
                .matchRationale(c.getMatchRationale())
                .reviewStatus(c.getReviewStatus())
                .reconciliationStatus(c.getReconciliationStatus())
                .createdAt(c.getCreatedAt())
                .reviewedAt(c.getReviewedAt())
                .build();
    }

    private DuplicateCaseDetailDto mapToDetail(DuplicateDetectionCaseEntity c) {
        List<String> evidenceList = new ArrayList<>();
        if (c.getEvidenceSummary() != null && !c.getEvidenceSummary().isBlank()) {
            evidenceList.add(c.getEvidenceSummary());
        }
        if (c.getFileChecksum() != null) {
            evidenceList.add("Cryptographic SHA-256 fingerprint: " + c.getFileChecksum());
        }

        CandidateComparisonViewDto comparison = buildComparisonView(c.getSourceCandidate(), c.getTargetCandidate());

        return DuplicateCaseDetailDto.builder()
                .id(c.getId())
                .category(c.getCategory())
                .confidenceLevel(c.getConfidenceLevel())
                .confidenceScore(c.getConfidenceScore())
                .sourceCandidateId(c.getSourceCandidateId())
                .sourceCandidateName(c.getSourceCandidate() != null ? c.getSourceCandidate().getName() : "Candidate #" + c.getSourceCandidateId())
                .sourceCandidateEmail(c.getSourceCandidate() != null ? c.getSourceCandidate().getEmail() : null)
                .sourceCandidatePhone(c.getSourceCandidate() != null ? c.getSourceCandidate().getPhone() : null)
                .targetCandidateId(c.getTargetCandidateId())
                .targetCandidateName(c.getTargetCandidate() != null ? c.getTargetCandidate().getName() : "Unassigned")
                .targetCandidateEmail(c.getTargetCandidate() != null ? c.getTargetCandidate().getEmail() : null)
                .targetCandidatePhone(c.getTargetCandidate() != null ? c.getTargetCandidate().getPhone() : null)
                .sourceDocumentId(c.getSourceDocumentId())
                .sourceDocumentFilename(c.getSourceDocument() != null ? c.getSourceDocument().getOriginalFilename() : null)
                .sourceDocumentChecksum(c.getSourceDocument() != null ? c.getSourceDocument().getFileChecksum() : null)
                .targetDocumentId(c.getTargetDocumentId())
                .targetDocumentFilename(c.getTargetDocument() != null ? c.getTargetDocument().getOriginalFilename() : null)
                .targetDocumentChecksum(c.getTargetDocument() != null ? c.getTargetDocument().getFileChecksum() : null)
                .matchRationale(c.getMatchRationale())
                .evidenceList(evidenceList)
                .reviewStatus(c.getReviewStatus())
                .reviewedByUserId(c.getReviewedByUserId())
                .reviewedByName(c.getReviewedByUser() != null ? c.getReviewedByUser().getName() : null)
                .reviewedAt(c.getReviewedAt())
                .reviewNotes(c.getReviewNotes())
                .reconciliationStatus(c.getReconciliationStatus())
                .reconciledByUserId(c.getReconciledByUserId())
                .reconciledByName(c.getReconciledByUser() != null ? c.getReconciledByUser().getName() : null)
                .reconciledAt(c.getReconciledAt())
                .reconciliationNotes(c.getReconciliationNotes())
                .comparison(comparison)
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private CandidateComparisonViewDto buildComparisonView(User source, User target) {
        if (source == null) return CandidateComparisonViewDto.builder().build();

        CandidateComparisonViewDto.CandidateRecordSummaryDto srcSummary = buildCandidateSummary(source);
        CandidateComparisonViewDto.CandidateRecordSummaryDto tgtSummary = target != null ? buildCandidateSummary(target) : null;

        List<CandidateComparisonViewDto.FieldComparisonDto> fields = new ArrayList<>();
        List<String> conflicts = new ArrayList<>();

        if (target != null) {
            addField(fields, conflicts, "Full Name", source.getName(), target.getName());
            addField(fields, conflicts, "Email", source.getEmail(), target.getEmail());
            addField(fields, conflicts, "Phone", source.getPhone(), target.getPhone());
            addField(fields, conflicts, "Work Location", source.getWorkLocation(), target.getWorkLocation());
        }

        return CandidateComparisonViewDto.builder()
                .sourceCandidate(srcSummary)
                .targetCandidate(tgtSummary)
                .fieldComparisons(fields)
                .conflictingFields(conflicts)
                .build();
    }

    private void addField(List<CandidateComparisonViewDto.FieldComparisonDto> fields, List<String> conflicts,
                          String fieldName, String valA, String valB) {
        boolean match = Objects.equals(valA != null ? valA.trim().toLowerCase() : null,
                valB != null ? valB.trim().toLowerCase() : null);
        if (!match && valA != null && valB != null) {
            conflicts.add(fieldName);
        }
        fields.add(CandidateComparisonViewDto.FieldComparisonDto.builder()
                .fieldName(fieldName)
                .sourceValue(valA != null ? valA : "—")
                .targetValue(valB != null ? valB : "—")
                .match(match)
                .build());
    }

    private CandidateComparisonViewDto.CandidateRecordSummaryDto buildCandidateSummary(User u) {
        Long uid = u.getId();
        int docCount = (int) userDocumentRepository.countByUserIdAndActiveTrueAndCategory(uid, "RESUME");
        int skillCount = userSkillRepository.findByUserIdWithSkill(uid).size();
        int expCount = userExperienceRepository.findByUserIdOrderByStartYearDesc(uid).size();
        int eduCount = userEducationRepository.findByUserIdOrderByStartYearDesc(uid).size();

        int appCount = 0;
        var appRepo = applicationRepoProvider.getIfAvailable();
        if (appRepo != null) {
            appCount = appRepo.findByUserIdOrderByCreatedAtDesc(uid).size();
        }

        UserProfile p = userProfileRepository.findByUserId(uid).orElse(null);

        return CandidateComparisonViewDto.CandidateRecordSummaryDto.builder()
                .candidateId(uid)
                .fullName(u.getName())
                .email(u.getEmail())
                .phone(u.getPhone())
                .location(p != null && p.getCity() != null ? p.getCity() + ", " + p.getCountry() : u.getWorkLocation())
                .headline(p != null ? p.getHeadline() : u.getTitle())
                .documentCount(docCount)
                .applicationCount(appCount)
                .interviewCount(0)
                .skillCount(skillCount)
                .experienceCount(expCount)
                .educationCount(eduCount)
                .active(u.isActive())
                .registeredDate(u.getStatus() != null ? u.getStatus() : "ACTIVE")
                .build();
    }
}

