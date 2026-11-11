package com.hyrrapp.modules.referral.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.*;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyVersionEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationEntity;
import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationRuleResultEntity;
import com.hyrrapp.modules.referral.completeness.model.*;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeCompletenessPolicyRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeCompletenessPolicyVersionRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeValidationRepository;
import com.hyrrapp.modules.referral.completeness.repository.ReferralResumeValidationRuleResultRepository;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessPolicyService;
import com.hyrrapp.modules.referral.completeness.service.impl.ReferralResumeCompletenessPolicyServiceImpl;
import com.hyrrapp.modules.referral.completeness.service.impl.ReferralResumeCompletenessServiceImpl;
import com.hyrrapp.modules.referral.dto.ExtractedResumeProfileDto;
import com.hyrrapp.modules.referral.dto.NormalizedSkillDto;
import com.hyrrapp.modules.referral.dto.ResumeProcessingStatusDto;
import com.hyrrapp.modules.referral.entity.ReferralResumeLinkageEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import com.hyrrapp.modules.referral.repository.ReferralResumeLinkageRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 29: Referral Resume Completeness Validation & Eligibility Gate Service Tests")
class ReferralResumeCompletenessServiceTest {

    @Mock
    private ReferralResumeValidationRepository validationRepository;

    @Mock
    private ReferralResumeValidationRuleResultRepository ruleResultRepository;

    @Mock
    private ReferralResumeCompletenessPolicyRepository policyRepository;

    @Mock
    private ReferralResumeCompletenessPolicyVersionRepository policyVersionRepository;

    @Mock
    private ReferralResumeIntelligenceService resumeIntelligenceService;

    @Mock
    private ReferralResumeLinkageRepository referralResumeLinkageRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    private ObjectMapper objectMapper;
    private ReferralResumeCompletenessPolicyServiceImpl policyService;
    private ReferralResumeCompletenessServiceImpl completenessService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal referrerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal unauthorizedPrincipal;

