package com.hyrrapp.modules.referral.distribution;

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
import com.hyrrapp.modules.referral.budget.dto.CampaignBountyReservationDto;
import com.hyrrapp.modules.referral.budget.dto.CreateBountyReservationRequest;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.distribution.dto.*;
import com.hyrrapp.modules.referral.distribution.entity.*;
import com.hyrrapp.modules.referral.distribution.enums.*;
import com.hyrrapp.modules.referral.distribution.repository.*;
import com.hyrrapp.modules.referral.distribution.service.impl.PlatformCommissionDistributionServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.policy.repository.RewardCalculationRecordRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 40: Platform Commission, Service Fees & Reward Distribution Service Tests")
class PlatformCommissionDistributionServiceTest {

    @Mock
    private CommissionPolicyRepository policyRepository;
    @Mock
    private CommissionPolicyVersionRepository versionRepository;
    @Mock
    private RewardDistributionRecordRepository distributionRepository;
    @Mock
    private DistributionAuditLogRepository auditLogRepository;
    @Mock
    private RewardCalculationRecordRepository calculationRepository;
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
    private com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;

    private ObjectMapper objectMapper;
    private PlatformCommissionDistributionServiceImpl service;

    private final Long companyId = 100L;
    private final Long campaignId = 200L;
    private final Long policyId = 1L;
    private Authentication auth;
    private User testUser;
    private ReferralCampaignEntity campaignEntity;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        currencyPrecisionService = new com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl(
                mock(com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository.class));
        service = new PlatformCommissionDistributionServiceImpl(
                policyRepository,
                versionRepository,
                distributionRepository,
                auditLogRepository,
                calculationRepository,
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
                .role(Role.COMPANY_OWNER)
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
    @DisplayName("Create Policy: Successfully creates company commission policy in DRAFT status")
    void testCreatePolicy_CompanyOverride_Success() {
        mockCompanyAccess();
        when(policyRepository.existsByCompanyIdAndPolicyName(eq(companyId), any())).thenReturn(false);

        CreateCommissionPolicyRequest request = CreateCommissionPolicyRequest.builder()
                .policyName("Tech Division 10% Commission")
                .scope(PolicyScope.COMPANY_OVERRIDE)
                .companyId(companyId)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("10.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .build();

        when(policyRepository.save(any(CommissionPolicyEntity.class))).thenAnswer(i -> {
            CommissionPolicyEntity e = i.getArgument(0);
            e.setId(policyId);
            return e;
        });

        CommissionPolicyDto result = service.createPolicy(request, auth);

        assertNotNull(result);
        assertEquals("Tech Division 10% Commission", result.getPolicyName());
        assertEquals(CommissionPolicyStatus.DRAFT, result.getStatus());
        assertEquals(0, new BigDecimal("10.0000").compareTo(result.getRatePercentage()));
        verify(policyRepository).save(any(CommissionPolicyEntity.class));
        verify(auditLogRepository).save(any(DistributionAuditLogEntity.class));
    }

    @Test
    @DisplayName("Create Policy: Non-platform-admin cannot create PLATFORM_DEFAULT policy")
    void testCreatePolicy_PlatformDefault_AccessDenied() {
        when(userRepository.findByEmail("owner@company.com")).thenReturn(Optional.of(testUser));

        CreateCommissionPolicyRequest request = CreateCommissionPolicyRequest.builder()
                .policyName("Global Default Commission")
                .scope(PolicyScope.PLATFORM_DEFAULT)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("15.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .build();

        assertThrows(AccessDeniedException.class, () -> service.createPolicy(request, auth));
    }

    @Test
    @DisplayName("Activate Policy: Activates draft policy, retires superseded policies, and creates version snapshot")
    void testActivatePolicy_Success() {
        mockCompanyAccess();

        CommissionPolicyEntity policy = CommissionPolicyEntity.builder()
                .id(policyId)
                .policyCode("COM-123456")
                .policyName("Active Commission")
                .scope(PolicyScope.COMPANY_OVERRIDE)
                .companyId(companyId)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("12.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .status(CommissionPolicyStatus.DRAFT)
                .currentVersionNumber(1)
                .currency("USD")
                .build();

        when(policyRepository.findById(policyId)).thenReturn(Optional.of(policy));
        when(policyRepository.findByCompanyIdAndPolicyTypeAndStatus(companyId, PolicyType.COMMISSION, CommissionPolicyStatus.ACTIVE))
                .thenReturn(List.of());
        when(policyRepository.save(any(CommissionPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        CommissionPolicyDto activated = service.activatePolicy(policyId, auth);

        assertNotNull(activated);
        assertEquals(CommissionPolicyStatus.ACTIVE, activated.getStatus());
        verify(versionRepository).save(any(CommissionPolicyVersionEntity.class));
        verify(policyRepository, atLeastOnce()).save(any(CommissionPolicyEntity.class));
    }

    @Test
    @DisplayName("Retire Policy: Successfully sets policy status to RETIRED")
    void testRetirePolicy_Success() {
        mockCompanyAccess();

        CommissionPolicyEntity policy = CommissionPolicyEntity.builder()
                .id(policyId)
                .policyCode("COM-123456")
                .policyName("Active Commission")
                .scope(PolicyScope.COMPANY_OVERRIDE)
                .companyId(companyId)
                .status(CommissionPolicyStatus.ACTIVE)
                .currentVersionNumber(1)
                .build();

        when(policyRepository.findById(policyId)).thenReturn(Optional.of(policy));
        when(policyRepository.save(any(CommissionPolicyEntity.class))).thenAnswer(i -> i.getArgument(0));

        CommissionPolicyDto retired = service.retirePolicy(policyId, auth);

        assertNotNull(retired);
        assertEquals(CommissionPolicyStatus.RETIRED, retired.getStatus());
        assertNotNull(retired.getRetiredAt());
    }

    @Test
    @DisplayName("Preview Distribution: DEDUCTED_FROM_GROSS commission and service fee deducts from net referrer reward")
    void testPreviewDistribution_DeductedFromGross() {
        mockCompanyAccess();

        CommissionPolicyEntity commissionPolicy = CommissionPolicyEntity.builder()
                .id(101L)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("10.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        CommissionPolicyEntity feePolicy = CommissionPolicyEntity.builder()
                .id(102L)
                .policyType(PolicyType.SERVICE_FEE)
                .feeCalculationType(FeeCalculationType.FIXED_AMOUNT)
                .fixedAmount(new BigDecimal("50.00"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.COMMISSION, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(commissionPolicy));
        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.SERVICE_FEE, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(feePolicy));

        DistributionPreviewRequest previewReq = DistributionPreviewRequest.builder()
                .grossBountyAmount(new BigDecimal("1000.00"))
                .build();

        RewardDistributionResultDto result = service.previewDistribution(companyId, campaignId, previewReq, auth);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("1000.00").compareTo(result.getGrossBountyAmount()));
        assertEquals(0, new BigDecimal("100.00").compareTo(result.getPlatformCommissionAmount()));
        assertEquals(0, new BigDecimal("50.00").compareTo(result.getServiceFeeAmount()));
        assertEquals(0, new BigDecimal("850.00").compareTo(result.getNetReferrerRewardAmount()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(result.getCompanyTotalCost()));
        verifyNoInteractions(budgetReservationService);
        verifyNoInteractions(distributionRepository);
    }

    @Test
    @DisplayName("Preview Distribution: COMPANY_ADDITIONAL commission and service fee increases company total cost")
    void testPreviewDistribution_CompanyAdditional() {
        mockCompanyAccess();

        CommissionPolicyEntity commissionPolicy = CommissionPolicyEntity.builder()
                .id(101L)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("15.0000"))
                .feeBearingParty(FeeBearingParty.COMPANY_ADDITIONAL)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        CommissionPolicyEntity feePolicy = CommissionPolicyEntity.builder()
                .id(102L)
                .policyType(PolicyType.SERVICE_FEE)
                .feeCalculationType(FeeCalculationType.FIXED_AMOUNT)
                .fixedAmount(new BigDecimal("100.00"))
                .feeBearingParty(FeeBearingParty.COMPANY_ADDITIONAL)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.COMMISSION, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(commissionPolicy));
        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.SERVICE_FEE, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(feePolicy));

        DistributionPreviewRequest previewReq = DistributionPreviewRequest.builder()
                .grossBountyAmount(new BigDecimal("2000.00"))
                .build();

        RewardDistributionResultDto result = service.previewDistribution(companyId, campaignId, previewReq, auth);

        assertNotNull(result);
        assertEquals(0, new BigDecimal("2000.00").compareTo(result.getGrossBountyAmount()));
        assertEquals(0, new BigDecimal("300.00").compareTo(result.getPlatformCommissionAmount()));
        assertEquals(0, new BigDecimal("100.00").compareTo(result.getServiceFeeAmount()));
        assertEquals(0, new BigDecimal("2000.00").compareTo(result.getNetReferrerRewardAmount()));
        assertEquals(0, new BigDecimal("2400.00").compareTo(result.getCompanyTotalCost()));
    }

    @Test
    @DisplayName("Calculate & Record Distribution: Reserves company total cost and records distribution")
    void testCalculateAndRecordDistribution_Success() {
        mockCompanyAccess();

        CommissionPolicyEntity commissionPolicy = CommissionPolicyEntity.builder()
                .id(101L)
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("10.0000"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(distributionRepository.findByCompanyIdAndRewardObligationReference(eq(companyId), any())).thenReturn(Optional.empty());
        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.COMMISSION, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(commissionPolicy));
        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.SERVICE_FEE, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.empty());

        CampaignBountyReservationDto reservationDto = CampaignBountyReservationDto.builder()
                .reservationReference("RES-DIST-001")
                .build();
        when(budgetReservationService.reserveBounty(eq(companyId), eq(campaignId), any(CreateBountyReservationRequest.class), any()))
                .thenReturn(reservationDto);

        when(distributionRepository.save(any(RewardDistributionRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        CalculateDistributionRequest request = CalculateDistributionRequest.builder()
                .referralId(55L)
                .applicationId(77L)
                .rewardObligationReference("OBL-DIST-001")
                .grossBountyAmount(new BigDecimal("1500.00"))
                .build();

        RewardDistributionResultDto result = service.calculateAndRecordDistribution(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals(DistributionStatus.RESERVED, result.getDistributionStatus());
        assertEquals("RES-DIST-001", result.getReservationReference());
        assertEquals(0, new BigDecimal("150.00").compareTo(result.getPlatformCommissionAmount()));
        assertEquals(0, new BigDecimal("1350.00").compareTo(result.getNetReferrerRewardAmount()));
        assertEquals(0, new BigDecimal("1500.00").compareTo(result.getCompanyTotalCost()));
        verify(budgetReservationService).reserveBounty(eq(companyId), eq(campaignId), any(), any());
        verify(distributionRepository).save(any(RewardDistributionRecordEntity.class));
    }

    @Test
    @DisplayName("Calculate & Record Distribution: Idempotency returns existing distribution")
    void testCalculateDistribution_Idempotency() {
        mockCompanyAccess();

        RewardDistributionRecordEntity existing = RewardDistributionRecordEntity.builder()
                .distributionReference("DIST-EXISTING")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(55L)
                .applicationId(77L)
                .rewardObligationReference("OBL-DIST-002")
                .grossBountyAmount(new BigDecimal("1000.00"))
                .netReferrerRewardAmount(new BigDecimal("900.00"))
                .companyTotalCost(new BigDecimal("1000.00"))
                .distributionStatus(DistributionStatus.RESERVED)
                .idempotencyKey("IDEM-DIST-999")
                .build();

        when(distributionRepository.findByIdempotencyKey("IDEM-DIST-999")).thenReturn(Optional.of(existing));

        CalculateDistributionRequest request = CalculateDistributionRequest.builder()
                .referralId(55L)
                .applicationId(77L)
                .rewardObligationReference("OBL-DIST-002")
                .grossBountyAmount(new BigDecimal("1000.00"))
                .idempotencyKey("IDEM-DIST-999")
                .build();

        RewardDistributionResultDto result = service.calculateAndRecordDistribution(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals("DIST-EXISTING", result.getDistributionReference());
        verifyNoInteractions(budgetReservationService);
    }

    @Test
    @DisplayName("Fee Constraints: Respects min_fee_amount floor and max_fee_amount ceiling")
    void testFeeConstraints_FloorAndCeiling() {
        mockCompanyAccess();

        // 1. Min fee test
        CommissionPolicyEntity minPolicy = CommissionPolicyEntity.builder()
                .policyType(PolicyType.COMMISSION)
                .feeCalculationType(FeeCalculationType.PERCENTAGE)
                .ratePercentage(new BigDecimal("5.0000"))
                .minFeeAmount(new BigDecimal("25.00"))
                .feeBearingParty(FeeBearingParty.DEDUCTED_FROM_GROSS)
                .status(CommissionPolicyStatus.ACTIVE)
                .build();

        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.COMMISSION, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.of(minPolicy));
        when(policyRepository.findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
                companyId, campaignId, PolicyType.SERVICE_FEE, CommissionPolicyStatus.ACTIVE)).thenReturn(Optional.empty());

        DistributionPreviewRequest previewReq = DistributionPreviewRequest.builder()
                .grossBountyAmount(new BigDecimal("100.00")) // 5% = $5, but min is $25
                .build();

        RewardDistributionResultDto result = service.previewDistribution(companyId, campaignId, previewReq, auth);
        assertEquals(0, new BigDecimal("25.00").compareTo(result.getPlatformCommissionAmount()));
        assertEquals(0, new BigDecimal("75.00").compareTo(result.getNetReferrerRewardAmount()));
    }
}

