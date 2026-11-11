package com.hyrrapp.modules.referral.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralResumeEventIdempotencyEntity;
import com.hyrrapp.modules.referral.entity.ReferralResumeLinkageEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import com.hyrrapp.modules.referral.repository.ReferralResumeEventIdempotencyRepository;
import com.hyrrapp.modules.referral.repository.ReferralResumeLinkageRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.candidate.service.CandidateResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.experience.repository.ResumeExperienceExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.qualifications.repository.ResumeQualificationExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.quality.entity.ResumeQualityAssessmentEntity;
import com.hyrrapp.modules.resumeintelligence.quality.repository.ResumeQualityAssessmentRepository;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.entity.ResumeSkillCanonicalizationEntity;
import com.hyrrapp.modules.resumeintelligence.skills.repository.ResumeSkillCanonicalizationRepository;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralResumeIntelligenceServiceImpl implements ReferralResumeIntelligenceService {

    private final ReferralResumeLinkageRepository referralResumeLinkageRepository;
    private final ReferralResumeEventIdempotencyRepository referralResumeEventIdempotencyRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ResumeProcessingJobRepository jobRepository;
    private final ResumeContactExtractionRepository contactRepository;
    private final ResumeExperienceExtractionRepository experienceRepository;
    private final ResumeQualificationExtractionRepository qualificationRepository;
    private final ResumeQualityAssessmentRepository qualityRepository;
    private final ResumeSkillCanonicalizationRepository skillRepository;
    private final CanonicalSkillDictionary canonicalSkillDictionary;
    private final ObjectProvider<CandidateResumeIntelligenceService> candidateIntelligenceServiceProvider;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // 1. STATUS & METRICS
    // =========================================================================

    @Override
    @Transactional
    public ResumeProcessingStatusDto getReferralResumeStatus(Long submissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = resolveSubmissionAndAuthorize(submissionId, principal, false);
        ReferralResumeLinkageEntity linkage = resolveOrCreateLinkage(submission);

        if (linkage == null) {
            return ResumeProcessingStatusDto.builder()
                    .submissionId(submissionId)
                    .candidateUserId(submission.getCandidateUserId())
                    .companyId(submission.getCompanyId())
                    .status(ResumeProcessingIntegrationStatus.NOT_REQUESTED)
                    .progressPercentage(0)
                    .canonicalSkillsCount(0)
                    .canRetry(false)
                    .isActive(false)
                    .build();
        }

        syncLinkageStateFromEngine(linkage);
        referralResumeLinkageRepository.save(linkage);

        return mapToStatusDto(linkage);
    }

    // =========================================================================
    // 2. EXTRACTED STRUCTURED PROFILE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ExtractedResumeProfileDto getReferralResumeProfile(Long submissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = resolveSubmissionAndAuthorize(submissionId, principal, false);
        ReferralResumeLinkageEntity linkage = referralResumeLinkageRepository
                .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(submissionId)
                .orElse(null);

        if (linkage == null) {
            throw new ReferralNotFoundException("Resume linkage", "submissionId: " + submissionId);
        }

        boolean isReferrerOnly = isReferrer(submission, principal) && !isRecruiterOrAdmin(principal) && !isCandidate(submission, principal);

        ExtractedResumeProfileDto.ExtractedResumeProfileDtoBuilder builder = ExtractedResumeProfileDto.builder()
                .submissionId(submissionId)
                .candidateUserId(submission.getCandidateUserId())
                .companyId(submission.getCompanyId())
                .documentId(linkage.getDocumentId())
                .resumeVersion(linkage.getResumeVersion())
                .qualityScore(linkage.getQualityScore())
                .processedAt(linkage.getLastProcessedAt());

        // Contact Extraction
        contactRepository.findByDocumentId(linkage.getDocumentId()).ifPresent(contact -> {
            builder.fullName(contact.getFullName());
            if (isReferrerOnly) {
                builder.email(maskEmail(contact.getPrimaryEmail()));
                builder.phone(maskPhone(contact.getPrimaryPhone()));
            } else {
                builder.email(contact.getPrimaryEmail());
                builder.phone(contact.getPrimaryPhone());
            }
            builder.location(contact.getFormattedLocation());
        });

        // Experience Extraction
        experienceRepository.findByDocumentId(linkage.getDocumentId()).ifPresent(exp -> {
            if (exp.getRecordsJson() != null && !exp.getRecordsJson().isBlank()) {
                try {
                    List<Map<String, Object>> experiences = objectMapper.readValue(
                            exp.getRecordsJson(),
                            new TypeReference<>() {}
                    );
                    builder.workExperiences(experiences);
                } catch (Exception ex) {
                    log.warn("Failed to parse experiences JSON for document {}: {}", linkage.getDocumentId(), ex.getMessage());
                }
            }
        });

        // Qualifications Extraction
        qualificationRepository.findFirstByDocumentIdOrderByExtractedAtDesc(linkage.getDocumentId()).ifPresent(qual -> {
            List<Map<String, Object>> quals = new ArrayList<>();
            Map<String, Object> summary = new HashMap<>();
            summary.put("status", qual.getStatus() != null ? qual.getStatus().name() : "EXTRACTED");
            summary.put("educationRecordsCount", qual.getEducationCount());
            summary.put("certificationRecordsCount", qual.getCertificationsCount());
            summary.put("languageRecordsCount", qual.getLanguagesCount());
            summary.put("projectsCount", qual.getProjectsCount());
            quals.add(summary);
            builder.qualifications(quals);
        });

        // Quality Assessment & Diagnostics
        qualityRepository.findLatestByDocumentId(linkage.getDocumentId()).ifPresent(quality -> {
            builder.qualityScore((double) quality.getOverallScore());
            if (quality.getIssuesJson() != null && !quality.getIssuesJson().isBlank()) {
                try {
                    List<Map<String, Object>> rawIssues = objectMapper.readValue(
                            quality.getIssuesJson(),
                            new TypeReference<>() {}
                    );
                    List<String> issueDescriptions = new ArrayList<>();
                    for (Map<String, Object> item : rawIssues) {
                        Object msg = item.get("message");
                        if (msg != null) {
                            issueDescriptions.add(msg.toString());
                        }
                    }
                    builder.qualityIssues(issueDescriptions);
                } catch (Exception ex) {
                    log.warn("Failed to parse quality issues for document {}: {}", linkage.getDocumentId(), ex.getMessage());
                }
            }
        });

        // Canonical Skills
        builder.skills(getReferralResumeSkills(submissionId, principal));

        return builder.build();
    }

    // =========================================================================
    // 3. CANONICAL SKILLS ENRICHMENT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<NormalizedSkillDto> getReferralResumeSkills(Long submissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = resolveSubmissionAndAuthorize(submissionId, principal, false);
        ReferralResumeLinkageEntity linkage = referralResumeLinkageRepository
                .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(submissionId)
                .orElse(null);

        if (linkage == null) {
            return Collections.emptyList();
        }

        Optional<ResumeSkillCanonicalizationEntity> skillEntityOpt = skillRepository
                .findByDocumentIdAndCandidateIdOrderByVersionDesc(linkage.getDocumentId(), submission.getCandidateUserId())
                .stream()
                .findFirst();

        List<NormalizedSkillDto> results = new ArrayList<>();

        if (skillEntityOpt.isPresent() && skillEntityOpt.get().getCanonicalizedSkillsJson() != null) {
            try {
                List<CanonicalSkillMatchDto> canonicalSkills = objectMapper.readValue(
                        skillEntityOpt.get().getCanonicalizedSkillsJson(),
                        new TypeReference<>() {}
                );

                for (CanonicalSkillMatchDto match : canonicalSkills) {
                    String skillName = match.getCanonicalName() != null ? match.getCanonicalName() : match.getOriginalTerm();
                    Optional<CanonicalSkillDictionary.CanonicalSkill> dictEntry = canonicalSkillDictionary.findByNameOrSynonym(skillName);

                    NormalizedSkillDto.NormalizedSkillDtoBuilder skillBuilder = NormalizedSkillDto.builder()
                            .name(skillName)
                            .originalTerm(match.getOriginalTerm())
                            .category(match.getCategory() != null ? match.getCategory() : (dictEntry.map(CanonicalSkillDictionary.CanonicalSkill::category).orElse("GENERAL")))
                            .matchMethod(match.getMatchMethod() != null ? match.getMatchMethod().name() : "EXACT")
                            .confidenceScore(match.getConfidenceScore() != null ? match.getConfidenceScore() : 1.0);

                    if (dictEntry.isPresent()) {
                        CanonicalSkillDictionary.CanonicalSkill entry = dictEntry.get();
                        skillBuilder.canonicalId(entry.id())
                                .synonyms(entry.synonyms())
                                .complementarySkills(entry.complementarySkills());
                    } else {
                        skillBuilder.canonicalId("skill_" + skillName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_"))
                                .synonyms(Collections.emptyList())
                                .complementarySkills(Collections.emptyList());
                    }

                    results.add(skillBuilder.build());
                }
            } catch (Exception ex) {
                log.warn("Failed to parse canonicalized skills for document {}: {}", linkage.getDocumentId(), ex.getMessage());
            }
        }

        return results;
    }

    // =========================================================================
    // 4. AUTHORIZED REPROCESSING & RETRY
    // =========================================================================

    @Override
    @Transactional
    public ResumeProcessingStatusDto reprocessReferralResume(Long submissionId, ReprocessResumeRequest request, UserPrincipal principal) {
        ReferralSubmissionEntity submission = resolveSubmissionAndAuthorize(submissionId, principal, true);
        ReferralResumeLinkageEntity linkage = referralResumeLinkageRepository
                .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(submissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Resume linkage", "submissionId: " + submissionId));

        log.info("Reprocessing requested for submission ID {} document ID {} by user {}: {}",
                submissionId, linkage.getDocumentId(), principal.getId(), request != null ? request.getReason() : "No reason provided");

        // If candidate initiated and candidate intelligence service is available, attempt native retry
        boolean nativeRetryTriggered = false;
        if (isCandidate(submission, principal)) {
            CandidateResumeIntelligenceService candService = candidateIntelligenceServiceProvider.getIfAvailable();
            if (candService != null) {
                try {
                    candService.retryProcessing(principal, linkage.getDocumentId());
                    nativeRetryTriggered = true;
                } catch (Exception ex) {
                    log.warn("Native candidate retry failed, falling back to direct re-queue: {}", ex.getMessage());
                }
            }
        }

        // Direct re-queue if recruiter or fallback
        if (!nativeRetryTriggered) {
            Optional<ResumeProcessingJobEntity> jobOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(linkage.getDocumentId());
            if (jobOpt.isPresent()) {
                ResumeProcessingJobEntity job = jobOpt.get();
                job.setStatus(ProcessingJobStatus.QUEUED);
                job.setLastErrorCategory(null);
                job.setLastErrorMessage(null);
                job.setNextRetryAt(null);
                job.setCompletedAt(null);
                jobRepository.save(job);
            }
        }

        linkage.setProcessingStatus(ResumeProcessingIntegrationStatus.RETRY_PENDING);
        linkage.setFailureReason(null);
        linkage.setLastProcessedAt(LocalDateTime.now());
        referralResumeLinkageRepository.save(linkage);

        return mapToStatusDto(linkage);
    }

    // =========================================================================
    // 5. RESUME LINKAGE
    // =========================================================================

    @Override
    @Transactional
    public ResumeProcessingStatusDto linkCandidateResume(ReferralResumeLinkRequest request, UserPrincipal principal) {
        if (request == null || request.getSubmissionId() == null || request.getDocumentId() == null) {
            throw new IllegalArgumentException("submissionId and documentId must not be null");
        }

        ReferralSubmissionEntity submission = resolveSubmissionAndAuthorize(request.getSubmissionId(), principal, true);
        UserDocument doc = userDocumentRepository.findById(request.getDocumentId())
                .orElseThrow(() -> new ReferralNotFoundException("UserDocument", request.getDocumentId()));

        if (!doc.getUserId().equals(submission.getCandidateUserId())) {
            throw new ReferralAccessDeniedException("Document does not belong to the candidate for this submission");
        }

        // Deactivate existing linkages for this submission
        List<ReferralResumeLinkageEntity> existingList = referralResumeLinkageRepository
                .findByReferralSubmissionIdOrderByResumeVersionDesc(submission.getId());
        for (ReferralResumeLinkageEntity existing : existingList) {
            existing.setIsActive(false);
        }
        referralResumeLinkageRepository.saveAll(existingList);

        int version = request.getVersion() != null ? request.getVersion() : (doc.getVersion() != null ? doc.getVersion() : 1);

        ReferralResumeLinkageEntity newLinkage = ReferralResumeLinkageEntity.builder()
                .referralSubmissionId(submission.getId())
                .candidateUserId(submission.getCandidateUserId())
                .companyId(submission.getCompanyId())
                .jobId(submission.getJobId())
                .documentId(doc.getId())
                .resumeVersion(version)
                .processingStatus(ResumeProcessingIntegrationStatus.PENDING)
                .isActive(true)
                .build();

        syncLinkageStateFromEngine(newLinkage);
        ReferralResumeLinkageEntity saved = referralResumeLinkageRepository.save(newLinkage);

        return mapToStatusDto(saved);
    }

    // =========================================================================
    // 6. CANDIDATE RESUMES LIST
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ResumeProcessingStatusDto> getCandidateResumes(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new ReferralAccessDeniedException("Authentication required");
        }

        List<UserDocument> documents = userDocumentRepository
                .findByUserIdAndCategoryAndActiveTrueOrderByCreatedAtDesc(principal.getId(), "RESUME");

        List<ResumeProcessingStatusDto> results = new ArrayList<>();
        for (UserDocument doc : documents) {
            Optional<ResumeProcessingJobEntity> jobOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(doc.getId());

            ResumeProcessingIntegrationStatus status = ResumeProcessingIntegrationStatus.NOT_REQUESTED;
            int progress = 0;
            String currentStage = "IDLE";
            String failureReason = null;
            boolean canRetry = false;

            if (jobOpt.isPresent()) {
                ResumeProcessingJobEntity job = jobOpt.get();
                status = mapEngineStatus(job.getStatus());
                progress = job.getProgressPercentage();
                currentStage = job.getCurrentStage() != null ? job.getCurrentStage().name() : "COMPLETED";
                failureReason = job.getLastErrorMessage();
                canRetry = job.getStatus() == ProcessingJobStatus.FAILED;
            }

            results.add(ResumeProcessingStatusDto.builder()
                    .candidateUserId(principal.getId())
                    .documentId(doc.getId())
                    .resumeVersion(doc.getVersion())
                    .processingJobId(jobOpt.map(ResumeProcessingJobEntity::getJobKey).orElse(null))
                    .status(status)
                    .progressPercentage(progress)
                    .currentStage(currentStage)
                    .failureReason(failureReason)
                    .canRetry(canRetry)
                    .isActive(Boolean.TRUE.equals(doc.getActive()))
                    .lastProcessedAt(doc.getCreatedAt())
                    .build());
        }

        return results;
    }

    // =========================================================================
    // 7. EVENT HANDLING & OUT-OF-ORDER RESILIENCE
    // =========================================================================

    @Override
    @Transactional
    public boolean handleCandidateResumeEvent(String eventId, String eventType, Long candidateId, Long documentId, Integer version) {
        if (eventId == null || eventId.isBlank()) {
            eventId = UUID.randomUUID().toString();
        }

        // Idempotency check
        if (referralResumeEventIdempotencyRepository.existsByEventId(eventId)) {
            log.info("Duplicate event {} ignored (candidateId: {}, docId: {})", eventId, candidateId, documentId);
            return false;
        }

        int targetVersion = version != null ? version : 1;

        // Find candidate's submissions
        List<ReferralSubmissionEntity> submissions = referralSubmissionRepository.findAll().stream()
                .filter(s -> Objects.equals(s.getCandidateUserId(), candidateId))
                .toList();

        boolean processedAny = false;
        String finalStatus = "PROCESSED";

        for (ReferralSubmissionEntity submission : submissions) {
            Optional<ReferralResumeLinkageEntity> activeLinkageOpt = referralResumeLinkageRepository
                    .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(submission.getId());

            if (activeLinkageOpt.isPresent()) {
                ReferralResumeLinkageEntity currentLinkage = activeLinkageOpt.get();
                // Out of order protection: do not replace newer version with older version
                if (currentLinkage.getResumeVersion() > targetVersion) {
                    log.warn("Out of order event {} for submission {}: incoming version {} is older than active version {}",
                            eventId, submission.getId(), targetVersion, currentLinkage.getResumeVersion());
                    finalStatus = "SKIPPED_OUT_OF_ORDER";
                    continue;
                }
                currentLinkage.setIsActive(false);
                referralResumeLinkageRepository.save(currentLinkage);
            }

            ReferralResumeLinkageEntity newLinkage = ReferralResumeLinkageEntity.builder()
                    .referralSubmissionId(submission.getId())
                    .candidateUserId(candidateId)
                    .companyId(submission.getCompanyId())
                    .jobId(submission.getJobId())
                    .documentId(documentId)
                    .resumeVersion(targetVersion)
                    .processingStatus(ResumeProcessingIntegrationStatus.PENDING)
                    .isActive(true)
                    .build();

            syncLinkageStateFromEngine(newLinkage);
            referralResumeLinkageRepository.save(newLinkage);
            processedAny = true;
        }

        ReferralResumeEventIdempotencyEntity record = ReferralResumeEventIdempotencyEntity.builder()
                .eventId(eventId)
                .eventType(eventType != null ? eventType : "candidate.resume.uploaded")
                .candidateUserId(candidateId)
                .documentId(documentId)
                .versionNumber(targetVersion)
                .status(finalStatus)
                .processedAt(LocalDateTime.now())
                .build();
        referralResumeEventIdempotencyRepository.save(record);

        return processedAny;
    }

    // =========================================================================
    // HELPER & AUTHORIZATION METHODS
    // =========================================================================

    private ReferralSubmissionEntity resolveSubmissionAndAuthorize(Long submissionId, UserPrincipal principal, boolean requireMutation) {
        if (principal == null || principal.getId() == null) {
            throw new ReferralAccessDeniedException("Authentication is required");
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(submissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission", submissionId));

        boolean isAdmin = isAdmin(principal);
        boolean isCandidate = isCandidate(submission, principal);
        boolean isRecruiter = isRecruiterForCompany(submission.getCompanyId(), principal);
        boolean isReferrer = isReferrer(submission, principal);

        if (isAdmin || isCandidate || isRecruiter) {
            return submission;
        }

        if (!requireMutation && isReferrer) {
            return submission;
        }

        throw new ReferralAccessDeniedException("User not authorized to access resume intelligence for submission " + submissionId);
    }

    private ReferralResumeLinkageEntity resolveOrCreateLinkage(ReferralSubmissionEntity submission) {
        Optional<ReferralResumeLinkageEntity> existing = referralResumeLinkageRepository
                .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(submission.getId());

        if (existing.isPresent()) {
            return existing.get();
        }

        if (submission.getCandidateUserId() == null) {
            return null;
        }

        Optional<UserDocument> docOpt = userDocumentRepository
                .findByUserIdAndPrimaryTrueAndActiveTrue(submission.getCandidateUserId());

        if (docOpt.isEmpty()) {
            List<UserDocument> docs = userDocumentRepository
                    .findByUserIdAndCategoryAndActiveTrueOrderByCreatedAtDesc(submission.getCandidateUserId(), "RESUME");
            if (!docs.isEmpty()) {
                docOpt = Optional.of(docs.get(0));
            }
        }

        if (docOpt.isEmpty()) {
            return null;
        }

        UserDocument doc = docOpt.get();
        ReferralResumeLinkageEntity linkage = ReferralResumeLinkageEntity.builder()
                .referralSubmissionId(submission.getId())
                .candidateUserId(submission.getCandidateUserId())
                .companyId(submission.getCompanyId())
                .jobId(submission.getJobId())
                .documentId(doc.getId())
                .resumeVersion(doc.getVersion() != null ? doc.getVersion() : 1)
                .processingStatus(ResumeProcessingIntegrationStatus.NOT_REQUESTED)
                .isActive(true)
                .build();

        syncLinkageStateFromEngine(linkage);
        return referralResumeLinkageRepository.save(linkage);
    }

    private void syncLinkageStateFromEngine(ReferralResumeLinkageEntity linkage) {
        if (linkage == null || linkage.getDocumentId() == null) {
            return;
        }

        Optional<ResumeProcessingJobEntity> jobOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(linkage.getDocumentId());
        if (jobOpt.isPresent()) {
            ResumeProcessingJobEntity job = jobOpt.get();
            linkage.setProcessingJobId(job.getJobKey());
            linkage.setProcessingStatus(mapEngineStatus(job.getStatus()));
            linkage.setFailureReason(job.getLastErrorMessage());
            linkage.setLastProcessedAt(job.getCompletedAt() != null ? job.getCompletedAt() : job.getUpdatedAt());
        }

        qualityRepository.findLatestByDocumentId(linkage.getDocumentId()).ifPresent(q -> {
            linkage.setQualityScore((double) q.getOverallScore());
        });

        skillRepository.findByDocumentIdAndCandidateIdOrderByVersionDesc(linkage.getDocumentId(), linkage.getCandidateUserId())
                .stream().findFirst().ifPresent(s -> {
                    linkage.setCanonicalSkillsCount(s.getCanonicalSkillsCount());
                });
    }

    private ResumeProcessingStatusDto mapToStatusDto(ReferralResumeLinkageEntity linkage) {
        Optional<ResumeProcessingJobEntity> jobOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(linkage.getDocumentId());
        int progress = 0;
        String stage = "IDLE";
        boolean canRetry = linkage.getProcessingStatus() == ResumeProcessingIntegrationStatus.FAILED;

        if (jobOpt.isPresent()) {
            ResumeProcessingJobEntity job = jobOpt.get();
            progress = job.getProgressPercentage();
            stage = job.getCurrentStage() != null ? job.getCurrentStage().name() : (job.getStatus() == ProcessingJobStatus.COMPLETED ? "COMPLETED" : "PROCESSING");
            canRetry = job.getStatus() == ProcessingJobStatus.FAILED;
        }

        return ResumeProcessingStatusDto.builder()
                .submissionId(linkage.getReferralSubmissionId())
                .candidateUserId(linkage.getCandidateUserId())
                .companyId(linkage.getCompanyId())
                .documentId(linkage.getDocumentId())
                .resumeVersion(linkage.getResumeVersion())
                .processingJobId(linkage.getProcessingJobId())
                .status(linkage.getProcessingStatus())
                .progressPercentage(progress)
                .currentStage(stage)
                .failureReason(linkage.getFailureReason())
                .canonicalSkillsCount(linkage.getCanonicalSkillsCount() != null ? linkage.getCanonicalSkillsCount() : 0)
                .qualityScore(linkage.getQualityScore())
                .lastProcessedAt(linkage.getLastProcessedAt())
                .canRetry(canRetry)
                .isActive(Boolean.TRUE.equals(linkage.getIsActive()))
                .build();
    }

    private ResumeProcessingIntegrationStatus mapEngineStatus(ProcessingJobStatus status) {
        if (status == null) return ResumeProcessingIntegrationStatus.NOT_REQUESTED;
        return switch (status) {
            case QUEUED -> ResumeProcessingIntegrationStatus.PENDING;
            case RUNNING -> ResumeProcessingIntegrationStatus.PROCESSING;
            case RETRY_WAIT -> ResumeProcessingIntegrationStatus.RETRY_PENDING;
            case COMPLETED -> ResumeProcessingIntegrationStatus.COMPLETED;
            case FAILED -> ResumeProcessingIntegrationStatus.FAILED;
            case CANCELLED -> ResumeProcessingIntegrationStatus.FAILED;
        };
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isRecruiterOrAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN") ||
                               a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private boolean isCandidate(ReferralSubmissionEntity submission, UserPrincipal principal) {
        if (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) {
            return true;
        }
        return submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail());
    }

    private boolean isReferrer(ReferralSubmissionEntity submission, UserPrincipal principal) {
        return submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId());
    }

    private boolean isRecruiterForCompany(Long companyId, UserPrincipal principal) {
        if (principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***@***.com";
        String[] parts = email.split("@");
        String name = parts[0];
        String visible = name.length() > 2 ? name.substring(0, 2) + "***" : "***";
        return visible + "@" + parts[1];
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) return "***-***-****";
        return "***-***-" + phone.substring(phone.length() - 4);
    }
}