    private ReferralSubmissionEntity sampleSubmission;
    private ReferralResumeLinkageEntity sampleLinkage;
    private ReferralResumeCompletenessPolicyEntity platformPolicy;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        policyService = new ReferralResumeCompletenessPolicyServiceImpl(policyRepository, policyVersionRepository, objectMapper);
        completenessService = new ReferralResumeCompletenessServiceImpl(
                validationRepository,
                ruleResultRepository,
                policyRepository,
                policyService,
                resumeIntelligenceService,
                referralResumeLinkageRepository,
                referralSubmissionRepository,
                userDocumentRepository
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .role(Role.ADMIN)
                .build();
        recruiterPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("recruiter@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .role(Role.USER)
                .build();
        candidatePrincipal = UserPrincipal.builder()
                .id(3L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .role(Role.USER)
                .build();
        referrerPrincipal = UserPrincipal.builder()
                .id(4L)
                .email("referrer@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .role(Role.USER)
                .build();
        unauthorizedPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("stranger@other.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .role(Role.USER)
                .build();

        sampleSubmission = ReferralSubmissionEntity.builder()
                .id(101L)
                .companyId(10L)
                .jobId(20L)
                .campaignId(30L)
                .referrerUserId(4L)
                .candidateUserId(3L)
                .candidateEmail("candidate@example.com")
                .candidateFirstName("Jane")
                .candidateLastName("Doe")
                .submittedAt(LocalDateTime.now())
                .build();

        sampleLinkage = ReferralResumeLinkageEntity.builder()
                .id(501L)
                .referralSubmissionId(101L)
                .candidateUserId(3L)
                .companyId(10L)
                .jobId(20L)
                .documentId(201L)
                .resumeVersion(1)
                .processingStatus(ResumeProcessingIntegrationStatus.COMPLETED)
                .qualityScore(85.0)
                .canonicalSkillsCount(5)
                .isActive(true)
                .build();

        String baselineRules = "[" +
                "{\"ruleCode\":\"RESUME_UPLOADED\",\"ruleName\":\"Resume File Present\",\"severity\":\"BLOCKING\",\"enabled\":true}," +
                "{\"ruleCode\":\"PROCESSING_COMPLETED\",\"ruleName\":\"Resume Processing Succeeded\",\"severity\":\"BLOCKING\",\"enabled\":true}," +
                "{\"ruleCode\":\"CANDIDATE_NAME_REQUIRED\",\"ruleName\":\"Candidate Full Name Available\",\"severity\":\"BLOCKING\",\"enabled\":true,\"fieldName\":\"fullName\"}," +
                "{\"ruleCode\":\"EMAIL_REQUIRED\",\"ruleName\":\"Candidate Email Address Present\",\"severity\":\"BLOCKING\",\"enabled\":true,\"fieldName\":\"email\"}," +
                "{\"ruleCode\":\"PHONE_REQUIRED\",\"ruleName\":\"Candidate Phone Number Present\",\"severity\":\"WARNING\",\"enabled\":true,\"fieldName\":\"phone\"}," +
                "{\"ruleCode\":\"SUMMARY_REQUIRED\",\"ruleName\":\"Professional Summary Present\",\"severity\":\"INFORMATIONAL\",\"enabled\":true,\"fieldName\":\"summary\"}," +
                "{\"ruleCode\":\"EXPERIENCE_REQUIRED\",\"ruleName\":\"Work Experience Records\",\"severity\":\"WARNING\",\"enabled\":true,\"fieldName\":\"workExperiences\",\"minCount\":1}," +
                "{\"ruleCode\":\"EDUCATION_REQUIRED\",\"ruleName\":\"Education or Qualification Records\",\"severity\":\"WARNING\",\"enabled\":true,\"fieldName\":\"qualifications\",\"minCount\":1}," +
                "{\"ruleCode\":\"SKILLS_REQUIRED\",\"ruleName\":\"Extracted Canonical Skills\",\"severity\":\"BLOCKING\",\"enabled\":true,\"fieldName\":\"skills\",\"minCount\":1}," +
                "{\"ruleCode\":\"MINIMUM_QUALITY_SCORE\",\"ruleName\":\"Resume Quality Threshold\",\"severity\":\"WARNING\",\"enabled\":true,\"threshold\":50}" +
                "]";

        platformPolicy = ReferralResumeCompletenessPolicyEntity.builder()
                .id(1L)
                .policyCode("POLICY_PLATFORM_DEFAULT")
                .name("Platform Default Completeness Policy")
                .scope(CompletenessPolicyScope.PLATFORM_DEFAULT)
                .activeVersion(1)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig(baselineRules)
                .build();

        lenient().when(policyRepository.findFirstByScopeAndStatus(eq(CompletenessPolicyScope.PLATFORM_DEFAULT), eq(CompletenessPolicyStatus.ACTIVE)))
                .thenReturn(Optional.of(platformPolicy));
        lenient().when(policyRepository.findById(1L)).thenReturn(Optional.of(platformPolicy));

        lenient().when(validationRepository.save(any(ReferralResumeValidationEntity.class))).thenAnswer(invocation -> {
            ReferralResumeValidationEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(777L);
            return entity;
        });

        lenient().when(ruleResultRepository.saveAll(anyIterable())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Scenario A: Complete profile passing all blocking and warning rules -> COMPLETE & ELIGIBLE")
    void testScenarioA_CompleteProfile_Eligible() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeProcessingStatusDto statusDto = ResumeProcessingStatusDto.builder()
                .submissionId(101L)
                .status(ResumeProcessingIntegrationStatus.COMPLETED)
                .progressPercentage(100)
                .build();
        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal)).thenReturn(statusDto);

        ExtractedResumeProfileDto profile = ExtractedResumeProfileDto.builder()
                .submissionId(101L)
                .candidateUserId(3L)
                .documentId(201L)
                .fullName("Jane Doe")
                .email("jane.doe@example.com")
                .phone("+1-555-0199")
                .summary("Experienced Java developer.")
                .qualityScore(85.0)
                .workExperiences(List.of(Map.of("company", "TechCorp", "title", "Engineer")))
                .qualifications(List.of(Map.of("degree", "B.S. CS")))
                .skills(List.of(NormalizedSkillDto.builder().name("Java").build()))
                .build();
        when(resumeIntelligenceService.getReferralResumeProfile(101L, candidatePrincipal)).thenReturn(profile);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertNotNull(result);
        assertEquals(ResumeCompletenessStatus.COMPLETE, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.ELIGIBLE, result.getEligibilityStatus());
        assertEquals(0, result.getBlockingFailuresCount());
        assertTrue(result.getPassedRulesCount() >= 8);
    }

    @Test
    @DisplayName("Scenario B: Missing candidate name (blocking failure) -> INCOMPLETE & INELIGIBLE")
    void testScenarioB_MissingCandidateName_Ineligible() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal))
                .thenReturn(ResumeProcessingStatusDto.builder().status(ResumeProcessingIntegrationStatus.COMPLETED).build());

        ExtractedResumeProfileDto profile = ExtractedResumeProfileDto.builder()
                .submissionId(101L)
                .fullName(null) // MISSING NAME
                .email("jane.doe@example.com")
                .phone("+1-555-0199")
                .qualityScore(80.0)
                .workExperiences(List.of(Map.of("title", "Dev")))
                .qualifications(List.of(Map.of("degree", "BS")))
                .skills(List.of(NormalizedSkillDto.builder().name("Java").build()))
                .build();
        when(resumeIntelligenceService.getReferralResumeProfile(101L, candidatePrincipal)).thenReturn(profile);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertNotNull(result);
        assertEquals(ResumeCompletenessStatus.INCOMPLETE, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.INELIGIBLE, result.getEligibilityStatus());
        assertTrue(result.getBlockingFailuresCount() >= 1);

        boolean nameFailed = result.getRuleResults().stream()
                .anyMatch(r -> "CANDIDATE_NAME_REQUIRED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.FAIL);
        assertTrue(nameFailed);
    }

    @Test
    @DisplayName("Scenario C: Missing skills (blocking failure) -> INCOMPLETE & INELIGIBLE")
    void testScenarioC_MissingSkills_Ineligible() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal))
                .thenReturn(ResumeProcessingStatusDto.builder().status(ResumeProcessingIntegrationStatus.COMPLETED).build());

        ExtractedResumeProfileDto profile = ExtractedResumeProfileDto.builder()
                .submissionId(101L)
                .fullName("Jane Doe")
                .email("jane.doe@example.com")
                .phone("+1-555-0199")
                .qualityScore(75.0)
                .workExperiences(List.of(Map.of("title", "Dev")))
                .qualifications(List.of(Map.of("degree", "BS")))
                .skills(Collections.emptyList()) // NO SKILLS
                .build();
        when(resumeIntelligenceService.getReferralResumeProfile(101L, candidatePrincipal)).thenReturn(profile);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertEquals(ResumeCompletenessStatus.INCOMPLETE, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.INELIGIBLE, result.getEligibilityStatus());

        boolean skillsFailed = result.getRuleResults().stream()
                .anyMatch(r -> "SKILLS_REQUIRED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.FAIL);
        assertTrue(skillsFailed);
    }

    @Test
    @DisplayName("Scenario D: Missing phone number (warning rule only) -> COMPLETE & ELIGIBLE with warning count recorded")
    void testScenarioD_MissingPhone_WarningOnly_Eligible() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal))
                .thenReturn(ResumeProcessingStatusDto.builder().status(ResumeProcessingIntegrationStatus.COMPLETED).build());

        ExtractedResumeProfileDto profile = ExtractedResumeProfileDto.builder()
                .submissionId(101L)
                .fullName("Jane Doe")
                .email("jane.doe@example.com")
                .phone(null) // NO PHONE (Severity = WARNING)
                .qualityScore(85.0)
                .workExperiences(List.of(Map.of("title", "Dev")))
                .qualifications(List.of(Map.of("degree", "BS")))
                .skills(List.of(NormalizedSkillDto.builder().name("Java").build()))
                .build();
        when(resumeIntelligenceService.getReferralResumeProfile(101L, candidatePrincipal)).thenReturn(profile);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertEquals(ResumeCompletenessStatus.COMPLETE, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.ELIGIBLE, result.getEligibilityStatus());
        assertEquals(0, result.getBlockingFailuresCount());
        assertTrue(result.getWarningRulesCount() >= 1);

        boolean phoneWarning = result.getRuleResults().stream()
                .anyMatch(r -> "PHONE_REQUIRED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.WARNING);
        assertTrue(phoneWarning);
    }

    @Test
    @DisplayName("Scenario E: In-progress resume processing (PENDING/PROCESSING) -> PENDING & PENDING (fields not marked missing)")
    void testScenarioE_InProgressProcessing_PendingState() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeProcessingStatusDto statusDto = ResumeProcessingStatusDto.builder()
                .submissionId(101L)
                .status(ResumeProcessingIntegrationStatus.PROCESSING)
                .progressPercentage(45)
                .currentStage("EXTRACTION")
                .build();
        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal)).thenReturn(statusDto);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertEquals(ResumeCompletenessStatus.PENDING, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.PENDING, result.getEligibilityStatus());
        assertEquals(0, result.getBlockingFailuresCount());

        boolean processingPending = result.getRuleResults().stream()
                .anyMatch(r -> "PROCESSING_COMPLETED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.UNKNOWN);
        assertTrue(processingPending);
    }

    @Test
    @DisplayName("Scenario F: Parsing fatal failure (FAILED) -> ERROR & REQUIRES_REVIEW with remediation guidance")
    void testScenarioF_ParsingFailed_ErrorState() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        sampleLinkage.setProcessingStatus(ResumeProcessingIntegrationStatus.FAILED);
        sampleLinkage.setFailureReason("Corrupted PDF streams");
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeProcessingStatusDto statusDto = ResumeProcessingStatusDto.builder()
                .submissionId(101L)
                .status(ResumeProcessingIntegrationStatus.FAILED)
                .failureReason("Corrupted PDF streams")
                .canRetry(true)
                .build();
        when(resumeIntelligenceService.getReferralResumeStatus(101L, candidatePrincipal)).thenReturn(statusDto);

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertEquals(ResumeCompletenessStatus.ERROR, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.REQUIRES_REVIEW, result.getEligibilityStatus());
        assertTrue(result.getBlockingFailuresCount() >= 1);

        boolean fatalFailureLogged = result.getRuleResults().stream()
                .anyMatch(r -> "PROCESSING_COMPLETED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.FAIL);
        assertTrue(fatalFailureLogged);
    }

    @Test
    @DisplayName("Scenario G: No resume document attached -> INCOMPLETE & INELIGIBLE")
    void testScenarioG_NoResumeDocument_Ineligible() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(101L))
                .thenReturn(Optional.empty());

        ResumeCompletenessValidationDto result = completenessService.evaluateSubmissionCompleteness(
                101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, candidatePrincipal
        );

        assertEquals(ResumeCompletenessStatus.INCOMPLETE, result.getCompletenessStatus());
        assertEquals(CompletenessEligibilityStatus.INELIGIBLE, result.getEligibilityStatus());

        boolean uploadFailed = result.getRuleResults().stream()
                .anyMatch(r -> "RESUME_UPLOADED".equals(r.getRuleCode()) && r.getOutcome() == CompletenessRuleOutcome.FAIL);
        assertTrue(uploadFailed);
    }

    @Test
    @DisplayName("Scenario H: Hierarchical policy precedence resolution: JOB > CAMPAIGN > COMPANY > PLATFORM_DEFAULT")
    void testScenarioH_HierarchicalPrecedence() {
        ReferralResumeCompletenessPolicyEntity companyPolicy = ReferralResumeCompletenessPolicyEntity.builder()
                .id(10L)
                .policyCode("POLICY_COMPANY_10")
                .scope(CompletenessPolicyScope.COMPANY)
                .companyId(10L)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig("[]")
                .build();

        ReferralResumeCompletenessPolicyEntity campaignPolicy = ReferralResumeCompletenessPolicyEntity.builder()
                .id(20L)
                .policyCode("POLICY_CAMPAIGN_30")
                .scope(CompletenessPolicyScope.CAMPAIGN)
                .campaignId(30L)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig("[]")
                .build();

        ReferralResumeCompletenessPolicyEntity jobPolicy = ReferralResumeCompletenessPolicyEntity.builder()
                .id(30L)
                .policyCode("POLICY_JOB_20")
                .scope(CompletenessPolicyScope.JOB)
                .jobId(20L)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig("[]")
                .build();

        // Level 1: Job scope overrides Campaign and Company
        when(policyRepository.findFirstByJobIdAndStatus(20L, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(jobPolicy));
        CompletenessPolicyDto resJob = policyService.resolveEffectivePolicy(10L, 20L, 30L);
        assertEquals("POLICY_JOB_20", resJob.getPolicyCode());

        // Level 2: When no Job policy, Campaign overrides Company
        when(policyRepository.findFirstByJobIdAndStatus(20L, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(policyRepository.findFirstByCampaignIdAndStatus(30L, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(campaignPolicy));
        CompletenessPolicyDto resCampaign = policyService.resolveEffectivePolicy(10L, 20L, 30L);
        assertEquals("POLICY_CAMPAIGN_30", resCampaign.getPolicyCode());

        // Level 3: When no Campaign policy, Company applies
        when(policyRepository.findFirstByCampaignIdAndStatus(30L, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(policyRepository.findFirstByCompanyIdAndScopeAndStatus(10L, CompletenessPolicyScope.COMPANY, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(companyPolicy));
        CompletenessPolicyDto resCompany = policyService.resolveEffectivePolicy(10L, 20L, 30L);
        assertEquals("POLICY_COMPANY_10", resCompany.getPolicyCode());

        // Level 4: When no Company policy, Platform Default applies
        when(policyRepository.findFirstByCompanyIdAndScopeAndStatus(10L, CompletenessPolicyScope.COMPANY, CompletenessPolicyStatus.ACTIVE))
                .thenReturn(Optional.empty());
        CompletenessPolicyDto resDefault = policyService.resolveEffectivePolicy(10L, 20L, 30L);
        assertEquals("POLICY_PLATFORM_DEFAULT", resDefault.getPolicyCode());
    }

    @Test
    @DisplayName("Scenario I: Policy update creates immutable version snapshot (v1 -> v2)")
    void testScenarioI_PolicyVersioning() {
        ReferralResumeCompletenessPolicyEntity existing = ReferralResumeCompletenessPolicyEntity.builder()
                .id(50L)
                .policyCode("POLICY_CUSTOM")
                .name("Custom Policy")
                .scope(CompletenessPolicyScope.COMPANY)
                .companyId(10L)
                .activeVersion(1)
                .status(CompletenessPolicyStatus.ACTIVE)
                .rulesConfig("[{\"ruleCode\":\"EMAIL_REQUIRED\",\"enabled\":true}]")
                .build();

        when(policyRepository.findById(50L)).thenReturn(Optional.of(existing));
        when(policyRepository.save(any(ReferralResumeCompletenessPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        UpdateCompletenessPolicyRequest req = UpdateCompletenessPolicyRequest.builder()
                .changeSummary("Added name requirement")
                .rules(List.of(
                        CompletenessRuleConfigDto.builder().ruleCode("EMAIL_REQUIRED").enabled(true).build(),
                        CompletenessRuleConfigDto.builder().ruleCode("CANDIDATE_NAME_REQUIRED").enabled(true).build()
                ))
                .build();

        CompletenessPolicyDto updated = policyService.updatePolicy(50L, req, adminPrincipal);

        assertNotNull(updated);
        assertEquals(2, updated.getActiveVersion());
        verify(policyVersionRepository, times(1)).save(any(ReferralResumeCompletenessPolicyVersionEntity.class));
    }

    @Test
    @DisplayName("Scenario J: Stale-result invalidation when candidate updates resume document")
    void testScenarioJ_StaleResultInvalidation() {
        ReferralResumeValidationEntity activeVal = ReferralResumeValidationEntity.builder()
                .id(888L)
                .validationReference("VAL-123456789012")
                .candidateUserId(3L)
                .documentId(201L)
                .isCurrent(true)
                .isStale(false)
                .build();

        when(validationRepository.findFirstByCandidateUserIdAndDocumentIdAndIsCurrentTrue(3L, 201L))
                .thenReturn(Optional.of(activeVal));

        completenessService.invalidateStaleValidations(3L, 201L);

        assertTrue(activeVal.getIsStale());
        verify(validationRepository, times(1)).save(activeVal);
    }

    @Test
    @DisplayName("Scenario K: Remediation guidance synthesis with canSubmitReferral gating")
    void testScenarioK_RemediationGuidanceGating() {
        ReferralResumeValidationEntity currentVal = ReferralResumeValidationEntity.builder()
                .id(777L)
                .referralSubmissionId(101L)
                .candidateUserId(3L)
                .companyId(10L)
                .policyId(1L)
                .completenessStatus(ResumeCompletenessStatus.INCOMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.INELIGIBLE)
                .isCurrent(true)
                .isStale(false)
                .build();

        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(validationRepository.findFirstByReferralSubmissionIdAndIsCurrentTrue(101L))
                .thenReturn(Optional.of(currentVal));

        ReferralResumeValidationRuleResultEntity failRule = ReferralResumeValidationRuleResultEntity.builder()
                .ruleCode("SKILLS_REQUIRED")
                .ruleName("Extracted Canonical Skills")
                .severity(CompletenessRuleSeverity.BLOCKING)
                .outcome(CompletenessRuleOutcome.FAIL)
                .remediationGuidance("Add at least 1 technical skill.")
                .build();

        ReferralResumeValidationRuleResultEntity warnRule = ReferralResumeValidationRuleResultEntity.builder()
                .ruleCode("PHONE_REQUIRED")
                .ruleName("Phone Number")
                .severity(CompletenessRuleSeverity.WARNING)
                .outcome(CompletenessRuleOutcome.WARNING)
                .remediationGuidance("Add phone number.")
                .build();

        when(ruleResultRepository.findByValidationIdOrderByIdAsc(777L))
                .thenReturn(List.of(failRule, warnRule));

        CompletenessRemediationDto remediation = completenessService.getRemediationGuidance(101L, candidatePrincipal);

        assertNotNull(remediation);
        assertFalse(remediation.isCanSubmitReferral());
        assertEquals(1, remediation.getBlockingIssues().size());
        assertEquals("SKILLS_REQUIRED", remediation.getBlockingIssues().get(0).getRuleCode());
        assertEquals(1, remediation.getWarnings().size());
        assertEquals("PHONE_REQUIRED", remediation.getWarnings().get(0).getRuleCode());
    }

    @Test
    @DisplayName("Scenario L: Tenant isolation and unauthorized access rejection")
    void testScenarioL_TenantIsolation_UnauthorizedAccess() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        assertThrows(ReferralAccessDeniedException.class, () ->
                completenessService.evaluateSubmissionCompleteness(101L, ValidationTriggerSource.SUBMISSION_PREFLIGHT, unauthorizedPrincipal)
        );

        assertThrows(ReferralAccessDeniedException.class, () ->
                completenessService.getCurrentValidation(101L, unauthorizedPrincipal)
        );
    }
}

