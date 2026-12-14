package com.hyrrapp.modules.referral.superadmin.policy.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.superadmin.policy.dto.*;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyAuditEntity;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyEntity;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyAuditRepository;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyRepository;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyVersionRepository;
import com.hyrrapp.modules.referral.superadmin.policy.service.impl.GlobalReferralPolicyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 84: Global Referral Policy Service Tests")
class SuperAdminReferralPolicyServiceTest {

    @Mock
    private GlobalReferralPolicyRepository policyRepository;

    @Mock
    private GlobalReferralPolicyVersionRepository versionRepository;

    @Mock
    private GlobalReferralPolicyAuditRepository auditRepository;

    @InjectMocks
    private GlobalReferralPolicyServiceImpl policyService;

    private Authentication superAdminAuth;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(100L)
                .email("superadmin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("getPolicyMetrics aggregates counts across statuses and categories accurately")
    void shouldReturnAggregatedMetrics() {
        when(policyRepository.count()).thenReturn(12L);
        when(policyRepository.countByCurrentStatus(GlobalPolicyStatus.ACTIVE)).thenReturn(6L);
        when(policyRepository.countByCurrentStatus(GlobalPolicyStatus.DRAFT)).thenReturn(3L);
        when(policyRepository.countByCurrentStatus(GlobalPolicyStatus.SCHEDULED)).thenReturn(2L);
        when(policyRepository.countByCurrentStatus(GlobalPolicyStatus.RETIRED)).thenReturn(1L);

        when(policyRepository.countByCategory(GlobalPolicyCategory.ELIGIBILITY_CRITERIA)).thenReturn(3L);
        when(policyRepository.countByCategory(GlobalPolicyCategory.REWARD_QUANTITY_CREDITS)).thenReturn(4L);
        when(policyRepository.countByCategory(GlobalPolicyCategory.MATURATION_AND_EXPIRATION)).thenReturn(2L);
        when(policyRepository.countByCategory(GlobalPolicyCategory.ATTRIBUTION_RULES)).thenReturn(2L);
        when(policyRepository.countByCategory(GlobalPolicyCategory.CAMPAIGN_GOVERNANCE)).thenReturn(1L);

        GlobalPolicyMetricsDto metrics = policyService.getPolicyMetrics();

        assertThat(metrics).isNotNull();
        assertThat(metrics.getTotalPolicies()).isEqualTo(12L);
        assertThat(metrics.getActivePolicies()).isEqualTo(6L);
        assertThat(metrics.getDraftPolicies()).isEqualTo(3L);
        assertThat(metrics.getScheduledPolicies()).isEqualTo(2L);
        assertThat(metrics.getRetiredPolicies()).isEqualTo(1L);
        assertThat(metrics.getCategoryDistribution()).hasSize(5);
        assertThat(metrics.getCategoryDistribution().get("ELIGIBILITY_CRITERIA")).isEqualTo(3L);
    }

    @Test
    @DisplayName("searchPolicies returns paged summaries with active version metadata")
    void shouldSearchPoliciesWithFilter() {
        GlobalReferralPolicyEntity entity = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("GLOBAL_STANDARD_ELIGIBILITY")
                .name("Global Standard Candidate Eligibility")
                .category(GlobalPolicyCategory.ELIGIBILITY_CRITERIA)
                .description("Default eligibility rules")
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .versions(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(policyRepository.searchPolicies(eq(GlobalPolicyCategory.ELIGIBILITY_CRITERIA), eq(GlobalPolicyStatus.ACTIVE), eq("%global%"), any()))
                .thenReturn(new PageImpl<>(List.of(entity)));

        Page<GlobalPolicySummaryDto> results = policyService.searchPolicies(
                GlobalPolicyCategory.ELIGIBILITY_CRITERIA, GlobalPolicyStatus.ACTIVE, "GLOBAL", PageRequest.of(0, 10));

        assertThat(results).isNotEmpty();
        assertThat(results.getContent().get(0).getPolicyKey()).isEqualTo("GLOBAL_STANDARD_ELIGIBILITY");
        assertThat(results.getContent().get(0).getActiveVersionNumber()).isEqualTo(1);
    }

    @Test
    @DisplayName("getPolicyDetail retrieves full detail, versions, draft, and audits")
    void shouldGetPolicyDetail() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("GLOBAL_REWARD_RULE")
                .name("Global Reward Rule")
                .category(GlobalPolicyCategory.REWARD_QUANTITY_CREDITS)
                .description("Credit allocations")
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity ver1 = GlobalReferralPolicyVersionEntity.builder()
                .id(10L)
                .policy(policy)
                .policyKey("GLOBAL_REWARD_RULE")
                .versionNumber(1)
                .status(GlobalPolicyStatus.ACTIVE)
                .baseRewardCredits(new BigDecimal("250"))
                .versionChecksum("chk1")
                .build();

        GlobalReferralPolicyAuditEntity audit = GlobalReferralPolicyAuditEntity.builder()
                .id(100L)
                .policyKey("GLOBAL_REWARD_RULE")
                .versionNumber(1)
                .action("PUBLISH")
                .operatorEmail("admin@hyrrapp.com")
                .changeSummary("Initial policy publication")
                .createdAt(LocalDateTime.now())
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_REWARD_RULE")).thenReturn(Optional.of(policy));
        when(versionRepository.findByPolicyKeyOrderByVersionNumberDesc("GLOBAL_REWARD_RULE")).thenReturn(List.of(ver1));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_REWARD_RULE", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.empty());
        when(auditRepository.findByPolicyKeyOrderByCreatedAtDesc("GLOBAL_REWARD_RULE")).thenReturn(List.of(audit));

        GlobalPolicyDetailDto detail = policyService.getPolicyDetail("GLOBAL_REWARD_RULE");

        assertThat(detail).isNotNull();
        assertThat(detail.getSummary().getPolicyKey()).isEqualTo("GLOBAL_REWARD_RULE");
        assertThat(detail.getActiveVersion()).isNotNull();
        assertThat(detail.getActiveVersion().getBaseRewardCredits()).isEqualTo(new BigDecimal("250"));
        assertThat(detail.getAuditHistory()).hasSize(1);
    }

    @Test
    @DisplayName("createPolicy creates entity and initial version in DRAFT state")
    void shouldCreateNewPolicy() {
        CreateGlobalPolicyRequest req = CreateGlobalPolicyRequest.builder()
                .policyKey("POLICY_TEST_NEW")
                .name("New Test Policy")
                .category(GlobalPolicyCategory.CAMPAIGN_GOVERNANCE)
                .description("Test description")
                .coolingOffPeriodDays(30)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .allowExternalSourcers(true)
                .requireEmailDomainMatch(false)
                .attributionModel("FIRST_TOUCH")
                .maxCampaignDurationDays(180)
                .requireJobAssociation(true)
                .baseRewardCredits(new BigDecimal("200"))
                .interviewMicroCredits(new BigDecimal("50"))
                .hiringMilestoneCredits(new BigDecimal("1000"))
                .maxCreditCap(new BigDecimal("2500"))
                .retentionDays(30)
                .expirationDays(365)
                .expirationPolicyType("FIXED_DAYS_FROM_MATURATION")
                .build();

        GlobalReferralPolicyEntity savedPolicy = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("POLICY_TEST_NEW")
                .name("New Test Policy")
                .category(GlobalPolicyCategory.CAMPAIGN_GOVERNANCE)
                .currentStatus(GlobalPolicyStatus.DRAFT)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity savedVer = GlobalReferralPolicyVersionEntity.builder()
                .id(10L)
                .policy(savedPolicy)
                .policyKey("POLICY_TEST_NEW")
                .versionNumber(1)
                .status(GlobalPolicyStatus.DRAFT)
                .build();

        when(policyRepository.existsByPolicyKey("POLICY_TEST_NEW")).thenReturn(false);
        when(policyRepository.save(any())).thenReturn(savedPolicy);
        when(versionRepository.save(any())).thenReturn(savedVer);
        when(policyRepository.findByPolicyKey("POLICY_TEST_NEW")).thenReturn(Optional.of(savedPolicy));
        when(versionRepository.findByPolicyKeyOrderByVersionNumberDesc("POLICY_TEST_NEW")).thenReturn(List.of(savedVer));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("POLICY_TEST_NEW", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.of(savedVer));

        GlobalPolicyDetailDto result = policyService.createPolicy(req, superAdminAuth);

        assertThat(result).isNotNull();
        assertThat(result.getSummary().getPolicyKey()).isEqualTo("POLICY_TEST_NEW");
        assertThat(result.getSummary().getCurrentStatus()).isEqualTo(GlobalPolicyStatus.DRAFT);
        assertThat(result.getDraftVersion()).isNotNull();
        assertThat(result.getDraftVersion().getVersionNumber()).isEqualTo(1);
        assertThat(result.getDraftVersion().getStatus()).isEqualTo(GlobalPolicyStatus.DRAFT);

        verify(auditRepository).save(argThat(a -> "CREATE_POLICY".equals(a.getAction())));
    }

    @Test
    @DisplayName("createPolicy rejects duplicate policyKey")
    void shouldRejectDuplicatePolicyKey() {
        CreateGlobalPolicyRequest req = CreateGlobalPolicyRequest.builder()
                .policyKey("ALREADY_EXISTS")
                .name("Duplicate")
                .category(GlobalPolicyCategory.ELIGIBILITY_CRITERIA)
                .build();

        when(policyRepository.existsByPolicyKey("ALREADY_EXISTS")).thenReturn(true);

        assertThatThrownBy(() -> policyService.createPolicy(req, superAdminAuth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("updatePolicyDraft creates new draft version when active version is published")
    void shouldCreateNewDraftVersionWhenUpdatingPublishedPolicy() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("GLOBAL_TEST_POLICY")
                .name("Global Test Policy")
                .category(GlobalPolicyCategory.REWARD_QUANTITY_CREDITS)
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity activeVer = GlobalReferralPolicyVersionEntity.builder()
                .id(10L)
                .policy(policy)
                .policyKey("GLOBAL_TEST_POLICY")
                .versionNumber(1)
                .status(GlobalPolicyStatus.ACTIVE)
                .baseRewardCredits(new BigDecimal("300"))
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_TEST_POLICY")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_TEST_POLICY", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.empty()); // No existing draft
        when(versionRepository.findByPolicyKeyOrderByVersionNumberDesc("GLOBAL_TEST_POLICY")).thenReturn(List.of(activeVer));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_TEST_POLICY", GlobalPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(activeVer));
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        UpdatePolicyDraftRequest updateReq = UpdatePolicyDraftRequest.builder()
                .changeRationale("Increase base credits to 400 HC")
                .baseRewardCredits(new BigDecimal("400"))
                .interviewMicroCredits(new BigDecimal("50"))
                .hiringMilestoneCredits(new BigDecimal("1000"))
                .maxCreditCap(new BigDecimal("3000"))
                .retentionDays(30)
                .expirationDays(365)
                .build();

        GlobalPolicyVersionDto updatedDraft = policyService.updatePolicyDraft("GLOBAL_TEST_POLICY", updateReq, superAdminAuth);

        assertThat(updatedDraft).isNotNull();
        assertThat(updatedDraft.getVersionNumber()).isEqualTo(2); // Incremented!
        assertThat(updatedDraft.getStatus()).isEqualTo(GlobalPolicyStatus.DRAFT);
        assertThat(updatedDraft.getBaseRewardCredits()).isEqualTo(new BigDecimal("400"));
        assertThat(updatedDraft.getChangeRationale()).isEqualTo("Increase base credits to 400 HC");

        verify(auditRepository).save(argThat(a -> "UPDATE_DRAFT".equals(a.getAction()) && a.getVersionNumber() == 2));
    }

    @Test
    @DisplayName("validatePolicyDraft reports validation errors for invalid credits, cap, and dates")
    void shouldReportValidationErrors() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .policyKey("GLOBAL_POLICY_VALIDATION")
                .category(GlobalPolicyCategory.REWARD_QUANTITY_CREDITS)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity draft = GlobalReferralPolicyVersionEntity.builder()
                .policy(policy)
                .policyKey("GLOBAL_POLICY_VALIDATION")
                .versionNumber(1)
                .status(GlobalPolicyStatus.DRAFT)
                .coolingOffPeriodDays(-5) // Invalid: negative
                .attributionWindowDays(0) // Invalid: < 1
                .maxCampaignDurationDays(0) // Invalid: < 1
                .baseRewardCredits(new BigDecimal("1000"))
                .interviewMicroCredits(new BigDecimal("500"))
                .hiringMilestoneCredits(new BigDecimal("2000"))
                .maxCreditCap(new BigDecimal("2000")) // Invalid: cap (2000) < sum of rewards (3500)
                .retentionDays(30)
                .expirationDays(15) // Invalid: expiration < retention
                .effectiveFrom(LocalDateTime.now().plusDays(10))
                .effectiveUntil(LocalDateTime.now().plusDays(5)) // Invalid: until before from
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_POLICY_VALIDATION")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_POLICY_VALIDATION", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.of(draft));

        PolicyValidationResultDto valResult = policyService.validatePolicyDraft("GLOBAL_POLICY_VALIDATION");

        assertThat(valResult).isNotNull();
        assertThat(valResult.isValid()).isFalse();
        assertThat(valResult.getErrors()).isNotEmpty();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Cooling-off"))).isTrue();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Attribution window"))).isTrue();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Max campaign duration"))).isTrue();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Max credit cap"))).isTrue();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Credit expiration days"))).isTrue();
        assertThat(valResult.getErrors().stream().anyMatch(e -> e.contains("Effective until"))).isTrue();
    }

    @Test
    @DisplayName("compareDraftWithActive identifies differences between draft and published version")
    void shouldCompareDraftWithActive() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .policyKey("GLOBAL_DIFF_POLICY")
                .activeVersionNumber(1)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity active = GlobalReferralPolicyVersionEntity.builder()
                .policy(policy)
                .policyKey("GLOBAL_DIFF_POLICY")
                .versionNumber(1)
                .status(GlobalPolicyStatus.ACTIVE)
                .coolingOffPeriodDays(30)
                .baseRewardCredits(new BigDecimal("500"))
                .maxCreditCap(new BigDecimal("2500"))
                .build();

        GlobalReferralPolicyVersionEntity draft = GlobalReferralPolicyVersionEntity.builder()
                .policy(policy)
                .policyKey("GLOBAL_DIFF_POLICY")
                .versionNumber(2)
                .status(GlobalPolicyStatus.DRAFT)
                .coolingOffPeriodDays(45)
                .baseRewardCredits(new BigDecimal("600"))
                .maxCreditCap(new BigDecimal("3000"))
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_DIFF_POLICY")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_DIFF_POLICY", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.of(draft));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_DIFF_POLICY", GlobalPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(active));

        PolicyDiffResultDto diff = policyService.compareDraftWithActive("GLOBAL_DIFF_POLICY");

        assertThat(diff).isNotNull();
        assertThat(diff.getFieldDifferences()).hasSize(3);
        assertThat(diff.getFieldDifferences().stream().anyMatch(d -> d.getFieldName().contains("Base Reward"))).isTrue();
    }

    @Test
    @DisplayName("publishPolicy activates immediately when effectiveFrom is null and supersedes old active version")
    void shouldPublishPolicyImmediately() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("GLOBAL_PUB_POLICY")
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity activeV1 = GlobalReferralPolicyVersionEntity.builder()
                .id(10L)
                .policy(policy)
                .policyKey("GLOBAL_PUB_POLICY")
                .versionNumber(1)
                .status(GlobalPolicyStatus.ACTIVE)
                .build();

        GlobalReferralPolicyVersionEntity draftV2 = GlobalReferralPolicyVersionEntity.builder()
                .id(11L)
                .policy(policy)
                .policyKey("GLOBAL_PUB_POLICY")
                .versionNumber(2)
                .status(GlobalPolicyStatus.DRAFT)
                .coolingOffPeriodDays(30)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .maxCampaignDurationDays(180)
                .baseRewardCredits(new BigDecimal("500"))
                .interviewMicroCredits(new BigDecimal("100"))
                .hiringMilestoneCredits(new BigDecimal("1000"))
                .maxCreditCap(new BigDecimal("3000"))
                .retentionDays(30)
                .expirationDays(365)
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_PUB_POLICY")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_PUB_POLICY", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.of(draftV2));
        when(versionRepository.findOverlappingEffectiveVersions(any(), any(), any(), any())).thenReturn(Collections.emptyList());
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_PUB_POLICY", GlobalPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(activeV1));
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PublishPolicyRequest pubReq = PublishPolicyRequest.builder()
                .changeRationale("Publishing v2")
                .build();

        GlobalPolicyVersionDto published = policyService.publishPolicy("GLOBAL_PUB_POLICY", pubReq, superAdminAuth);

        assertThat(published).isNotNull();
        assertThat(published.getStatus()).isEqualTo(GlobalPolicyStatus.ACTIVE);
        assertThat(published.getVersionChecksum()).isNotNull();
        assertThat(activeV1.getStatus()).isEqualTo(GlobalPolicyStatus.SUPERSEDED);
        assertThat(policy.getActiveVersionNumber()).isEqualTo(2);
        assertThat(policy.getCurrentStatus()).isEqualTo(GlobalPolicyStatus.ACTIVE);

        verify(auditRepository).save(argThat(a -> "PUBLISHED_POLICY".equals(a.getAction()) && a.getVersionNumber() == 2));
    }

    @Test
    @DisplayName("publishPolicy rejects publishing when overlapping effective date window exists")
    void shouldRejectPublishingWhenOverlappingWindowsFound() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .policyKey("OVERLAP_TEST")
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity draft = GlobalReferralPolicyVersionEntity.builder()
                .id(20L)
                .policy(policy)
                .policyKey("OVERLAP_TEST")
                .versionNumber(2)
                .status(GlobalPolicyStatus.DRAFT)
                .coolingOffPeriodDays(30)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .maxCampaignDurationDays(180)
                .baseRewardCredits(new BigDecimal("100"))
                .interviewMicroCredits(new BigDecimal("50"))
                .hiringMilestoneCredits(new BigDecimal("200"))
                .maxCreditCap(new BigDecimal("1000"))
                .retentionDays(30)
                .expirationDays(365)
                .effectiveFrom(LocalDateTime.now().plusDays(5))
                .effectiveUntil(LocalDateTime.now().plusDays(15))
                .build();

        GlobalReferralPolicyVersionEntity conflicting = GlobalReferralPolicyVersionEntity.builder()
                .id(21L)
                .versionNumber(3)
                .effectiveFrom(LocalDateTime.now().plusDays(10))
                .effectiveUntil(LocalDateTime.now().plusDays(20))
                .build();

        when(policyRepository.findByPolicyKey("OVERLAP_TEST")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("OVERLAP_TEST", GlobalPolicyStatus.DRAFT))
                .thenReturn(Optional.of(draft));
        when(versionRepository.findOverlappingEffectiveVersions(eq("OVERLAP_TEST"), eq(20L), any(), any()))
                .thenReturn(List.of(conflicting));

        PublishPolicyRequest pubReq = PublishPolicyRequest.builder()
                .changeRationale("Attempted publish")
                .effectiveFrom(LocalDateTime.now().plusDays(5))
                .effectiveUntil(LocalDateTime.now().plusDays(15))
                .build();

        assertThatThrownBy(() -> policyService.publishPolicy("OVERLAP_TEST", pubReq, superAdminAuth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("overlaps with existing active or scheduled version");
    }

    @Test
    @DisplayName("retirePolicy retires active version and marks policy as RETIRED")
    void shouldRetirePolicy() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .id(1L)
                .policyKey("GLOBAL_RETIRE_ME")
                .activeVersionNumber(1)
                .currentStatus(GlobalPolicyStatus.ACTIVE)
                .versions(new ArrayList<>())
                .build();

        GlobalReferralPolicyVersionEntity activeV1 = GlobalReferralPolicyVersionEntity.builder()
                .id(10L)
                .policy(policy)
                .policyKey("GLOBAL_RETIRE_ME")
                .versionNumber(1)
                .status(GlobalPolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findByPolicyKey("GLOBAL_RETIRE_ME")).thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc("GLOBAL_RETIRE_ME", GlobalPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(activeV1));
        when(versionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        GlobalPolicyVersionDto retired = policyService.retirePolicy("GLOBAL_RETIRE_ME", "Policy sunset", superAdminAuth);

        assertThat(retired).isNotNull();
        assertThat(retired.getStatus()).isEqualTo(GlobalPolicyStatus.RETIRED);
        assertThat(policy.getCurrentStatus()).isEqualTo(GlobalPolicyStatus.RETIRED);

        verify(auditRepository).save(argThat(a -> "RETIRE_POLICY".equals(a.getAction())));
    }

    @Test
    @DisplayName("resolveEffectivePolicy retrieves active policy version for runtime callers")
    void shouldResolveEffectivePolicyAtRuntime() {
        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .policyKey("GLOBAL_DEFAULT_POLICY")
                .build();

        GlobalReferralPolicyVersionEntity active = GlobalReferralPolicyVersionEntity.builder()
                .id(15L)
                .policy(policy)
                .policyKey("GLOBAL_DEFAULT_POLICY")
                .versionNumber(3)
                .status(GlobalPolicyStatus.ACTIVE)
                .baseRewardCredits(new BigDecimal("750"))
                .versionChecksum("sha256-chk")
                .build();

        when(versionRepository.findEffectiveVersions(eq("GLOBAL_DEFAULT_POLICY"), any()))
                .thenReturn(List.of(active));

        Optional<GlobalPolicyVersionDto> resolved = policyService.resolveEffectivePolicy("GLOBAL_DEFAULT_POLICY", LocalDateTime.now());

        assertThat(resolved).isPresent();
        assertThat(resolved.get().getVersionNumber()).isEqualTo(3);
        assertThat(resolved.get().getBaseRewardCredits()).isEqualTo(new BigDecimal("750"));
    }
}
