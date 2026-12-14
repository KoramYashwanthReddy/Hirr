package com.hyrrapp.modules.velocity.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import org.springframework.web.server.ResponseStatusException;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityEnforcementEntity;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityEventEntity;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityPolicyEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityEnforcementRepository;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityEventRepository;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityPolicyRepository;
import com.hyrrapp.modules.velocity.service.impl.ReferralVelocityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 23: Referral Velocity Limiter & Automated Abuse Prevention Service Tests")
class ReferralVelocityServiceTest {

    @Mock
    private ReferralVelocityPolicyRepository policyRepository;

    @Mock
    private ReferralVelocityEventRepository eventRepository;

    @Mock
    private ReferralVelocityEnforcementRepository enforcementRepository;

    @Mock
    private ObjectProvider<CacheService> cacheServiceProvider;

    @Mock
    private CacheService cacheService;

    private ReferralVelocityServiceImpl velocityService;

    @BeforeEach
    void setUp() {
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(null); // use resilient in-memory bounded fallback
        velocityService = new ReferralVelocityServiceImpl(
                policyRepository,
                eventRepository,
                enforcementRepository,
                cacheServiceProvider
        );
    }

    @Test
    @DisplayName("Allows operation when within policy maxOperations limit")
    void shouldAllowWhenWithinLimit() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .id(1L)
                .policyCode("TEST_LINK_BURST")
                .policyName("Test Link Burst")
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(5)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .active(true)
                .build();

        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.REFERRAL_LINK_CREATE), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .actorId("usr-100")
                .build();

        VelocityDecisionDto decision = velocityService.checkVelocity(req);

        assertThat(decision.isAllowed()).isTrue();
        assertThat(decision.getAction()).isEqualTo(VelocityEnforcementAction.ALLOW);
        assertThat(decision.getObservedCount()).isEqualTo(1);
    }

    @Test
    void selfCheckConsumesOnlyAccountPolicyCounter() {
        ReferralVelocityPolicyEntity accountPolicy = ReferralVelocityPolicyEntity.builder()
                .policyCode("ACCOUNT_LIMIT").activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .scope(VelocityPolicyScope.PER_ACCOUNT).maxOperations(5).windowSeconds(60)
                .enforcementMode(VelocityEnforcementMode.ENFORCE).active(true).build();
        ReferralVelocityPolicyEntity globalPolicy = ReferralVelocityPolicyEntity.builder()
                .policyCode("GLOBAL_LIMIT").activityType(VelocityActivityType.REFERRAL_LINK_CREATE)
                .scope(VelocityPolicyScope.GLOBAL).maxOperations(5).windowSeconds(60)
                .enforcementMode(VelocityEnforcementMode.ENFORCE).active(true).build();
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.REFERRAL_LINK_CREATE), any()))
                .thenReturn(new ArrayList<>(List.of(accountPolicy, globalPolicy)));
        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.getString(any())).thenReturn(Optional.of("0"));
        when(cacheService.increment(any(), eq(1L), eq(60L))).thenReturn(1L);

        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_LINK_CREATE).actorId("usr-self").build();
        VelocityDecisionDto selfDecision = velocityService.checkSelfVelocity(request);
        assertThat(selfDecision.isAllowed()).isTrue();
        assertThat(selfDecision.getReason()).contains("shared policies are checked during the operation");
        verify(cacheService).getString(startsWith("ref:vel:v2:"));
        verify(cacheService, never()).increment(any(), anyLong(), anyLong());
        verify(eventRepository, never()).save(any());

        assertThat(velocityService.checkVelocity(request).isAllowed()).isTrue();
        verify(cacheService, times(2)).increment(startsWith("ref:vel:v2:"), eq(1L), eq(60L));
    }

    @Test
    @DisplayName("Throttles operation when activity exceeds maxOperations limit")
    void shouldThrottleWhenLimitExceeded() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .id(1L)
                .policyCode("TEST_SUBMISSION_LIMIT")
                .policyName("Test Submission Limit")
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(2)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .active(true)
                .build();

        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.REFERRAL_SUBMISSION), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .actorId("usr-throttled")
                .build();

        // 1st and 2nd should pass
        velocityService.checkVelocity(req);
        velocityService.checkVelocity(req);

        // 3rd should throttle
        VelocityDecisionDto decision = velocityService.checkVelocity(req);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getAction()).isEqualTo(VelocityEnforcementAction.THROTTLE);
        assertThat(decision.getObservedCount()).isEqualTo(3);
        verify(eventRepository, atLeastOnce()).save(any(ReferralVelocityEventEntity.class));
    }

    @Test
    @DisplayName("Temporarily blocks actor when TEMPORARILY_BLOCK policy is breached")
    void shouldTemporarilyBlockActorWhenPolicyBreached() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .id(2L)
                .policyCode("TEST_TOKEN_BRUTE_FORCE")
                .policyName("Token Brute Force Guard")
                .activityType(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT)
                .scope(VelocityPolicyScope.PER_ACCOUNT)
                .maxOperations(1)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                .blockDurationSeconds(900)
                .enforcementMode(VelocityEnforcementMode.ENFORCE)
                .active(true)
                .build();

        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT)
                .actorId("usr-bad-actor")
                .build();

        // 1st pass
        velocityService.checkVelocity(req);

        // 2nd breach triggers block
        VelocityDecisionDto decision = velocityService.checkVelocity(req);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getAction()).isEqualTo(VelocityEnforcementAction.TEMPORARILY_BLOCK);
        assertThat(decision.getBlockedUntil()).isNotNull();

        ArgumentCaptor<ReferralVelocityEnforcementEntity> captor = ArgumentCaptor.forClass(ReferralVelocityEnforcementEntity.class);
        verify(enforcementRepository).save(captor.capture());
        assertThat(captor.getValue().getActorId()).isEqualTo("usr-bad-actor");
        assertThat(captor.getValue().getActive()).isTrue();
    }

    @Test
    @DisplayName("Rejects immediately if actor already has an active enforcement block")
    void shouldRejectImmediatelyWhenActiveEnforcementExists() {
        ReferralVelocityEnforcementEntity existingBlock = ReferralVelocityEnforcementEntity.builder()
                .id(10L)
                .enforcementReference("ENF-XYZ12345")
                .actorId("usr-already-blocked")
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                .blockedAt(LocalDateTime.now().minusMinutes(5))
                .blockedUntil(LocalDateTime.now().plusMinutes(25))
                .active(true)
                .notes("Previous abuse block")
                .build();

        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(
                eq("usr-already-blocked"), isNull(), eq(VelocityActivityType.REFERRAL_SUBMISSION), any()))
                .thenReturn(Optional.of(existingBlock));

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .actorId("usr-already-blocked")
                .build();

        VelocityDecisionDto decision = velocityService.checkVelocity(req);

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getAction()).isEqualTo(VelocityEnforcementAction.TEMPORARILY_BLOCK);
        assertThat(decision.getReason()).contains("temporarily blocked");
        verifyNoInteractions(policyRepository);
    }

    @Test
    @DisplayName("Monitors and allows when policy is configured in MONITOR_ONLY mode")
    void shouldAllowAndLogWhenMonitorOnly() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .id(3L)
                .policyCode("TEST_MONITOR_POLICY")
                .policyName("Test Monitor Policy")
                .activityType(VelocityActivityType.CAMPAIGN_CREATE)
                .scope(VelocityPolicyScope.PER_COMPANY)
                .maxOperations(1)
                .windowSeconds(60)
                .action(VelocityEnforcementAction.THROTTLE)
                .enforcementMode(VelocityEnforcementMode.MONITOR_ONLY)
                .active(true)
                .build();

        when(enforcementRepository.findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.CAMPAIGN_CREATE), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));

        VelocityCheckRequest req = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.CAMPAIGN_CREATE)
                .actorId("usr-monitor")
                .companyId(10L)
                .build();

        velocityService.checkVelocity(req); // 1st
        VelocityDecisionDto decision = velocityService.checkVelocity(req); // 2nd (exceeds limit)

        assertThat(decision.isAllowed()).isTrue();
        verify(eventRepository, atLeastOnce()).save(any(ReferralVelocityEventEntity.class));
    }

    @Test
    @DisplayName("Releases active enforcement block manually with audit reason")
    void shouldReleaseActiveEnforcement() {
        ReferralVelocityEnforcementEntity enforcement = ReferralVelocityEnforcementEntity.builder()
                .id(50L)
                .enforcementReference("ENF-TEST-50")
                .actorId("usr-test")
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                .blockedAt(LocalDateTime.now().minusMinutes(10))
                .blockedUntil(LocalDateTime.now().plusMinutes(20))
                .active(true)
                .build();

        when(enforcementRepository.findById(50L)).thenReturn(Optional.of(enforcement));
        when(enforcementRepository.save(any(ReferralVelocityEnforcementEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReleaseEnforcementRequest req = ReleaseEnforcementRequest.builder()
                .reason("Legitimate recruiter confirmed high volume batch")
                .notes("Verified with HR leadership")
                .build();

        ReferralVelocityEnforcementDto result = velocityService.releaseEnforcement(50L, "superadmin@hyrrapp.com", req);

        assertThat(result.getActive()).isFalse();
        assertThat(result.getReleasedBy()).isEqualTo("superadmin@hyrrapp.com");
        assertThat(result.getReleaseReason()).isEqualTo("Legitimate recruiter confirmed high volume batch");
    }

    @Test
    @DisplayName("Aggregates velocity metrics properly")
    void shouldAggregateMetrics() {
        when(eventRepository.count()).thenReturn(100L);
        when(eventRepository.countByActionTaken(VelocityEnforcementAction.THROTTLE)).thenReturn(15L);
        when(eventRepository.countByActionTaken(VelocityEnforcementAction.TEMPORARILY_BLOCK)).thenReturn(5L);
        when(eventRepository.countByActionTaken(VelocityEnforcementAction.REFER_FOR_RISK_ASSESSMENT)).thenReturn(8L);
        when(enforcementRepository.countByActiveTrue()).thenReturn(3L);

        ReferralVelocityMetricsDto metrics = velocityService.getMetrics(null);

        assertThat(metrics.getTotalEvents()).isEqualTo(100L);
        assertThat(metrics.getThrottledEvents()).isEqualTo(15L);
        assertThat(metrics.getBlockedEvents()).isEqualTo(5L);
        assertThat(metrics.getRiskReferredEvents()).isEqualTo(8L);
        assertThat(metrics.getActiveEnforcements()).isEqualTo(3L);
        assertThat(metrics.getEventsByActivity()).isNotNull();
    }

    @Test
    void rejectsMissingActivityInsteadOfFailingOpen() {
        assertThatThrownBy(() -> velocityService.checkVelocity(null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> velocityService.checkVelocity(new VelocityCheckRequest()))
                .isInstanceOf(BadRequestException.class);
        verifyNoInteractions(policyRepository, enforcementRepository, eventRepository);
    }

    @Test
    void checksExistingBlocksWithinCompanyAndActivityOnly() {
        VelocityCheckRequest request = VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .actorId("actor-1").companyId(42L).build();
        when(policyRepository.findActivePoliciesForActivityAndCompany(VelocityActivityType.REFERRAL_SUBMISSION, 42L))
                .thenReturn(new ArrayList<>());

        assertThat(velocityService.checkVelocity(request).isAllowed()).isTrue();
        verify(enforcementRepository).findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(
                eq("actor-1"), eq(42L), eq(VelocityActivityType.REFERRAL_SUBMISSION), any());
    }

    @Test
    void failsClosedWhenDistributedCounterIsUnavailable() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .policyCode("FAIL_CLOSED").activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .scope(VelocityPolicyScope.PER_ACCOUNT).maxOperations(1).windowSeconds(60)
                .enforcementMode(VelocityEnforcementMode.ENFORCE).active(true).build();
        when(policyRepository.findActivePoliciesForActivityAndCompany(eq(VelocityActivityType.REFERRAL_SUBMISSION), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false);

        assertThatThrownBy(() -> velocityService.checkVelocity(VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION).actorId("actor-1").build()))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void selfCheckReportsLimitWithoutCreatingBlockOrEvent() {
        ReferralVelocityPolicyEntity policy = ReferralVelocityPolicyEntity.builder()
                .policyCode("SELF_BLOCK").activityType(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT)
                .scope(VelocityPolicyScope.PER_ACCOUNT).maxOperations(1).windowSeconds(60)
                .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                .enforcementMode(VelocityEnforcementMode.ENFORCE).active(true).build();
        when(policyRepository.findActivePoliciesForActivityAndCompany(
                eq(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT), any()))
                .thenReturn(new ArrayList<>(List.of(policy)));
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(true);
        when(cacheService.getString(any())).thenReturn(Optional.of("1"));

        VelocityDecisionDto decision = velocityService.checkSelfVelocity(VelocityCheckRequest.builder()
                .activityType(VelocityActivityType.REFERRAL_TOKEN_INVALID_ATTEMPT)
                .actorId("actor-1").build());

        assertThat(decision.isAllowed()).isFalse();
        assertThat(decision.getObservedCount()).isEqualTo(2);
        verify(cacheService, never()).increment(any(), anyLong(), anyLong());
        verify(enforcementRepository, never()).save(any());
        verify(eventRepository, never()).save(any());
    }

    @Test
    void scopesEveryMetricToRequestedCompany() {
        when(eventRepository.countByCompanyId(42L)).thenReturn(7L);
        when(eventRepository.countByCompanyIdAndActionTaken(42L, VelocityEnforcementAction.THROTTLE)).thenReturn(2L);
        when(enforcementRepository.countByCompanyIdAndActiveTrue(42L)).thenReturn(1L);
        lenient().when(eventRepository.countByCompanyIdAndActivityType(42L, VelocityActivityType.REFERRAL_SUBMISSION))
                .thenReturn(3L);

        ReferralVelocityMetricsDto metrics = velocityService.getMetrics(42L);
        assertThat(metrics.getTotalEvents()).isEqualTo(7L);
        assertThat(metrics.getThrottledEvents()).isEqualTo(2L);
        assertThat(metrics.getActiveEnforcements()).isEqualTo(1L);
        assertThat(metrics.getEventsByActivity().get("REFERRAL_SUBMISSION")).isEqualTo(3L);
        verify(eventRepository, never()).count();
        verify(enforcementRepository, never()).countByActiveTrue();
    }

    @Test
    void normalizesPolicyCodeBeforeDuplicateCheck() {
        when(policyRepository.findByPolicyCode("BURST_LIMIT"))
                .thenReturn(Optional.of(ReferralVelocityPolicyEntity.builder().policyCode("BURST_LIMIT").build()));
        CreateVelocityPolicyRequest request = CreateVelocityPolicyRequest.builder()
                .policyCode(" burst_limit ").policyName("Burst")
                .activityType(VelocityActivityType.REFERRAL_SUBMISSION)
                .scope(VelocityPolicyScope.PER_ACCOUNT).maxOperations(5).windowSeconds(60).build();

        assertThatThrownBy(() -> velocityService.createPolicy(request))
                .isInstanceOf(ResponseStatusException.class);
        verify(policyRepository, never()).save(any());
    }

    @Test
    void repeatedEnforcementReleasePreservesOriginalAudit() {
        ReferralVelocityEnforcementEntity released = ReferralVelocityEnforcementEntity.builder()
                .id(7L).active(false).releasedBy("original-admin")
                .releaseReason("Original investigation").build();
        when(enforcementRepository.findById(7L)).thenReturn(Optional.of(released));

        ReferralVelocityEnforcementDto response = velocityService.releaseEnforcement(7L, "later-admin",
                ReleaseEnforcementRequest.builder().reason("Different reason").build());
        assertThat(response.getReleasedBy()).isEqualTo("original-admin");
        assertThat(response.getReleaseReason()).isEqualTo("Original investigation");
        verify(enforcementRepository, never()).save(any());
    }
}
