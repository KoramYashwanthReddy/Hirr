package com.hyrrapp.modules.referral.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.linking.dto.*;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageConflictEntity;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageHistoryEntity;
import com.hyrrapp.modules.referral.linking.model.*;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageConflictRepository;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageHistoryRepository;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.linking.service.impl.ReferralApplicationLinkingServiceImpl;
import com.hyrrapp.modules.referral.repository.ReferralAttributionRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30: Candidate Application Attribution & Recruitment Record Linking Service Tests")
class ReferralApplicationLinkingServiceTest {

    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;

    @Mock
    private ReferralApplicationLinkageConflictRepository conflictRepository;

    @Mock
    private ReferralApplicationLinkageHistoryRepository historyRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralAttributionRepository attributionRepository;

    @Mock
    private ObjectProvider<ReferralResumeCompletenessService> completenessServiceProvider;

    @Mock
    private ReferralResumeCompletenessService completenessService;

    private ObjectMapper objectMapper;
    private ReferralApplicationLinkingServiceImpl linkingService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal referrerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal strangerPrincipal;

    private ReferralSubmissionEntity sampleSubmission;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        linkingService = new ReferralApplicationLinkingServiceImpl(
                linkageRepository,
                conflictRepository,
                historyRepository,
                jobApplicationRepository,
                referralSubmissionRepository,
                attributionRepository,
                completenessServiceProvider,
                objectMapper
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

        strangerPrincipal = UserPrincipal.builder()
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
                .build();

        sampleApplication = JobApplication.builder()
                .id(501L)
                .companyId(10L)
                .jobId(20L)
                .userId(3L)
                .companyName("Acme Corp")
                .jobTitle("Senior Engineer")
                .candidateEmailSnapshot("candidate@example.com")
                .candidateNameSnapshot("Jane Doe")
                .resumeDocumentId(201L)
                .build();

        lenient().when(completenessServiceProvider.getIfAvailable()).thenReturn(completenessService);
        lenient().when(linkageRepository.save(any(ReferralApplicationLinkageEntity.class))).thenAnswer(i -> {
            ReferralApplicationLinkageEntity entity = i.getArgument(0);
            if (entity.getId() == null) entity.setId(888L);
            return entity;
        });
        lenient().when(conflictRepository.save(any(ReferralApplicationLinkageConflictEntity.class))).thenAnswer(i -> {
            ReferralApplicationLinkageConflictEntity entity = i.getArgument(0);
            if (entity.getId() == null) entity.setId(999L);
            return entity;
        });
        lenient().when(historyRepository.save(any(ReferralApplicationLinkageHistoryEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Scenario A: Valid referred application links authoritatively with provenance preserved")
    void testScenarioA_ValidReferredApplication_LinksSuccessfully() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L)).thenReturn(Optional.empty());

        ResumeCompletenessValidationDto completenessDto = ResumeCompletenessValidationDto.builder()
                .id(77L)
                .eligibilityStatus(CompletenessEligibilityStatus.ELIGIBLE)
                .isStale(false)
                .build();
        when(completenessService.getCurrentValidation(101L, candidatePrincipal)).thenReturn(completenessDto);

        LinkReferralApplicationRequest req = LinkReferralApplicationRequest.builder()
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .attributionSource(LinkageAttributionSource.APPLICATION_SUBMISSION)
                .notes("Referred candidate application link")
                .build();

        ReferralApplicationLinkageDto result = linkingService.linkReferralToApplication(req, candidatePrincipal);

        assertNotNull(result);
        assertEquals(101L, result.getReferralSubmissionId());
        assertEquals(501L, result.getJobApplicationId());
        assertEquals(10L, result.getCompanyId());
        assertEquals(20L, result.getJobId());
        assertEquals(3L, result.getCandidateUserId());
        assertEquals(4L, result.getReferrerUserId());
        assertEquals(LinkageStatus.LINKED, result.getLinkageStatus());
        assertTrue(result.getIsAuthoritative());

        verify(referralSubmissionRepository, times(1)).save(sampleSubmission);
        assertEquals(501L, sampleSubmission.getJobApplicationId());
        verify(historyRepository, times(1)).save(any(ReferralApplicationLinkageHistoryEntity.class));
    }

    @Test
    @DisplayName("Scenario B: Direct application without referral proceeds cleanly without inventing referral")
    void testScenarioB_DirectApplication_NoReferralInvented() {
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L)).thenReturn(Optional.empty());
        when(referralSubmissionRepository.findByCompanyIdAndCandidateUserIdAndJobId(10L, 3L, 20L)).thenReturn(Optional.empty());
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));
        when(referralSubmissionRepository.findByCompanyIdAndCandidateEmailAndJobId(10L, "candidate@example.com", 20L)).thenReturn(Optional.empty());

        ReferralApplicationLinkageDto autoLinked = linkingService.linkOnApplicationSubmission(501L, 3L, 10L, 20L, null);

        assertNull(autoLinked);
        verify(linkageRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario C: Duplicate application event delivered twice returns existing linkage idempotently")
    void testScenarioC_DuplicateApplicationEvent_Idempotent() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        ReferralApplicationLinkageEntity existingLinkage = ReferralApplicationLinkageEntity.builder()
                .id(888L)
                .linkageReference("LNK-EXISTING-123")
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .companyId(10L)
                .jobId(20L)
                .candidateUserId(3L)
                .referrerUserId(4L)
                .isAuthoritative(true)
                .linkageStatus(LinkageStatus.LINKED)
                .build();

        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L))
                .thenReturn(Optional.of(existingLinkage));

        LinkReferralApplicationRequest req = LinkReferralApplicationRequest.builder()
                .referralSubmissionId(101L)
                .jobApplicationId(501L)
                .build();

        ReferralApplicationLinkageDto result = linkingService.linkReferralToApplication(req, candidatePrincipal);

        assertNotNull(result);
        assertEquals("LNK-EXISTING-123", result.getLinkageReference());
        verify(linkageRepository, never()).save(argThat(l -> l.getId() == null));
    }

    @Test
    @DisplayName("Scenario D: Candidate mismatch rejects linkage deterministically")
    void testScenarioD_CandidateMismatch_Rejected() {
        JobApplication mismatchApplication = JobApplication.builder()
                .id(502L)
                .companyId(10L)
                .jobId(20L)
                .userId(88L) // Different candidate ID
                .candidateEmailSnapshot("other@example.com")
                .build();

        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(502L)).thenReturn(Optional.of(mismatchApplication));

        LinkageValidationResultDto validation = linkingService.validateLinkage(101L, 502L, recruiterPrincipal);

        assertFalse(validation.isValid());
        assertEquals(LinkageValidationCode.CANDIDATE_MISMATCH, validation.getValidationCode());
    }

    @Test
    @DisplayName("Scenario E: Job mismatch rejects linkage deterministically")
    void testScenarioE_JobMismatch_Rejected() {
        JobApplication jobMismatchApp = JobApplication.builder()
                .id(503L)
                .companyId(10L)
                .jobId(999L) // Different job ID
                .userId(3L)
                .candidateEmailSnapshot("candidate@example.com")
                .build();

        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(503L)).thenReturn(Optional.of(jobMismatchApp));

        LinkageValidationResultDto validation = linkingService.validateLinkage(101L, 503L, recruiterPrincipal);

        assertFalse(validation.isValid());
        assertEquals(LinkageValidationCode.JOB_MISMATCH, validation.getValidationCode());
    }

    @Test
    @DisplayName("Scenario F: Conflicting attribution attempts record conflict and preserve original attribution")
    void testScenarioF_AttributionConflict_PreservesOriginalAndRecordsConflict() {
        when(referralSubmissionRepository.findById(102L)).thenReturn(Optional.of(
                ReferralSubmissionEntity.builder()
                        .id(102L)
                        .companyId(10L)
                        .jobId(20L)
                        .referrerUserId(9L) // Different competing referrer
                        .candidateUserId(3L)
                        .candidateEmail("candidate@example.com")
                        .build()
        ));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        ReferralApplicationLinkageEntity existingLinkage = ReferralApplicationLinkageEntity.builder()
                .id(888L)
                .linkageReference("LNK-ORIGINAL-777")
                .referralSubmissionId(101L) // Original referrer 4
                .jobApplicationId(501L)
                .companyId(10L)
                .jobId(20L)
                .candidateUserId(3L)
                .referrerUserId(4L)
                .isAuthoritative(true)
                .linkageStatus(LinkageStatus.LINKED)
                .build();

        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L))
                .thenReturn(Optional.of(existingLinkage));

        LinkReferralApplicationRequest req = LinkReferralApplicationRequest.builder()
                .referralSubmissionId(102L) // Competing referral
                .jobApplicationId(501L)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                linkingService.linkReferralToApplication(req, recruiterPrincipal)
        );

        assertTrue(ex.getMessage().contains("Attribution conflict"));
        verify(conflictRepository, times(1)).save(any(ReferralApplicationLinkageConflictEntity.class));
        assertTrue(existingLinkage.getIsAuthoritative());
    }

    @Test
    @DisplayName("Scenario H: Unmet Module 29 completeness eligibility gate rejects linkage")
    void testScenarioH_EligibilityUnmet_Rejected() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        ResumeCompletenessValidationDto ineligible = ResumeCompletenessValidationDto.builder()
                .id(77L)
                .eligibilityStatus(CompletenessEligibilityStatus.INELIGIBLE)
                .blockingFailuresCount(2)
                .build();
        when(completenessService.getCurrentValidation(101L, candidatePrincipal)).thenReturn(ineligible);

        LinkageValidationResultDto validation = linkingService.validateLinkage(101L, 501L, candidatePrincipal);

        assertFalse(validation.isValid());
        assertEquals(LinkageValidationCode.RESUME_ELIGIBILITY_GATE_UNMET, validation.getValidationCode());
    }

    @Test
    @DisplayName("Scenario J: Unauthorized user cannot establish linkage")
    void testScenarioJ_UnauthorizedLinkage_AccessDenied() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        assertThrows(ReferralAccessDeniedException.class, () ->
                linkingService.validateLinkage(101L, 501L, strangerPrincipal)
        );
    }

    @Test
    @DisplayName("Scenario K: Authorized conflict resolution updates conflict and supersedes old linkage")
    void testScenarioK_ConflictResolution_ReassignsAuthoritatively() {
        ReferralApplicationLinkageEntity oldLinkage = ReferralApplicationLinkageEntity.builder()
                .id(888L)
                .linkageReference("LNK-OLD-111")
                .jobApplicationId(501L)
                .isAuthoritative(true)
                .linkageStatus(LinkageStatus.LINKED)
                .build();

        ReferralApplicationLinkageConflictEntity conflict = ReferralApplicationLinkageConflictEntity.builder()
                .id(55L)
                .conflictReference("CNF-123456")
                .jobApplicationId(501L)
                .companyId(10L)
                .existingLinkageId(888L)
                .competingReferralSubmissionId(102L)
                .conflictStatus(LinkageConflictStatus.PENDING_REVIEW)
                .build();

        when(conflictRepository.findById(55L)).thenReturn(Optional.of(conflict));
        when(linkageRepository.findById(888L)).thenReturn(Optional.of(oldLinkage));

        ReferralSubmissionEntity competingSub = ReferralSubmissionEntity.builder()
                .id(102L)
                .companyId(10L)
                .jobId(20L)
                .referrerUserId(9L)
                .candidateUserId(3L)
                .build();
        when(referralSubmissionRepository.findById(102L)).thenReturn(Optional.of(competingSub));
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(sampleApplication));

        ResolveLinkageConflictRequest req = ResolveLinkageConflictRequest.builder()
                .resolutionDecision(LinkageResolutionDecision.REASSIGN_TO_COMPETING)
                .resolutionReason("Verified competing referrer was genuine first touch")
                .build();

        ReferralApplicationLinkageDto resolved = linkingService.resolveLinkageConflict(55L, req, recruiterPrincipal);

        assertNotNull(resolved);
        assertEquals(LinkageConflictStatus.RESOLVED_REASSIGNED, conflict.getConflictStatus());
        assertFalse(oldLinkage.getIsAuthoritative());
        assertEquals(LinkageStatus.SUPERSEDED, oldLinkage.getLinkageStatus());
        verify(historyRepository, atLeast(2)).save(any(ReferralApplicationLinkageHistoryEntity.class));
    }

    @Test
    @DisplayName("Scenario L: Cross-company and unauthorized access is rejected")
    void testScenarioL_CrossCompanyAccess_AccessDenied() {
        JobApplication otherCompanyApp = JobApplication.builder()
                .id(599L)
                .companyId(999L) // Different company
                .userId(30L)
                .candidateEmailSnapshot("other@example.com")
                .build();

        when(jobApplicationRepository.findById(599L)).thenReturn(Optional.of(otherCompanyApp));

        // Stranger without recruiter or candidate access is rejected
        assertThrows(ReferralAccessDeniedException.class, () ->
                linkingService.getApplicationAttribution(599L, strangerPrincipal)
        );

        // Recruiter from Company 5 attempting to access Company 999 is rejected
        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(5L)
                .userId(2L)
                .userEmail("recruiter@acme.com")
                .build());
        try {
            assertThrows(ReferralAccessDeniedException.class, () ->
                    linkingService.getApplicationAttribution(599L, recruiterPrincipal)
            );
        } finally {
            TenantContextHolder.clear();
        }
    }
}

