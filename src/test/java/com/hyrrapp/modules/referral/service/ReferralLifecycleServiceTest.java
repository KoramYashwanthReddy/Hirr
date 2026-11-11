package com.hyrrapp.modules.referral.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.model.ResumeCompletenessStatus;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.dto.*;
import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.lifecycle.model.*;
import com.hyrrapp.modules.referral.lifecycle.registry.ReferralTransitionRegistry;
import com.hyrrapp.modules.referral.lifecycle.repository.ReferralLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecyclePrerequisiteEvaluator;
import com.hyrrapp.modules.referral.lifecycle.service.impl.ReferralLifecycleServiceImpl;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.model.ReferralStatus;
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
@DisplayName("Module 31: Referral Lifecycle State Machine Service Tests")
class ReferralLifecycleServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralLifecycleHistoryRepository historyRepository;

    @Mock
    private ObjectProvider<ReferralResumeCompletenessService> completenessServiceProvider;

    @Mock
    private ReferralResumeCompletenessService completenessService;

    @Mock
    private ObjectProvider<ReferralApplicationLinkageRepository> linkageRepositoryProvider;

    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;

    @Mock
    private ObjectProvider<JobApplicationRepository> jobApplicationRepositoryProvider;

    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    private ReferralTransitionRegistry transitionRegistry;
    private ReferralLifecyclePrerequisiteEvaluator prerequisiteEvaluator;
    private ObjectMapper objectMapper;
    private ReferralLifecycleServiceImpl lifecycleService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal referrerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal strangerPrincipal;

    private ReferralSubmissionEntity sampleSubmission;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        transitionRegistry = new ReferralTransitionRegistry();

        lenient().when(completenessServiceProvider.getIfAvailable()).thenReturn(completenessService);
        lenient().when(linkageRepositoryProvider.getIfAvailable()).thenReturn(linkageRepository);

        prerequisiteEvaluator = new ReferralLifecyclePrerequisiteEvaluator(
                completenessServiceProvider,
                linkageRepositoryProvider,
                jobApplicationRepositoryProvider
        );

        lifecycleService = new ReferralLifecycleServiceImpl(
                referralSubmissionRepository,
                historyRepository,
                transitionRegistry,
                prerequisiteEvaluator,
                outboxServiceProvider,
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
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE"), new SimpleGrantedAuthority("ROLE_USER")))
                .role(Role.USER)
                .build();

        referrerPrincipal = UserPrincipal.builder()
                .id(4L)
                .email("referrer@acme.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_REFERRER"), new SimpleGrantedAuthority("ROLE_USER")))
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
                .companyId(5L)
                .jobId(20L)
                .campaignId(1L)
                .referrerUserId(4L)
                .candidateUserId(3L)
                .candidateEmail("candidate@example.com")
                .candidateFirstName("Alice")
                .candidateLastName("Candidate")
                .submissionStatus(ReferralStatus.SUBMITTED)
                .lifecycleStatus(ReferralLifecycleState.SUBMITTED)
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("Scenario A: Valid transition updates state and creates history record")
    void testScenarioA_ValidTransition_Success() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralSubmissionRepository.save(any(ReferralSubmissionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .expectedVersion(0L)
                .reason("Accepted by candidate")
                .build();

        ReferralTransitionResultDto result = lifecycleService.executeTransition(101L, request, candidatePrincipal);

        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals(ReferralLifecycleState.SUBMITTED, result.getPreviousState());
        assertEquals(ReferralLifecycleState.CANDIDATE_ACCEPTED, result.getNewState());
        assertEquals(1L, result.getVersion());

        verify(historyRepository, times(1)).save(any(ReferralLifecycleHistoryEntity.class));
        verify(referralSubmissionRepository, times(1)).save(sampleSubmission);
        assertEquals(ReferralLifecycleState.CANDIDATE_ACCEPTED, sampleSubmission.getLifecycleStatus());
        assertEquals(ReferralStatus.ACCEPTED, sampleSubmission.getSubmissionStatus());
    }

    @Test
    @DisplayName("Scenario B: Invalid transition skipping mandatory states is rejected")
    void testScenarioB_InvalidTransition_Rejected() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_COMPLETE) // Cannot complete directly from SUBMITTED
                .reason("Skipping recruitment")
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                lifecycleService.executeTransition(101L, request, recruiterPrincipal)
        );

        assertTrue(ex.getMessage().contains("No transition TR_COMPLETE is registered from state SUBMITTED"));
        verify(referralSubmissionRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario C: Resume completeness eligibility failure blocks TR_MARK_ELIGIBLE")
    void testScenarioC_ResumeIneligible_BlocksTransition() {
        sampleSubmission.setLifecycleStatus(ReferralLifecycleState.ELIGIBILITY_PENDING);
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ResumeCompletenessValidationDto failDto = ResumeCompletenessValidationDto.builder()
                .completenessStatus(ResumeCompletenessStatus.INCOMPLETE)
                .eligibilityStatus(CompletenessEligibilityStatus.INELIGIBLE)
                .build();
        when(completenessService.getCurrentValidation(101L, null)).thenReturn(failDto);

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_MARK_ELIGIBLE)
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                lifecycleService.executeTransition(101L, request, recruiterPrincipal)
        );

        assertEquals("RESUME_ELIGIBILITY_GATE_UNMET", ex.getErrorCode());
        assertTrue(ex.getMessage().contains("INELIGIBLE"));
    }

    @Test
    @DisplayName("Scenario D: Missing linked job application blocks TR_START_RECRUITMENT")
    void testScenarioD_MissingApplicationLinkage_BlocksTransition() {
        sampleSubmission.setLifecycleStatus(ReferralLifecycleState.ELIGIBLE);
        sampleSubmission.setJobApplicationId(null);
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(linkageRepository.findFirstByReferralSubmissionIdAndIsAuthoritativeTrue(101L)).thenReturn(Optional.empty());

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_START_RECRUITMENT)
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                lifecycleService.executeTransition(101L, request, recruiterPrincipal)
        );

        assertEquals("APPLICATION_NOT_LINKED", ex.getErrorCode());
    }

    @Test
    @DisplayName("Scenario E: Unauthorized actor role is rejected")
    void testScenarioE_UnauthorizedActor_AccessDenied() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        // Candidate attempting recruiter-only disqualification
        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_DISQUALIFY)
                .reason("Candidate trying to disqualify")
                .build();

        assertThrows(ReferralAccessDeniedException.class, () ->
                lifecycleService.executeTransition(101L, request, candidatePrincipal)
        );
    }

    @Test
    @DisplayName("Scenario F: Concurrent update with stale expected version is rejected")
    void testScenarioF_StaleVersion_ThrowsConflict() {
        sampleSubmission.setVersion(2L); // Current version is 2
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .expectedVersion(1L) // Client thought it was 1
                .build();

        ReferralConflictException ex = assertThrows(ReferralConflictException.class, () ->
                lifecycleService.executeTransition(101L, request, candidatePrincipal)
        );

        assertTrue(ex.getMessage().contains("concurrently"));
    }

    @Test
    @DisplayName("Scenario G: Duplicate idempotent request returns cached result")
    void testScenarioG_DuplicateIdempotentRequest_ReturnsCached() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ReferralLifecycleHistoryEntity cachedHistory = ReferralLifecycleHistoryEntity.builder()
                .id(10L)
                .referralSubmissionId(101L)
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .fromState(ReferralLifecycleState.SUBMITTED)
                .toState(ReferralLifecycleState.CANDIDATE_ACCEPTED)
                .occurredAt(LocalDateTime.now().minusMinutes(5))
                .correlationId("CORR-12345")
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        when(historyRepository.findByReferralSubmissionIdAndIdempotencyKey(101L, "IDEMP-KEY-999"))
                .thenReturn(Optional.of(cachedHistory));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        ReferralTransitionResultDto result = lifecycleService.executeTransition(101L, request, candidatePrincipal);

        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals("Idempotent duplicate request; returning prior transition result", result.getMessage());
        assertEquals(ReferralLifecycleState.CANDIDATE_ACCEPTED, result.getNewState());

        verify(referralSubmissionRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    @DisplayName("Scenario H: Terminal state cannot be transitioned through ordinary transition")
    void testScenarioH_TerminalState_Locked() {
        sampleSubmission.setLifecycleStatus(ReferralLifecycleState.DISQUALIFIED);
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                lifecycleService.executeTransition(101L, request, candidatePrincipal)
        );

        assertEquals("TERMINAL_STATE_LOCKED", ex.getErrorCode());
    }

    @Test
    @DisplayName("Scenario I: Transitions requiring reason fail when reason is missing")
    void testScenarioI_ReasonRequired_RejectedWhenMissing() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_DISQUALIFY)
                .reason("   ") // Blank
                .build();

        ReferralValidationException ex = assertThrows(ReferralValidationException.class, () ->
                lifecycleService.executeTransition(101L, request, recruiterPrincipal)
        );

        assertEquals("REASON_REQUIRED", ex.getErrorCode());
    }

    @Test
    @DisplayName("Scenario J: Cross-tenant recruiter access is rejected")
    void testScenarioJ_CrossTenant_AccessDenied() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        TenantContextHolder.setContext(TenantContextDescriptor.builder()
                .tenantId(999L) // Different company
                .userId(2L)
                .build());

        try {
            assertThrows(ReferralAccessDeniedException.class, () ->
                    lifecycleService.getLifecycleState(101L, recruiterPrincipal)
            );
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    @DisplayName("Scenario K: Administrator override reopens terminal state with mandatory reason")
    void testScenarioK_AdminOverride_ReopensTerminalState() {
        sampleSubmission.setLifecycleStatus(ReferralLifecycleState.DISQUALIFIED);
        sampleSubmission.setVersion(3L);
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));
        when(referralSubmissionRepository.save(any(ReferralSubmissionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AdminLifecycleOverrideRequest request = AdminLifecycleOverrideRequest.builder()
                .targetState(ReferralLifecycleState.ELIGIBLE)
                .reason("Legal dispute resolved; candidate reinstated")
                .expectedVersion(3L)
                .build();

        ReferralTransitionResultDto result = lifecycleService.executeAdminOverride(101L, request, adminPrincipal);

        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals(ReferralLifecycleState.DISQUALIFIED, result.getPreviousState());
        assertEquals(ReferralLifecycleState.ELIGIBLE, result.getNewState());
        assertEquals(4L, result.getVersion());

        verify(historyRepository, times(1)).save(any(ReferralLifecycleHistoryEntity.class));
        verify(referralSubmissionRepository, times(1)).save(sampleSubmission);
    }

    @Test
    @DisplayName("Scenario L: Available transitions returns permitted actions with prerequisite check")
    void testScenarioL_GetAvailableTransitions_ReturnsAdvisoryList() {
        when(referralSubmissionRepository.findById(101L)).thenReturn(Optional.of(sampleSubmission));

        List<AvailableTransitionDto> actions = lifecycleService.getAvailableTransitions(101L, candidatePrincipal);

        assertNotNull(actions);
        assertFalse(actions.isEmpty());
        assertTrue(actions.stream().anyMatch(a -> a.getTransitionId() == ReferralTransitionId.TR_CANDIDATE_ACCEPT));
    }
}

