package com.hyrrapp.modules.referral.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.budget.dto.CampaignBountyReservationDto;
import com.hyrrapp.modules.referral.budget.dto.CreateBountyReservationRequest;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.policy.dto.*;
import com.hyrrapp.modules.referral.policy.entity.*;
import com.hyrrapp.modules.referral.policy.enums.*;
import com.hyrrapp.modules.referral.policy.repository.*;
import com.hyrrapp.modules.referral.policy.service.impl.BountyRewardCalculationServiceImpl;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 39: Configurable Bounty Tiers & Reward Calculation Policy Service Tests")
class BountyRewardCalculationServiceTest {

    @Mock
    private BountyPolicyRepository policyRepository;
    @Mock
    private BountyPolicyVersionRepository versionRepository;
    @Mock
    private BountyTierDefinitionRepository tierRepository;
    @Mock
    private RewardCalculationRecordRepository calculationRepository;
    @Mock
    private BountyPolicyAuditLogRepository auditLogRepository;
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CampaignBudgetReservationService budgetReservationService;
    @Mock
    private DomainEventPublisher eventPublisher;
    @Mock
    private com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;

    private ObjectMapper objectMapper;

    private BountyRewardCalculationServiceImpl service;

    private final Long companyId = 100L;
    private final Long campaignId = 200L;
    private final Long policyId = 1L;
    private Authentication auth;
    private User testUser;
    private ReferralCampaignEntity campaignEntity;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new BountyRewardCalculationServiceImpl(
                policyRepository,
                versionRepository,
                tierRepository,
                calculationRepository,
                auditLogRepository,
                campaignRepository,
                companyRepository,
                companyMemberRepository,
                userRepository,
                budgetReservationService,
                eventPublisher,
                objectMapper,
                currencyPrecisionService
        );

        testUser = User.builder()
                .id(10L)
                .email("owner@company.com")
                .role(Role.USER)
                .build();

        UserPrincipal principal = UserPrincipal.builder()
                .id(10L)
                .email("owner@company.com")
                .role(Role.COMPANY_OWNER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        campaignEntity = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .currency("USD")
                .build();
    }

