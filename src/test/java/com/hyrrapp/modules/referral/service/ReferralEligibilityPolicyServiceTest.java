package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralCampaignApprovalEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.impl.ReferralEligibilityPolicyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralEligibilityPolicyServiceTest {

    @Mock
    private ReferralPolicyVersionRepository policyVersionRepository;

    @Mock
    private ReferralCampaignApprovalRepository campaignApprovalRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralCampaignJobRepository campaignJobRepository;

    @Mock
    private CompanyReferralPolicyRepository companyPolicyRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralEligibilityPolicyServiceImpl policyService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal reviewerPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("admin@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        reviewerPrincipal = UserPrincipal.builder()
                .id(200L)
                .email("reviewer@company.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        org.mockito.Mockito.lenient().when(authorizationService.hasCompanyPermission(any(), any(), any()))
                .thenReturn(true);
    }

    @Test
    @DisplayName("Should create draft policy version with auto-incremented version number")
    void shouldCreateDraftPolicyVersion() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);
        when(policyVersionRepository.findFirstByCompanyIdAndPolicyCodeOrderByVersionNumberDesc(10L, "POL-ENG"))
                .thenReturn(Optional.of(ReferralPolicyVersionEntity.builder().versionNumber(2).build()));

        when(policyVersionRepository.save(any(ReferralPolicyVersionEntity.class)))
                .thenAnswer(inv -> {
                    ReferralPolicyVersionEntity e = inv.getArgument(0);
                    e.setId(55L);
                    return e;
                });

        CreatePolicyVersionRequest request = CreatePolicyVersionRequest.builder()
                .policyCode("pol-eng")
                .policyName("Engineering Referral Policy")
                .coolingOffPeriodDays(90)
                .attributionWindowDays(60)
                .probationPeriodDays(90)
                .requireCampaignApproval(true)
                .enforceSeparationOfDuties(true)
                .allowExternalSourcers(false)
                .requireEmailDomainMatch(true)
                .build();

        ReferralPolicyVersionDto dto = policyService.createPolicyVersion(authentication, 10L, request);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(55L);
        assertThat(dto.getPolicyCode()).isEqualTo("POL-ENG");
        assertThat(dto.getVersionNumber()).isEqualTo(3);
        assertThat(dto.getStatus()).isEqualTo(PolicyVersionStatus.DRAFT);
        assertThat(dto.getRequireCampaignApproval()).isTrue();
    }

    @Test
    @DisplayName("Strict Immutability: Should reject editing published policy version")
    void shouldRejectEditingPublishedPolicy() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralPolicyVersionEntity publishedEntity = ReferralPolicyVersionEntity.builder()
                .id(1L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .versionNumber(1)
                .status(PolicyVersionStatus.PUBLISHED)
                .build();

        when(policyVersionRepository.findByIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(publishedEntity));

        UpdatePolicyVersionRequest request = UpdatePolicyVersionRequest.builder()
                .policyName("Attempted Hack Name")
                .build();

        assertThatThrownBy(() -> policyService.updateDraftPolicyVersion(authentication, 10L, 1L, request))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("strictly immutable");
    }

    @Test
    @DisplayName("Should publish policy version and compute SHA-256 checksum")
    void shouldPublishPolicyVersionWithChecksum() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralPolicyVersionEntity draftEntity = ReferralPolicyVersionEntity.builder()
                .id(2L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .policyName("Global Referral Policy")
                .versionNumber(1)
                .status(PolicyVersionStatus.DRAFT)
                .coolingOffPeriodDays(180)
                .attributionWindowDays(90)
                .probationPeriodDays(90)
                .requireCampaignApproval(true)
                .enforceSeparationOfDuties(true)
                .allowExternalSourcers(false)
                .requireEmailDomainMatch(true)
                .maxAnnualBountyPayout(new BigDecimal("10000.00"))
                .maxCampaignDurationDays(365)
                .requireJobAssociation(true)
                .build();

        when(policyVersionRepository.findByIdAndCompanyId(2L, 10L)).thenReturn(Optional.of(draftEntity));
        when(policyVersionRepository.save(any(ReferralPolicyVersionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralPolicyVersionDto published = policyService.publishPolicyVersion(authentication, 10L, 2L);

        assertThat(published.getStatus()).isEqualTo(PolicyVersionStatus.PUBLISHED);
        assertThat(published.getPolicyChecksum()).isNotBlank();
        assertThat(published.getPolicyChecksum()).hasSize(64);
        assertThat(published.getPublishedByUserId()).isEqualTo(100L);
        assertThat(published.getPublishedAt()).isNotNull();

        verify(auditService).recordEvent(eq(authentication), eq(ReferralAuditEventType.POLICY_VERSION_PUBLISHED),
                eq("REFERRAL_POLICY_VERSION"), eq(2L), any(), any(), eq(10L), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Should submit draft campaign for policy approval")
    void shouldSubmitCampaignForApproval() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .name("Senior Java Campaign")
                .campaignCode("CAMP-JAVA")
                .status(ReferralCampaignStatus.DRAFT)
                .createdByUserId(100L)
                .ownerUserId(100L)
                .build();

        ReferralPolicyVersionEntity publishedPolicy = ReferralPolicyVersionEntity.builder()
                .id(3L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .versionNumber(1)
                .status(PolicyVersionStatus.PUBLISHED)
                .requireCampaignApproval(true)
                .enforceSeparationOfDuties(true)
                .build();

        when(campaignRepository.findByIdAndCompanyId(50L, 10L)).thenReturn(Optional.of(draftCampaign));
        when(policyVersionRepository.findFirstByCompanyIdAndStatusOrderByVersionNumberDesc(10L, PolicyVersionStatus.PUBLISHED))
                .thenReturn(Optional.of(publishedPolicy));
        when(campaignApprovalRepository.save(any(ReferralCampaignApprovalEntity.class)))
                .thenAnswer(inv -> {
                    ReferralCampaignApprovalEntity a = inv.getArgument(0);
                    a.setId(900L);
                    return a;
                });

        SubmitCampaignForApprovalRequest request = SubmitCampaignForApprovalRequest.builder()
                .submissionNotes("Ready for formal review")
                .build();

        CampaignApprovalDto result = policyService.submitCampaignForApproval(authentication, 10L, 50L, request);

        assertThat(result).isNotNull();
        assertThat(result.getDecision()).isEqualTo(CampaignApprovalDecision.SUBMITTED);
        assertThat(draftCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.PENDING_APPROVAL);
        assertThat(draftCampaign.getPolicyVersionId()).isEqualTo(3L);

        verify(campaignRepository).save(draftCampaign);
    }

    @Test
    @DisplayName("Separation of Duties: Should reject self-approval when submitter is the reviewer")
    void shouldEnforceSeparationOfDutiesOnSelfApproval() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal); // User ID 100

        ReferralCampaignEntity pendingCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .name("Senior Java Campaign")
                .status(ReferralCampaignStatus.PENDING_APPROVAL)
                .policyVersionId(3L)
                .createdByUserId(100L) // Creator is 100
                .ownerUserId(100L)     // Owner is 100
                .build();

        ReferralPolicyVersionEntity policy = ReferralPolicyVersionEntity.builder()
                .id(3L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .status(PolicyVersionStatus.PUBLISHED)
                .enforceSeparationOfDuties(true) // Separation of duties mandated
                .build();

        ReferralCampaignApprovalEntity submissionRecord = ReferralCampaignApprovalEntity.builder()
                .campaignId(50L)
                .companyId(10L)
                .decision(CampaignApprovalDecision.SUBMITTED)
                .submittedByUserId(100L) // Submitter was 100
                .build();

        when(campaignRepository.findByIdAndCompanyId(50L, 10L)).thenReturn(Optional.of(pendingCampaign));
        when(policyVersionRepository.findByIdAndCompanyId(3L, 10L)).thenReturn(Optional.of(policy));
        when(campaignApprovalRepository.findFirstByCampaignIdAndCompanyIdOrderByCreatedAtDesc(50L, 10L))
                .thenReturn(Optional.of(submissionRecord));

        ApproveCampaignRequest request = ApproveCampaignRequest.builder().approvalNotes("Self approval attempt").build();

        assertThatThrownBy(() -> policyService.approveCampaign(authentication, 10L, 50L, request))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Separation of duties violation");

        // Verify status remains unchanged
        assertThat(pendingCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.PENDING_APPROVAL);
    }

    @Test
    @DisplayName("Should approve campaign when independent reviewer approves")
    void shouldApproveCampaignWithIndependentReviewer() {
        when(authentication.getPrincipal()).thenReturn(reviewerPrincipal); // User ID 200

        ReferralCampaignEntity pendingCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .name("Senior Java Campaign")
                .status(ReferralCampaignStatus.PENDING_APPROVAL)
                .policyVersionId(3L)
                .createdByUserId(100L)
                .ownerUserId(100L)
                .build();

        ReferralPolicyVersionEntity policy = ReferralPolicyVersionEntity.builder()
                .id(3L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .status(PolicyVersionStatus.PUBLISHED)
                .enforceSeparationOfDuties(true)
                .build();

        ReferralCampaignApprovalEntity submissionRecord = ReferralCampaignApprovalEntity.builder()
                .campaignId(50L)
                .companyId(10L)
                .decision(CampaignApprovalDecision.SUBMITTED)
                .submittedByUserId(100L)
                .build();

        when(campaignRepository.findByIdAndCompanyId(50L, 10L)).thenReturn(Optional.of(pendingCampaign));
        when(policyVersionRepository.findByIdAndCompanyId(3L, 10L)).thenReturn(Optional.of(policy));
        when(campaignApprovalRepository.findFirstByCampaignIdAndCompanyIdOrderByCreatedAtDesc(50L, 10L))
                .thenReturn(Optional.of(submissionRecord));
        when(campaignApprovalRepository.save(any(ReferralCampaignApprovalEntity.class)))
                .thenAnswer(inv -> {
                    ReferralCampaignApprovalEntity a = inv.getArgument(0);
                    a.setId(901L);
                    return a;
                });

        ApproveCampaignRequest request = ApproveCampaignRequest.builder().approvalNotes("Approved after budget check").build();

        CampaignApprovalDto result = policyService.approveCampaign(authentication, 10L, 50L, request);

        assertThat(result.getDecision()).isEqualTo(CampaignApprovalDecision.APPROVED);
        assertThat(pendingCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.APPROVED);
        assertThat(result.getDecidedByUserId()).isEqualTo(200L);
    }

    @Test
    @DisplayName("Should reject campaign and record rejection reason code")
    void shouldRejectCampaignWithReasonCode() {
        when(authentication.getPrincipal()).thenReturn(reviewerPrincipal);

        ReferralCampaignEntity pendingCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .name("Senior Java Campaign")
                .status(ReferralCampaignStatus.PENDING_APPROVAL)
                .policyVersionId(3L)
                .build();

        when(campaignRepository.findByIdAndCompanyId(50L, 10L)).thenReturn(Optional.of(pendingCampaign));
        when(campaignApprovalRepository.save(any(ReferralCampaignApprovalEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RejectCampaignRequest request = RejectCampaignRequest.builder()
                .rejectionReasonCode("BUDGET_CAP_EXCEEDED")
                .rejectionNotes("The requested bounty of $5,000 exceeds current departmental quarterly cap.")
                .build();

        CampaignApprovalDto result = policyService.rejectCampaign(authentication, 10L, 50L, request);

        assertThat(result.getDecision()).isEqualTo(CampaignApprovalDecision.REJECTED);
        assertThat(pendingCampaign.getStatus()).isEqualTo(ReferralCampaignStatus.REJECTED);
        assertThat(result.getRejectionReasonCode()).isEqualTo("BUDGET_CAP_EXCEEDED");
    }

    @Test
    @DisplayName("Deterministic Policy Evaluation: should report all checks and blocking reasons")
    void shouldEvaluateCampaignPolicyEligibility() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralCampaignEntity draftCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .campaignCode("CAMP-JAVA")
                .status(ReferralCampaignStatus.DRAFT) // not approved
                .policyVersionId(3L)
                .bountyAmount(new BigDecimal("15000.00")) // exceeds 10k cap
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(400)) // exceeds 365 days
                .build();

        ReferralPolicyVersionEntity policy = ReferralPolicyVersionEntity.builder()
                .id(3L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .versionNumber(1)
                .status(PolicyVersionStatus.PUBLISHED)
                .requireCampaignApproval(true)
                .requireJobAssociation(true)
                .maxAnnualBountyPayout(new BigDecimal("10000.00"))
                .maxCampaignDurationDays(365)
                .build();

        when(campaignRepository.findByIdAndCompanyId(50L, 10L)).thenReturn(Optional.of(draftCampaign));
        when(policyVersionRepository.findByIdAndCompanyId(3L, 10L)).thenReturn(Optional.of(policy));
        when(campaignJobRepository.countByCampaignIdAndCompanyIdAndStatus(50L, 10L, ReferralCampaignJobStatus.ACTIVE))
                .thenReturn(0L); // no jobs

        PolicyEvaluationResultDto result = policyService.evaluateCampaignEligibility(authentication, 10L, 50L);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(PolicyEvaluationOutcome.INELIGIBLE);
        assertThat(result.getBlockingReasonCodes()).contains(
                "CAMPAIGN_NOT_APPROVED",
                "JOB_CONFIGURATION_INVALID",
                "CAMPAIGN_DURATION_EXCEEDED",
                "BOUNTY_CAP_EXCEEDED"
        );
    }

    @Test
    @DisplayName("Should analyze policy revalidation impact for bound campaigns")
    void shouldAnalyzePolicyImpact() {
        when(authentication.getPrincipal()).thenReturn(adminPrincipal);

        ReferralPolicyVersionEntity policy = ReferralPolicyVersionEntity.builder()
                .id(5L)
                .companyId(10L)
                .policyCode("POL-GLOBAL")
                .versionNumber(2)
                .build();

        ReferralCampaignEntity c1 = ReferralCampaignEntity.builder().id(1L).status(ReferralCampaignStatus.ACTIVE).build();
        ReferralCampaignEntity c2 = ReferralCampaignEntity.builder().id(2L).status(ReferralCampaignStatus.SCHEDULED).build();
        ReferralCampaignEntity c3 = ReferralCampaignEntity.builder().id(3L).status(ReferralCampaignStatus.PENDING_APPROVAL).build();

        when(policyVersionRepository.findByIdAndCompanyId(5L, 10L)).thenReturn(Optional.of(policy));
        when(campaignRepository.findByCompanyIdAndPolicyVersionId(10L, 5L)).thenReturn(List.of(c1, c2, c3));

        PolicyRevalidationImpactDto impact = policyService.analyzePolicyImpact(authentication, 10L, 5L);

        assertThat(impact.getTotalBoundCampaigns()).isEqualTo(3);
        assertThat(impact.getActiveBoundCampaigns()).isEqualTo(1);
        assertThat(impact.getScheduledBoundCampaigns()).isEqualTo(1);
        assertThat(impact.getPendingApprovalCampaigns()).isEqualTo(1);
        assertThat(impact.getImpactedCampaignIds()).containsExactly(1L, 2L, 3L);
    }
}
