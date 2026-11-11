package com.hyrrapp.modules.referral.completeness.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationRuleResultEntity;
import com.hyrrapp.modules.referral.completeness.model.*;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeCompletenessPolicyRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeValidationRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeValidationRuleResultRepository;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessPolicyService;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import com.hyrrapp.modules.referral.dto.ExtractedResumeProfileDto;
import com.hyrrapp.modules.referral.dto.ResumeProcessingStatusDto;
import com.hyrrapp.modules.referral.entity.ReferralResumeLinkageEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import com.hyrrapp.modules.referral.repository.ReferralResumeLinkageRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralResumeIntelligenceService;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralResumeCompletenessServiceImpl implements ReferralResumeCompletenessService {

    private final ReferralResumeValidationRepository validationRepository;
    private final ReferralResumeValidationRuleResultRepository ruleResultRepository;
    private final ReferralResumeCompletenessPolicyRepository policyRepository;
    private final ReferralResumeCompletenessPolicyService policyService;
    private final ReferralResumeIntelligenceService resumeIntelligenceService;
    private final ReferralResumeLinkageRepository referralResumeLinkageRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final UserDocumentRepository userDocumentRepository;

    @Override
    @Transactional
    public ResumeCompletenessValidationDto evaluateCompleteness(EvaluateCompletenessRequest request, UserPrincipal principal) {
        if (request.getReferralSubmissionId() != null) {
            return evaluateSubmissionCompleteness(request.getReferralSubmissionId(), request.getTriggerSource(), principal);
        }

        // Direct candidate/document evaluation without an existing submission (e.g., pre-flight before referral submission)
        verifyCandidateOrAdmin(request.getCandidateUserId(), principal);

        CompletenessPolicyDto effectivePolicy = policyService.resolveEffectivePolicy(
                request.getCompanyId(), request.getJobId(), request.getCampaignId()
        );

        Long docId = request.getDocumentId();
        Integer docVersion = 1;

        // Check if there is an active linkage or processing status for this document
        Optional<ReferralResumeLinkageEntity> linkageOpt = referralResumeLinkageRepository
                .findByCandidateUserIdAndDocumentId(request.getCandidateUserId(), docId)
                .stream().findFirst();

        ResumeProcessingIntegrationStatus processingStatus = linkageOpt.map(ReferralResumeLinkageEntity::getProcessingStatus)
                .orElse(ResumeProcessingIntegrationStatus.NOT_REQUESTED);

        return executeRuleEvaluation(
                null,
                request.getCandidateUserId(),
                request.getCompanyId(),
                request.getJobId(),
                request.getCampaignId(),
                docId,
                docVersion,
                effectivePolicy,
                processingStatus,
                linkageOpt.orElse(null),
                null,
                request.getTriggerSource() != null ? request.getTriggerSource() : ValidationTriggerSource.SUBMISSION_PREFLIGHT
        );
    }

    @Override
    @Transactional
    public ResumeCompletenessValidationDto evaluateSubmissionCompleteness(Long referralSubmissionId, ValidationTriggerSource triggerSource, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + referralSubmissionId));

        verifyAccess(submission, principal);

        CompletenessPolicyDto effectivePolicy = policyService.resolveEffectivePolicy(
                submission.getCompanyId(), submission.getJobId(), submission.getCampaignId()
        );

        Optional<ReferralResumeLinkageEntity> linkageOpt = referralResumeLinkageRepository
                .findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(referralSubmissionId);

        Long candidateUserId = submission.getCandidateUserId() != null ? submission.getCandidateUserId() : 0L;
        Long documentId = linkageOpt.map(ReferralResumeLinkageEntity::getDocumentId).orElse(null);
        Integer resumeVersion = linkageOpt.map(ReferralResumeLinkageEntity::getResumeVersion).orElse(1);

        ResumeProcessingStatusDto processingStatusDto = null;
        ExtractedResumeProfileDto extractedProfile = null;

        if (documentId != null) {
            try {
                processingStatusDto = resumeIntelligenceService.getReferralResumeStatus(referralSubmissionId, principal);
            } catch (Exception e) {
                log.warn("Could not retrieve resume processing status for submission {}: {}", referralSubmissionId, e.getMessage());
            }

            if (processingStatusDto != null && processingStatusDto.getStatus() == ResumeProcessingIntegrationStatus.COMPLETED) {
                try {
                    extractedProfile = resumeIntelligenceService.getReferralResumeProfile(referralSubmissionId, principal);
                } catch (Exception e) {
                    log.warn("Could not retrieve extracted resume profile for submission {}: {}", referralSubmissionId, e.getMessage());
                }
            }
        }

        ResumeProcessingIntegrationStatus processingStatus = processingStatusDto != null && processingStatusDto.getStatus() != null
                ? processingStatusDto.getStatus()
                : (linkageOpt.map(ReferralResumeLinkageEntity::getProcessingStatus).orElse(ResumeProcessingIntegrationStatus.NOT_REQUESTED));

        return executeRuleEvaluation(
                referralSubmissionId,
                candidateUserId,
                submission.getCompanyId(),
                submission.getJobId(),
                submission.getCampaignId(),
                documentId,
                resumeVersion,
                effectivePolicy,
                processingStatus,
                linkageOpt.orElse(null),
                extractedProfile,
                triggerSource != null ? triggerSource : ValidationTriggerSource.SUBMISSION_PREFLIGHT
        );
    }

    private ResumeCompletenessValidationDto executeRuleEvaluation(
            Long submissionId,
            Long candidateUserId,
            Long companyId,
            Long jobId,
            Long campaignId,
            Long documentId,
            Integer resumeVersion,
            CompletenessPolicyDto policy,
            ResumeProcessingIntegrationStatus processingStatus,
            ReferralResumeLinkageEntity linkage,
            ExtractedResumeProfileDto profile,
            ValidationTriggerSource triggerSource
    ) {
        List<RuleValidationResultDto> ruleResults = new ArrayList<>();
        int passedCount = 0;
        int failedCount = 0;
        int warningCount = 0;
        int blockingFailures = 0;

        ResumeCompletenessStatus completenessStatus;
        CompletenessEligibilityStatus eligibilityStatus;

        // If no document uploaded at all
        if (documentId == null) {
            completenessStatus = ResumeCompletenessStatus.INCOMPLETE;
            eligibilityStatus = CompletenessEligibilityStatus.INELIGIBLE;
            blockingFailures++;
            failedCount++;

            ruleResults.add(RuleValidationResultDto.builder()
                    .ruleCode("RESUME_UPLOADED")
                    .ruleName("Resume File Present")
                    .severity(CompletenessRuleSeverity.BLOCKING)
                    .outcome(CompletenessRuleOutcome.FAIL)
                    .fieldName("documentId")
                    .expectedCondition("Document must be attached")
                    .actualValue("None")
                    .remediationGuidance("Please attach a valid resume document to proceed with the referral.")
                    .evaluatedAt(LocalDateTime.now())
                    .build());
        } else if (processingStatus == ResumeProcessingIntegrationStatus.PENDING ||
                   processingStatus == ResumeProcessingIntegrationStatus.PROCESSING ||
                   processingStatus == ResumeProcessingIntegrationStatus.RETRY_PENDING ||
                   processingStatus == ResumeProcessingIntegrationStatus.NOT_REQUESTED) {
            // Processing is in-flight: do NOT mark fields as missing
            completenessStatus = ResumeCompletenessStatus.PENDING;
            eligibilityStatus = CompletenessEligibilityStatus.PENDING;

            ruleResults.add(RuleValidationResultDto.builder()
                    .ruleCode("RESUME_UPLOADED")
                    .ruleName("Resume File Present")
                    .severity(CompletenessRuleSeverity.BLOCKING)
                    .outcome(CompletenessRuleOutcome.PASS)
                    .fieldName("documentId")
                    .actualValue("Document #" + documentId)
                    .expectedCondition("Document attached")
                    .evaluatedAt(LocalDateTime.now())
                    .build());

            ruleResults.add(RuleValidationResultDto.builder()
                    .ruleCode("PROCESSING_COMPLETED")
                    .ruleName("Resume Processing Succeeded")
                    .severity(CompletenessRuleSeverity.BLOCKING)
                    .outcome(CompletenessRuleOutcome.UNKNOWN)
                    .fieldName("processingStatus")
                    .actualValue(processingStatus.name())
                    .expectedCondition("Status == COMPLETED")
                    .remediationGuidance("Resume extraction is currently in progress. Eligibility gating will be determined once parsing finishes.")
                    .evaluatedAt(LocalDateTime.now())
                    .build());
            passedCount = 1;
        } else if (processingStatus == ResumeProcessingIntegrationStatus.FAILED) {
            // Processing failed fatally: safe error state
            completenessStatus = ResumeCompletenessStatus.ERROR;
            eligibilityStatus = CompletenessEligibilityStatus.REQUIRES_REVIEW;
            blockingFailures++;
            failedCount++;

            ruleResults.add(RuleValidationResultDto.builder()
                    .ruleCode("RESUME_UPLOADED")
                    .ruleName("Resume File Present")
                    .severity(CompletenessRuleSeverity.BLOCKING)
                    .outcome(CompletenessRuleOutcome.PASS)
                    .fieldName("documentId")
                    .actualValue("Document #" + documentId)
                    .evaluatedAt(LocalDateTime.now())
                    .build());
            passedCount++;

            ruleResults.add(RuleValidationResultDto.builder()
                    .ruleCode("PROCESSING_COMPLETED")
                    .ruleName("Resume Processing Succeeded")
                    .severity(CompletenessRuleSeverity.BLOCKING)
                    .outcome(CompletenessRuleOutcome.FAIL)
                    .fieldName("processingStatus")
                    .actualValue("FAILED: " + (linkage != null && linkage.getFailureReason() != null ? linkage.getFailureReason() : "Parser error"))
                    .expectedCondition("Status == COMPLETED")
                    .remediationGuidance("Resume text extraction encountered a parsing error. Please upload a clear PDF or DOCX file, or request manual recruiter review.")
                    .evaluatedAt(LocalDateTime.now())
                    .build());
        } else {
            // Processing COMPLETED: evaluate each rule in the policy
            List<CompletenessRuleConfigDto> rules = policy.getRules();
            if (rules == null || rules.isEmpty()) {
                // If no rules, default to pass
                completenessStatus = ResumeCompletenessStatus.COMPLETE;
                eligibilityStatus = CompletenessEligibilityStatus.ELIGIBLE;
            } else {
                for (CompletenessRuleConfigDto rule : rules) {
                    if (rule.getEnabled() == null || !rule.getEnabled()) {
                        continue;
                    }

                    RuleValidationResultDto result = evaluateSingleRule(rule, profile, documentId);
                    ruleResults.add(result);

                    if (result.getOutcome() == CompletenessRuleOutcome.PASS) {
                        passedCount++;
                    } else if (result.getOutcome() == CompletenessRuleOutcome.WARNING) {
                        warningCount++;
                        if (result.getSeverity() == CompletenessRuleSeverity.BLOCKING) {
                            blockingFailures++;
                        }
                    } else if (result.getOutcome() == CompletenessRuleOutcome.FAIL) {
                        failedCount++;
                        if (result.getSeverity() == CompletenessRuleSeverity.BLOCKING) {
                            blockingFailures++;
                        }
                    }
                }

                if (blockingFailures > 0) {
                    completenessStatus = ResumeCompletenessStatus.INCOMPLETE;
                    eligibilityStatus = CompletenessEligibilityStatus.INELIGIBLE;
                } else {
                    completenessStatus = ResumeCompletenessStatus.COMPLETE;
                    eligibilityStatus = CompletenessEligibilityStatus.ELIGIBLE;
                }
            }
        }

        // Deprecate previous current validation if any
        if (submissionId != null) {
            validationRepository.findFirstByReferralSubmissionIdAndIsCurrentTrue(submissionId)
                    .ifPresent(existing -> {
                        existing.setIsCurrent(false);
                        validationRepository.save(existing);
                    });
        }

        String validationRef = "VAL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        ReferralResumeValidationEntity validation = ReferralResumeValidationEntity.builder()
                .validationReference(validationRef)
                .referralSubmissionId(submissionId)
                .candidateUserId(candidateUserId)
                .companyId(companyId)
                .jobId(jobId)
                .campaignId(campaignId)
                .documentId(documentId != null ? documentId : 0L)
                .resumeVersion(resumeVersion != null ? resumeVersion : 1)
                .policyId(policy.getId() != null ? policy.getId() : 1L)
                .policyVersion(policy.getActiveVersion() != null ? policy.getActiveVersion() : 1)
                .completenessStatus(completenessStatus)
                .eligibilityStatus(eligibilityStatus)
                .passedRulesCount(passedCount)
                .failedRulesCount(failedCount)
                .warningRulesCount(warningCount)
                .blockingFailuresCount(blockingFailures)
                .isCurrent(true)
                .isStale(false)
                .triggerSource(triggerSource)
                .evaluatedAt(LocalDateTime.now())
                .build();

        ReferralResumeValidationEntity savedValidation = validationRepository.save(validation);

        // Save rule results
        List<ReferralResumeValidationRuleResultEntity> resultEntities = new ArrayList<>();
        for (RuleValidationResultDto r : ruleResults) {
            ReferralResumeValidationRuleResultEntity entity = ReferralResumeValidationRuleResultEntity.builder()
                    .validationId(savedValidation.getId())
                    .ruleCode(r.getRuleCode())
                    .ruleName(r.getRuleName())
                    .severity(r.getSeverity())
                    .outcome(r.getOutcome())
                    .fieldName(r.getFieldName())
                    .remediationGuidance(r.getRemediationGuidance())
                    .actualValue(r.getActualValue())
                    .expectedCondition(r.getExpectedCondition())
                    .evaluatedAt(LocalDateTime.now())
                    .build();
            resultEntities.add(entity);
        }
        ruleResultRepository.saveAll(resultEntities);

        log.info("Evaluated completeness for submission {} [status={}, eligibility={}, blocking={}]",
                submissionId, completenessStatus, eligibilityStatus, blockingFailures);

        return mapToValidationDto(savedValidation, policy.getName(), ruleResults);
    }

    private RuleValidationResultDto evaluateSingleRule(CompletenessRuleConfigDto rule, ExtractedResumeProfileDto profile, Long documentId) {
        String code = rule.getRuleCode();
        CompletenessRuleSeverity severity = rule.getSeverity() != null ? rule.getSeverity() : CompletenessRuleSeverity.BLOCKING;
        String name = rule.getRuleName() != null ? rule.getRuleName() : code;
        String guidance = rule.getRemediationGuidance();

        RuleValidationResultDto.RuleValidationResultDtoBuilder builder = RuleValidationResultDto.builder()
                .ruleCode(code)
                .ruleName(name)
                .severity(severity)
                .fieldName(rule.getFieldName())
                .remediationGuidance(guidance)
                .evaluatedAt(LocalDateTime.now());

        if ("RESUME_UPLOADED".equalsIgnoreCase(code)) {
            boolean hasDoc = documentId != null;
            return builder
                    .expectedCondition("Document attached")
                    .actualValue(hasDoc ? "Document #" + documentId : "None")
                    .outcome(hasDoc ? CompletenessRuleOutcome.PASS : CompletenessRuleOutcome.FAIL)
                    .build();
        }

        if ("PROCESSING_COMPLETED".equalsIgnoreCase(code)) {
            return builder
                    .expectedCondition("Processing status COMPLETED")
                    .actualValue("COMPLETED")
                    .outcome(CompletenessRuleOutcome.PASS)
                    .build();
        }

        if (profile == null) {
            return builder
                    .expectedCondition("Extracted profile present")
                    .actualValue("Null profile")
                    .outcome(severity == CompletenessRuleSeverity.BLOCKING ? CompletenessRuleOutcome.FAIL : CompletenessRuleOutcome.WARNING)
                    .build();
        }

        switch (code.toUpperCase()) {
            case "CANDIDATE_NAME_REQUIRED": {
                boolean hasName = profile.getFullName() != null && !profile.getFullName().trim().isEmpty();
                return builder
                        .expectedCondition("Candidate full name non-empty")
                        .actualValue(profile.getFullName())
                        .outcome(hasName ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "EMAIL_REQUIRED": {
                boolean hasEmail = profile.getEmail() != null && !profile.getEmail().trim().isEmpty() && profile.getEmail().contains("@");
                return builder
                        .expectedCondition("Valid candidate email present")
                        .actualValue(profile.getEmail())
                        .outcome(hasEmail ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "PHONE_REQUIRED": {
                boolean hasPhone = profile.getPhone() != null && !profile.getPhone().trim().isEmpty();
                return builder
                        .expectedCondition("Candidate phone number present")
                        .actualValue(profile.getPhone())
                        .outcome(hasPhone ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "SUMMARY_REQUIRED": {
                boolean hasSummary = profile.getSummary() != null && !profile.getSummary().trim().isEmpty();
                return builder
                        .expectedCondition("Professional summary present")
                        .actualValue(hasSummary ? (profile.getSummary().length() > 50 ? profile.getSummary().substring(0, 50) + "..." : profile.getSummary()) : "Empty")
                        .outcome(hasSummary ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "EXPERIENCE_REQUIRED": {
                int min = rule.getMinCount() != null ? rule.getMinCount() : 1;
                int actualCount = profile.getWorkExperiences() != null ? profile.getWorkExperiences().size() : 0;
                boolean pass = actualCount >= min;
                return builder
                        .expectedCondition("At least " + min + " work experience entry(s)")
                        .actualValue(actualCount + " experience entries")
                        .outcome(pass ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "EDUCATION_REQUIRED": {
                int min = rule.getMinCount() != null ? rule.getMinCount() : 1;
                int actualCount = profile.getQualifications() != null ? profile.getQualifications().size() : 0;
                boolean pass = actualCount >= min;
                return builder
                        .expectedCondition("At least " + min + " education/qualification entry(s)")
                        .actualValue(actualCount + " qualification entries")
                        .outcome(pass ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "SKILLS_REQUIRED": {
                int min = rule.getMinCount() != null ? rule.getMinCount() : 1;
                int actualCount = profile.getSkills() != null ? profile.getSkills().size() : 0;
                boolean pass = actualCount >= min;
                return builder
                        .expectedCondition("At least " + min + " canonical skills identified")
                        .actualValue(actualCount + " skills")
                        .outcome(pass ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            case "MINIMUM_QUALITY_SCORE": {
                int threshold = rule.getThreshold() != null ? rule.getThreshold() : 50;
                Double actualScore = profile.getQualityScore();
                boolean pass = actualScore != null && actualScore >= threshold;
                return builder
                        .expectedCondition("Quality score >= " + threshold)
                        .actualValue(actualScore != null ? String.valueOf(actualScore) : "N/A")
                        .outcome(pass ? CompletenessRuleOutcome.PASS : resolveFailureOutcome(severity))
                        .build();
            }
            default: {
                return builder
                        .expectedCondition("Rule configured")
                        .actualValue("Evaluated")
                        .outcome(CompletenessRuleOutcome.PASS)
                        .build();
            }
        }
    }

    private CompletenessRuleOutcome resolveFailureOutcome(CompletenessRuleSeverity severity) {
        if (severity == CompletenessRuleSeverity.BLOCKING) {
            return CompletenessRuleOutcome.FAIL;
        } else if (severity == CompletenessRuleSeverity.WARNING) {
            return CompletenessRuleOutcome.WARNING;
        }
        return CompletenessRuleOutcome.PASS;
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeCompletenessValidationDto getCurrentValidation(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + referralSubmissionId));

        verifyAccess(submission, principal);

        Optional<ReferralResumeValidationEntity> valOpt = validationRepository.findFirstByReferralSubmissionIdAndIsCurrentTrue(referralSubmissionId);
        if (valOpt.isEmpty() || Boolean.TRUE.equals(valOpt.get().getIsStale())) {
            // Need re-evaluation
            return evaluateSubmissionCompleteness(referralSubmissionId, ValidationTriggerSource.CANDIDATE_RECHECK, principal);
        }

        ReferralResumeValidationEntity validation = valOpt.get();
        List<ReferralResumeValidationRuleResultEntity> results = ruleResultRepository.findByValidationIdOrderByIdAsc(validation.getId());
        List<RuleValidationResultDto> ruleDtos = results.stream().map(this::mapRuleResultToDto).toList();

        String policyName = policyRepository.findById(validation.getPolicyId())
                .map(ReferralResumeCompletenessPolicyEntity::getName)
                .orElse("Policy #" + validation.getPolicyId());

        return mapToValidationDto(validation, policyName, ruleDtos);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeCompletenessValidationDto getValidationByReference(String validationReference, UserPrincipal principal) {
        ReferralResumeValidationEntity validation = validationRepository.findByValidationReference(validationReference)
                .orElseThrow(() -> new ReferralNotFoundException("Validation record not found with reference: " + validationReference));

        if (validation.getReferralSubmissionId() != null) {
            ReferralSubmissionEntity submission = referralSubmissionRepository.findById(validation.getReferralSubmissionId())
                    .orElse(null);
            if (submission != null) {
                verifyAccess(submission, principal);
            }
        } else {
            verifyCandidateOrAdmin(validation.getCandidateUserId(), principal);
        }

        List<ReferralResumeValidationRuleResultEntity> results = ruleResultRepository.findByValidationIdOrderByIdAsc(validation.getId());
        List<RuleValidationResultDto> ruleDtos = results.stream().map(this::mapRuleResultToDto).toList();

        String policyName = policyRepository.findById(validation.getPolicyId())
                .map(ReferralResumeCompletenessPolicyEntity::getName)
                .orElse("Policy #" + validation.getPolicyId());

        return mapToValidationDto(validation, policyName, ruleDtos);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeCompletenessValidationDto> getValidationHistory(Long referralSubmissionId, UserPrincipal principal) {
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralSubmissionId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + referralSubmissionId));

        verifyAccess(submission, principal);

        List<ReferralResumeValidationEntity> validations = validationRepository.findByReferralSubmissionIdOrderByEvaluatedAtDesc(referralSubmissionId);
        List<ResumeCompletenessValidationDto> dtoList = new ArrayList<>();

        for (ReferralResumeValidationEntity val : validations) {
            List<ReferralResumeValidationRuleResultEntity> results = ruleResultRepository.findByValidationIdOrderByIdAsc(val.getId());
            List<RuleValidationResultDto> ruleDtos = results.stream().map(this::mapRuleResultToDto).toList();
            String policyName = policyRepository.findById(val.getPolicyId())
                    .map(ReferralResumeCompletenessPolicyEntity::getName)
                    .orElse("Policy #" + val.getPolicyId());
            dtoList.add(mapToValidationDto(val, policyName, ruleDtos));
        }

        return dtoList;
    }

    @Override
    @Transactional(readOnly = true)
    public CompletenessRemediationDto getRemediationGuidance(Long referralSubmissionId, UserPrincipal principal) {
        ResumeCompletenessValidationDto validation = getCurrentValidation(referralSubmissionId, principal);

        List<CompletenessRemediationDto.RemediationItemDto> blocking = new ArrayList<>();
        List<CompletenessRemediationDto.RemediationItemDto> warnings = new ArrayList<>();
        List<CompletenessRemediationDto.RemediationItemDto> informational = new ArrayList<>();

        for (RuleValidationResultDto r : validation.getRuleResults()) {
            if (r.getOutcome() == CompletenessRuleOutcome.FAIL) {
                blocking.add(CompletenessRemediationDto.RemediationItemDto.builder()
                        .ruleCode(r.getRuleCode())
                        .ruleName(r.getRuleName())
                        .severity(r.getSeverity())
                        .fieldName(r.getFieldName())
                        .guidance(r.getRemediationGuidance())
                        .expectedCondition(r.getExpectedCondition())
                        .actualValue(r.getActualValue())
                        .build());
            } else if (r.getOutcome() == CompletenessRuleOutcome.WARNING) {
                warnings.add(CompletenessRemediationDto.RemediationItemDto.builder()
                        .ruleCode(r.getRuleCode())
                        .ruleName(r.getRuleName())
                        .severity(r.getSeverity())
                        .fieldName(r.getFieldName())
                        .guidance(r.getRemediationGuidance())
                        .expectedCondition(r.getExpectedCondition())
                        .actualValue(r.getActualValue())
                        .build());
            } else if (r.getSeverity() == CompletenessRuleSeverity.INFORMATIONAL) {
                informational.add(CompletenessRemediationDto.RemediationItemDto.builder()
                        .ruleCode(r.getRuleCode())
                        .ruleName(r.getRuleName())
                        .severity(r.getSeverity())
                        .fieldName(r.getFieldName())
                        .guidance(r.getRemediationGuidance())
                        .expectedCondition(r.getExpectedCondition())
                        .actualValue(r.getActualValue())
                        .build());
            }
        }

        boolean canSubmit = validation.getEligibilityStatus() == CompletenessEligibilityStatus.ELIGIBLE;
        String summary;
        if (canSubmit) {
            summary = "Resume meets all required eligibility criteria for referral submission.";
        } else if (validation.getCompletenessStatus() == ResumeCompletenessStatus.PENDING) {
            summary = "Resume processing is in progress. Please check back shortly.";
        } else if (validation.getCompletenessStatus() == ResumeCompletenessStatus.ERROR) {
            summary = "Resume parsing encountered an error. Please re-upload or ask a recruiter for review.";
        } else {
            summary = "Resume is missing " + blocking.size() + " required fields to be eligible for referral submission.";
        }

        return CompletenessRemediationDto.builder()
                .referralSubmissionId(referralSubmissionId)
                .candidateUserId(validation.getCandidateUserId())
                .documentId(validation.getDocumentId())
                .completenessStatus(validation.getCompletenessStatus())
                .eligibilityStatus(validation.getEligibilityStatus())
                .canSubmitReferral(canSubmit)
                .summaryMessage(summary)
                .blockingIssues(blocking)
                .warnings(warnings)
                .informational(informational)
                .build();
    }

    @Override
    @Transactional
    public void invalidateStaleValidations(Long candidateUserId, Long documentId) {
        if (candidateUserId == null && documentId == null) return;
        validationRepository.findFirstByCandidateUserIdAndDocumentIdAndIsCurrentTrue(candidateUserId, documentId)
                .ifPresent(v -> {
                    v.setIsStale(true);
                    validationRepository.save(v);
                    log.info("Marked validation {} stale due to updated candidate resume doc {}", v.getValidationReference(), documentId);
                });
    }

    private ResumeCompletenessValidationDto mapToValidationDto(ReferralResumeValidationEntity val, String policyName, List<RuleValidationResultDto> rules) {
        return ResumeCompletenessValidationDto.builder()
                .id(val.getId())
                .validationReference(val.getValidationReference())
                .referralSubmissionId(val.getReferralSubmissionId())
                .candidateUserId(val.getCandidateUserId())
                .companyId(val.getCompanyId())
                .jobId(val.getJobId())
                .campaignId(val.getCampaignId())
                .documentId(val.getDocumentId())
                .resumeVersion(val.getResumeVersion())
                .policyId(val.getPolicyId())
                .policyVersion(val.getPolicyVersion())
                .policyName(policyName)
                .completenessStatus(val.getCompletenessStatus())
                .eligibilityStatus(val.getEligibilityStatus())
                .passedRulesCount(val.getPassedRulesCount())
                .failedRulesCount(val.getFailedRulesCount())
                .warningRulesCount(val.getWarningRulesCount())
                .blockingFailuresCount(val.getBlockingFailuresCount())
                .isCurrent(val.getIsCurrent())
                .isStale(val.getIsStale())
                .triggerSource(val.getTriggerSource())
                .ruleResults(rules != null ? rules : Collections.emptyList())
                .evaluatedAt(val.getEvaluatedAt())
                .build();
    }

    private RuleValidationResultDto mapRuleResultToDto(ReferralResumeValidationRuleResultEntity entity) {
        return RuleValidationResultDto.builder()
                .ruleCode(entity.getRuleCode())
                .ruleName(entity.getRuleName())
                .severity(entity.getSeverity())
                .outcome(entity.getOutcome())
                .fieldName(entity.getFieldName())
                .remediationGuidance(entity.getRemediationGuidance())
                .actualValue(entity.getActualValue())
                .expectedCondition(entity.getExpectedCondition())
                .evaluatedAt(entity.getEvaluatedAt())
                .build();
    }

    private void verifyAccess(ReferralSubmissionEntity submission, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;

        // Recruiter for company
        if (isRecruiterForCompany(submission.getCompanyId(), principal)) return;

        // Referrer
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(principal.getId())) return;

        // Candidate
        if (submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId())) return;
        if (submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail())) return;

        throw new ReferralAccessDeniedException("User is not authorized to access resume completeness validation for this referral");
    }

    private void verifyCandidateOrAdmin(Long candidateUserId, UserPrincipal principal) {
        if (principal == null) return;
        if (isAdmin(principal)) return;
        if (candidateUserId != null && candidateUserId.equals(principal.getId())) return;
        if (isRecruiter(principal)) return;

        throw new ReferralAccessDeniedException("User is not authorized to evaluate resume completeness");
    }

    private boolean isAdmin(UserPrincipal principal) {
        if (principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN"));
    }

    private boolean isRecruiter(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }

    private boolean isRecruiterForCompany(Long companyId, UserPrincipal principal) {
        if (principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_RECRUITER") || a.equals("ROLE_COMPANY_ADMIN") || a.equals("ROLE_HIRING_MANAGER"));
    }
}