    private void mockCompanyAccess() {
        lenient().when(companyRepository.findById(companyId)).thenReturn(Optional.of(Company.builder().id(companyId).build()));
        lenient().when(userRepository.findByEmail("owner@company.com")).thenReturn(Optional.of(testUser));
        CompanyMember member = CompanyMember.builder()
                .company(Company.builder().id(companyId).build())
                .user(testUser)
                .status(CompanyMemberStatus.ACTIVE)
                .role(CompanyRole.COMPANY_OWNER)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 10L)).thenReturn(Optional.of(member));
        lenient().when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaignEntity));
    }

    @Test
    @DisplayName("Create Policy: Successfully creates tiered milestone bounty policy in DRAFT status")
    void testCreatePolicy_Success() {
        mockCompanyAccess();
        when(policyRepository.existsByCompanyIdAndCampaignIdAndName(eq(companyId), eq(campaignId), any())).thenReturn(false);

        BountyTierDto tier1 = BountyTierDto.builder()
                .tierName("Application Tier")
                .rewardMilestone(RewardMilestone.APPLICATION_SUBMITTED)
                .rewardAmount(new BigDecimal("100.00"))
                .tierOrder(1)
                .build();
        BountyTierDto tier2 = BountyTierDto.builder()
                .tierName("Hire Tier")
                .rewardMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardAmount(new BigDecimal("2000.00"))
                .tierOrder(2)
                .build();

        CreateBountyPolicyRequest request = CreateBountyPolicyRequest.builder()
                .name("Standard Tech Referral Policy")
                .description("Engineering positions bounty policy")
                .bountyType(BountyType.TIERED_MILESTONE)
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .maxBountyCap(new BigDecimal("3000.00"))
                .tiers(List.of(tier1, tier2))
                .build();

        when(policyRepository.save(any(BountyPolicyEntity.class))).thenAnswer(invocation -> {
            BountyPolicyEntity entity = invocation.getArgument(0);
            entity.setId(policyId);
            return entity;
        });

        BountyPolicyDto result = service.createPolicy(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals("Standard Tech Referral Policy", result.getName());
        assertEquals(BountyPolicyStatus.DRAFT, result.getStatus());
        assertEquals(2, result.getTiers().size());
        verify(policyRepository).save(any(BountyPolicyEntity.class));
        verify(auditLogRepository).save(any(BountyPolicyAuditLogEntity.class));
    }

    @Test
    @DisplayName("Create Policy: Throws BadRequestException if policy name already exists in campaign")
    void testCreatePolicy_DuplicateName_ThrowsException() {
        mockCompanyAccess();
        when(policyRepository.existsByCompanyIdAndCampaignIdAndName(eq(companyId), eq(campaignId), eq("Existing Policy"))).thenReturn(true);

        CreateBountyPolicyRequest request = CreateBountyPolicyRequest.builder()
                .name("Existing Policy")
                .bountyType(BountyType.FIXED_AMOUNT)
                .fixedBountyAmount(new BigDecimal("500.00"))
                .build();

        assertThrows(BadRequestException.class, () -> service.createPolicy(companyId, campaignId, request, auth));
    }

    @Test
    @DisplayName("Activate Policy: Activates policy, archives prior active policy, and snapshots immutable version")
    void testActivatePolicy_Success() {
        mockCompanyAccess();

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .id(policyId)
                .policyCode("POL-ABC12345")
                .companyId(companyId)
                .campaignId(campaignId)
                .name("Engineering Referral Policy")
                .bountyType(BountyType.TIERED_MILESTONE)
                .status(BountyPolicyStatus.DRAFT)
                .currentVersionNumber(1)
                .currency("USD")
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .tiers(new ArrayList<>(List.of(
                        BountyTierDefinitionEntity.builder()
                                .tierCode("TIER-01")
                                .tierName("Hire")
                                .rewardMilestone(RewardMilestone.CANDIDATE_HIRED)
                                .rewardAmount(new BigDecimal("1500.00"))
                                .currency("USD")
                                .tierOrder(1)
                                .build()
                )))
                .build();

        when(policyRepository.findByIdAndCompanyIdAndCampaignId(policyId, companyId, campaignId)).thenReturn(Optional.of(policy));
        when(policyRepository.findByCompanyIdAndCampaignIdAndStatus(companyId, campaignId, BountyPolicyStatus.ACTIVE))
                .thenReturn(List.of());
        when(policyRepository.save(any(BountyPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        BountyPolicyDto activated = service.activatePolicy(companyId, campaignId, policyId, auth);

        assertNotNull(activated);
        assertEquals(BountyPolicyStatus.ACTIVE, activated.getStatus());
        verify(versionRepository).save(any(BountyPolicyVersionEntity.class));
        verify(policyRepository, atLeastOnce()).save(any(BountyPolicyEntity.class));
    }

    @Test
    @DisplayName("Retire Policy: Successfully retires active policy")
    void testRetirePolicy_Success() {
        mockCompanyAccess();

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .id(policyId)
                .policyCode("POL-ABC12345")
                .companyId(companyId)
                .campaignId(campaignId)
                .name("Old Policy")
                .status(BountyPolicyStatus.ACTIVE)
                .currentVersionNumber(1)
                .currency("USD")
                .build();

        when(policyRepository.findByIdAndCompanyIdAndCampaignId(policyId, companyId, campaignId)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(BountyPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        BountyPolicyDto retired = service.retirePolicy(companyId, campaignId, policyId, auth);

        assertNotNull(retired);
        assertEquals(BountyPolicyStatus.RETIRED, retired.getStatus());
        assertNotNull(retired.getRetiredAt());
    }

    @Test
    @DisplayName("Preview Calculation: Evaluates reward deterministically without persisting or reserving")
    void testPreviewCalculation_Success() {
        mockCompanyAccess();

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .id(policyId)
                .companyId(companyId)
                .campaignId(campaignId)
                .status(BountyPolicyStatus.ACTIVE)
                .bountyType(BountyType.TIERED_MILESTONE)
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .currency("USD")
                .tiers(List.of(
                        BountyTierDefinitionEntity.builder()
                                .tierCode("TIER-HIRE")
                                .rewardMilestone(RewardMilestone.CANDIDATE_HIRED)
                                .rewardAmount(new BigDecimal("2500.00"))
                                .currency("USD")
                                .build()
                ))
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByUpdatedAtDesc(companyId, campaignId, BountyPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(policy));

        RewardCalculationPreviewRequest previewReq = RewardCalculationPreviewRequest.builder()
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        RewardCalculationResultDto result = service.previewCalculation(companyId, campaignId, previewReq, auth);

        assertNotNull(result);
        assertEquals(CalculationOutcome.ELIGIBLE, result.getEligibilityOutcome());
        assertEquals(0, new BigDecimal("2500.00").compareTo(result.getCalculatedRewardAmount()));
        assertFalse(result.getIsReserved());
        assertNull(result.getReservationReference());
        verifyNoInteractions(budgetReservationService);
        verifyNoInteractions(calculationRepository);
    }

    @Test
    @DisplayName("Evaluate Reward: Eligible reward creates bounty reservation and records calculation")
    void testEvaluateReward_Eligible_CreatesReservation() {
        mockCompanyAccess();

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .id(policyId)
                .policyCode("POL-ACTIVE")
                .companyId(companyId)
                .campaignId(campaignId)
                .status(BountyPolicyStatus.ACTIVE)
                .bountyType(BountyType.TIERED_MILESTONE)
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .currency("USD")
                .build();

        BountyPolicyVersionEntity version = BountyPolicyVersionEntity.builder()
                .id(50L)
                .policy(policy)
                .versionNumber(1)
                .status(BountyPolicyStatus.ACTIVE)
                .currency("USD")
                .accumulationRule(TierAccumulationRule.INCREMENTAL_MILESTONES)
                .tiers(List.of(
                        BountyTierDefinitionEntity.builder()
                                .tierCode("TIER-HIRED")
                                .rewardMilestone(RewardMilestone.CANDIDATE_HIRED)
                                .rewardAmount(new BigDecimal("1200.00"))
                                .currency("USD")
                                .holdDurationDays(30)
                                .build()
                ))
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByUpdatedAtDesc(companyId, campaignId, BountyPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyIdOrderByVersionNumberDesc(policyId)).thenReturn(Optional.of(version));
        when(calculationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), any())).thenReturn(Optional.empty());

        CampaignBountyReservationDto reservationDto = CampaignBountyReservationDto.builder()
                .reservationReference("RES-2026-999")
                .build();
        when(budgetReservationService.reserveBounty(eq(companyId), eq(campaignId), any(CreateBountyReservationRequest.class), any()))
                .thenReturn(reservationDto);

        when(calculationRepository.save(any(RewardCalculationRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        EvaluateRewardRequest evalReq = EvaluateRewardRequest.builder()
                .referralId(55L)
                .applicationId(77L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardObligationReference("OBL-REF-001")
                .build();

        RewardCalculationResultDto result = service.evaluateAndRecordReward(companyId, campaignId, evalReq, auth);

        assertNotNull(result);
        assertEquals(CalculationOutcome.ELIGIBLE, result.getEligibilityOutcome());
        assertEquals(0, new BigDecimal("1200.00").compareTo(result.getCalculatedRewardAmount()));
        assertTrue(result.getIsReserved());
        assertEquals("RES-2026-999", result.getReservationReference());
        verify(budgetReservationService).reserveBounty(eq(companyId), eq(campaignId), any(), any());
        verify(calculationRepository).save(any(RewardCalculationRecordEntity.class));
    }

    @Test
    @DisplayName("Evaluate Reward: Budget reservation failure records outcome INSUFFICIENT_BUDGET")
    void testEvaluateReward_InsufficientBudget_RecordsFailure() {
        mockCompanyAccess();

        BountyPolicyEntity policy = BountyPolicyEntity.builder()
                .id(policyId)
                .companyId(companyId)
                .campaignId(campaignId)
                .status(BountyPolicyStatus.ACTIVE)
                .bountyType(BountyType.FIXED_AMOUNT)
                .fixedBountyAmount(new BigDecimal("5000.00"))
                .currency("USD")
                .build();

        BountyPolicyVersionEntity version = BountyPolicyVersionEntity.builder()
                .id(50L)
                .policy(policy)
                .versionNumber(1)
                .fixedBountyAmount(new BigDecimal("5000.00"))
                .currency("USD")
                .status(BountyPolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByUpdatedAtDesc(companyId, campaignId, BountyPolicyStatus.ACTIVE))
                .thenReturn(Optional.of(policy));
        when(versionRepository.findFirstByPolicyIdOrderByVersionNumberDesc(policyId)).thenReturn(Optional.of(version));
        when(calculationRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), any())).thenReturn(Optional.empty());

        when(budgetReservationService.reserveBounty(eq(companyId), eq(campaignId), any(CreateBountyReservationRequest.class), any()))
                .thenThrow(new RuntimeException("Insufficient available campaign budget"));

        when(calculationRepository.save(any(RewardCalculationRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        EvaluateRewardRequest evalReq = EvaluateRewardRequest.builder()
                .referralId(55L)
                .applicationId(77L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardObligationReference("OBL-REF-002")
                .build();

        RewardCalculationResultDto result = service.evaluateAndRecordReward(companyId, campaignId, evalReq, auth);

        assertNotNull(result);
        assertEquals(CalculationOutcome.INSUFFICIENT_BUDGET, result.getEligibilityOutcome());
        assertFalse(result.getIsReserved());
        assertNull(result.getReservationReference());
        verify(calculationRepository).save(any(RewardCalculationRecordEntity.class));
    }

    @Test
    @DisplayName("Evaluate Reward: Idempotency returns existing calculation without re-evaluating")
    void testEvaluateReward_Idempotent_ReturnsExisting() {
        mockCompanyAccess();

        RewardCalculationRecordEntity existingRecord = RewardCalculationRecordEntity.builder()
                .calculationReference("CALC-EXISTING")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(55L)
                .applicationId(77L)
                .calculatedRewardAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .eligibilityOutcome(CalculationOutcome.ELIGIBLE)
                .rewardObligationReference("OBL-REF-003")
                .idempotencyKey("IDEM-KEY-999")
                .isReserved(true)
                .build();

        when(calculationRepository.findByIdempotencyKey("IDEM-KEY-999")).thenReturn(Optional.of(existingRecord));

        EvaluateRewardRequest evalReq = EvaluateRewardRequest.builder()
                .referralId(55L)
                .applicationId(77L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardObligationReference("OBL-REF-003")
                .idempotencyKey("IDEM-KEY-999")
                .build();

        RewardCalculationResultDto result = service.evaluateAndRecordReward(companyId, campaignId, evalReq, auth);

        assertNotNull(result);
        assertEquals("CALC-EXISTING", result.getCalculationReference());
        verifyNoInteractions(budgetReservationService);
    }

    @Test
    @DisplayName("Company Security: Non-member throws AccessDeniedException")
    void testSecurity_NonMember_AccessDenied() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(Company.builder().id(companyId).build()));
        when(userRepository.findByEmail("owner@company.com")).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 10L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () -> service.getPolicy(companyId, campaignId, policyId, auth));
    }
}

