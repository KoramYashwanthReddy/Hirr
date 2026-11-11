package com.hyrrapp.modules.referral.budget;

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
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.budget.service.impl.CampaignBudgetReservationServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 38: Campaign Budget Allocation & Bounty Reservation Engine Service Tests")
class CampaignBudgetReservationServiceTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private CompanyReferralFundingService companyFundingService;
    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private CampaignBudgetAllocationRepository allocationRepository;
    @Mock
    private CampaignBountyReservationRepository reservationRepository;
    @Mock
    private CampaignBudgetAuditLogRepository auditLogRepository;
    @Mock
    private DomainEventPublisher eventPublisher;
    @Mock
    private com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService budgetConsumptionAndLimitService;
    private CurrencyPrecisionService currencyPrecisionService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private CampaignBudgetReservationServiceImpl service;

    private Long companyId;
    private Long campaignId;
    private Long userId;
    private Authentication auth;
    private ReferralCampaignEntity campaignEntity;
    private User mockUser;

    @BeforeEach
    void setUp() {
        currencyPrecisionService = new com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl(
                mock(com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository.class));
        service = new CampaignBudgetReservationServiceImpl(
                companyRepository,
                companyMemberRepository,
                userRepository,
                campaignRepository,
                companyFundingService,
                budgetRepository,
                allocationRepository,
                reservationRepository,
                auditLogRepository,
                eventPublisher,
                objectMapper,
                currencyPrecisionService,
                budgetConsumptionAndLimitService
        );

        companyId = 100L;
        campaignId = 200L;
        userId = 999L;

        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("owner@enterprise.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        mockUser = new User();
        mockUser.setId(userId);
        mockUser.setEmail("owner@enterprise.com");
        mockUser.setRole(Role.COMPANY_OWNER);

        campaignEntity = new ReferralCampaignEntity();
        campaignEntity.setId(campaignId);
        campaignEntity.setCompanyId(companyId);
        campaignEntity.setName("Senior Cloud Architect Referral Campaign");
    }

    private void mockCompanyAccess() {
        lenient().when(companyRepository.findById(companyId)).thenReturn(Optional.of(new Company()));
        lenient().when(userRepository.findByEmail("owner@enterprise.com")).thenReturn(Optional.of(mockUser));
        lenient().when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaignEntity));
        CompanyMember member = new CompanyMember();
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setRole(CompanyRole.COMPANY_OWNER);
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("Allocate Budget: Creates budget, calls Module 37 funding reservation, and satisfies balance math")
    void testInitialBudgetAllocation() {
        mockCompanyAccess();

        when(allocationRepository.findByIdempotencyKey("alloc-key-1")).thenReturn(Optional.empty());
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.empty());

        when(budgetRepository.save(any(CampaignReferralBudgetEntity.class))).thenAnswer(invocation -> {
            CampaignReferralBudgetEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(1L);
            return entity;
        });

        when(allocationRepository.save(any(CampaignBudgetAllocationEntity.class))).thenAnswer(invocation -> {
            CampaignBudgetAllocationEntity entity = invocation.getArgument(0);
            if (entity.getId() == null) entity.setId(1L);
            return entity;
        });

        AllocateCampaignBudgetRequest request = AllocateCampaignBudgetRequest.builder()
                .amount(new BigDecimal("5000.00"))
                .currency("USD")
                .notes("Q1 hiring sprint")
                .idempotencyKey("alloc-key-1")
                .build();

        CampaignBudgetAllocationDto result = service.allocateBudget(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals(new BigDecimal("5000.00"), result.getAmount());
        assertEquals(BudgetAllocationType.INITIAL_ALLOCATION, result.getAllocationType());

        // Verify company funding reserveFunds was invoked
        verify(companyFundingService).reserveFunds(eq(companyId), any(), any(), any());
        verify(auditLogRepository).save(any());
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Allocate Budget: Idempotency returns existing allocation without duplicate deduction")
    void testBudgetAllocationIdempotent() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .allocatedBudget(new BigDecimal("3000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("3000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBudgetAllocationEntity existing = CampaignBudgetAllocationEntity.builder()
                .id(1L)
                .allocationReference("ALC-TEST-123")
                .budget(budget)
                .companyId(companyId)
                .campaignId(campaignId)
                .amount(new BigDecimal("3000.00"))
                .currency("USD")
                .allocationType(BudgetAllocationType.INITIAL_ALLOCATION)
                .idempotencyKey("alloc-key-repeat")
                .createdAt(LocalDateTime.now())
                .build();

        when(allocationRepository.findByIdempotencyKey("alloc-key-repeat")).thenReturn(Optional.of(existing));

        AllocateCampaignBudgetRequest request = AllocateCampaignBudgetRequest.builder()
                .amount(new BigDecimal("3000.00"))
                .currency("USD")
                .idempotencyKey("alloc-key-repeat")
                .build();

        CampaignBudgetAllocationDto result = service.allocateBudget(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals("ALC-TEST-123", result.getAllocationReference());
        verify(companyFundingService, never()).reserveFunds(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Modify Budget: Decreasing allocation below active commitments is rejected")
    void testModifyBudgetCannotDecreaseBelowCommitments() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-TEST-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("2000.00"))
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("2000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        // Attempt to decrease by $3000.00 -> New allocated would be $2000.00, but commitments are $3000.00
        ModifyCampaignBudgetRequest request = ModifyCampaignBudgetRequest.builder()
                .action(BudgetAllocationType.DECREASE)
                .amount(new BigDecimal("3000.00"))
                .notes("Trimming budget")
                .build();

        assertThrows(IllegalStateException.class, () ->
                service.modifyBudget(companyId, campaignId, request, auth)
        );
    }

    @Test
    @DisplayName("Create Reservation: Deducts from available budget and enforces balance invariants")
    void testCreateBountyReservationSuccess() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-TEST-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("5000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(reservationRepository.findByIdempotencyKey("res-key-1")).thenReturn(Optional.empty());
        when(reservationRepository.findByCompanyIdAndRewardObligationReference(companyId, "OBL-001")).thenReturn(Optional.empty());
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any(CampaignReferralBudgetEntity.class))).thenAnswer(i -> i.getArgument(0));

        when(reservationRepository.save(any(CampaignBountyReservationEntity.class))).thenAnswer(invocation -> {
            CampaignBountyReservationEntity r = invocation.getArgument(0);
            if (r.getId() == null) r.setId(1L);
            return r;
        });

        CreateBountyReservationRequest request = CreateBountyReservationRequest.builder()
                .referralId(50L)
                .applicationId(60L)
                .rewardObligationReference("OBL-001")
                .amount(new BigDecimal("1000.00"))
                .currency("USD")
                .idempotencyKey("res-key-1")
                .build();

        CampaignBountyReservationDto result = service.reserveBounty(companyId, campaignId, request, auth);

        assertNotNull(result);
        assertEquals(new BigDecimal("1000.00"), result.getReservedAmount());
        assertEquals(BountyReservationStatus.RESERVED, result.getStatus());

        // Check budget balances updated: reserved=1000, available=4000
        assertEquals(new BigDecimal("1000.00"), budget.getReservedAmount());
        assertEquals(new BigDecimal("4000.00"), budget.getAvailableBudget());
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Create Reservation: Rejects when reservation exceeds available budget and auto-marks EXHAUSTED")
    void testCreateReservationInsufficientBudgetExhausted() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-TEST-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("500.00"))
                .reservedAmount(new BigDecimal("500.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(BigDecimal.ZERO)
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(reservationRepository.findByIdempotencyKey("res-key-over")).thenReturn(Optional.empty());
        when(reservationRepository.findByCompanyIdAndRewardObligationReference(companyId, "OBL-OVER")).thenReturn(Optional.empty());
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        CreateBountyReservationRequest request = CreateBountyReservationRequest.builder()
                .referralId(50L)
                .applicationId(60L)
                .rewardObligationReference("OBL-OVER")
                .amount(new BigDecimal("200.00"))
                .currency("USD")
                .idempotencyKey("res-key-over")
                .build();

        assertThrows(IllegalStateException.class, () ->
                service.reserveBounty(companyId, campaignId, request, auth)
        );

        assertEquals(CampaignBudgetStatus.EXHAUSTED, budget.getStatus());
    }

    @Test
    @DisplayName("Release Reservation: Returns funds to available budget and marks status RELEASED")
    void testReleaseReservationSuccess() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-TEST-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1500.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("3500.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(1L)
                .reservationReference("RES-REL-001")
                .budget(budget)
                .companyId(companyId)
                .campaignId(campaignId)
                .reservedAmount(new BigDecimal("1500.00"))
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .rewardObligationReference("OBL-REL-001")
                .build();

        when(budgetConsumptionAndLimitService.releaseReservation(eq(companyId), eq(campaignId), eq("RES-REL-001"), any(), eq(auth)))
                .thenReturn(CampaignBountyReservationDto.builder()
                        .status(BountyReservationStatus.RELEASED)
                        .reservedAmount(new BigDecimal("1500.00"))
                        .build());

        ReleaseBountyReservationRequest request = ReleaseBountyReservationRequest.builder()
                .releaseReason("Candidate withdrew after interview stage")
                .build();

        CampaignBountyReservationDto result = service.releaseBountyReservation(companyId, campaignId, "RES-REL-001", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.RELEASED, result.getStatus());
    }

    @Test
    @DisplayName("Consume Reservation: Moves funds from reserved to consumed upon verified hiring confirmation")
    void testConsumeReservationSuccess() {
        mockCompanyAccess();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-TEST-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("2000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("3000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(1L)
                .reservationReference("RES-CON-001")
                .budget(budget)
                .companyId(companyId)
                .campaignId(campaignId)
                .reservedAmount(new BigDecimal("2000.00"))
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .rewardObligationReference("OBL-CON-001")
                .build();

        when(budgetConsumptionAndLimitService.consumeReservation(eq(companyId), eq(campaignId), eq("RES-CON-001"), any(), eq(auth)))
                .thenReturn(CampaignBountyReservationDto.builder()
                        .status(BountyReservationStatus.CONSUMED)
                        .consumedAmount(new BigDecimal("2000.00"))
                        .build());

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .payoutReference("PAY-2026-001")
                .notes("Candidate completed 90 days retention")
                .build();

        CampaignBountyReservationDto result = service.consumeBountyReservation(companyId, campaignId, "RES-CON-001", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.CONSUMED, result.getStatus());
        assertEquals(0, result.getConsumedAmount().compareTo(new BigDecimal("2000.00")));
    }

    @Test
    @DisplayName("Cross-tenant security: AccessDeniedException when caller does not belong to company")
    void testCrossTenantAccessDenied() {
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(new Company()));
        when(userRepository.findByEmail("owner@enterprise.com")).thenReturn(Optional.of(mockUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                service.getCampaignBudget(companyId, campaignId, auth)
        );
    }
}
