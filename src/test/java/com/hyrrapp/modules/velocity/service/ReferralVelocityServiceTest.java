package com.hyrrapp.modules.velocity.service;

import com.hyrrapp.config.redis.CacheService;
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

        when(enforcementRepository.findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(enforcementRepository.findFirstByActorIdAndActiveTrueAndBlockedUntilAfter(any(), any()))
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

        when(enforcementRepository.findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(enforcementRepository.findFirstByActorIdAndActiveTrueAndBlockedUntilAfter(any(), any()))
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

        when(enforcementRepository.findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(enforcementRepository.findFirstByActorIdAndActiveTrueAndBlockedUntilAfter(any(), any()))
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

        when(enforcementRepository.findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(
                eq("usr-already-blocked"), eq(VelocityActivityType.REFERRAL_SUBMISSION), any()))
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

        when(enforcementRepository.findFirstByActorIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(enforcementRepository.findFirstByActorIdAndActiveTrueAndBlockedUntilAfter(any(), any()))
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
}
