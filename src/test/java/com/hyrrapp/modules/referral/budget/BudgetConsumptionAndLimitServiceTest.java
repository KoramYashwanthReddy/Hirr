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
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.exception.FinancialLimitExceededException;
import com.hyrrapp.modules.referral.budget.exception.FinancialLockEngagedException;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.budget.service.impl.BudgetConsumptionAndLimitServiceImpl;
import com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 42: Budget Consumption, Reservation Release & Financial Limit Enforcement Tests")
class BudgetConsumptionAndLimitServiceTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CampaignReferralBudgetRepository budgetRepository;
    @Mock
    private CampaignBountyReservationRepository reservationRepository;
    @Mock
    private ReferralBudgetConsumptionRecordRepository consumptionRecordRepository;
    @Mock
    private ReferralFinancialLimitRepository financialLimitRepository;
    @Mock
    private CampaignBudgetAuditLogRepository auditLogRepository;
    @Mock
    private DomainEventPublisher eventPublisher;

    private CurrencyPrecisionService currencyPrecisionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private BudgetConsumptionAndLimitServiceImpl service;

    private Long companyId;
    private Long campaignId;
    private Long userId;
    private Authentication auth;
    private User mockUser;

    @BeforeEach
    void setUp() {
        currencyPrecisionService = new CurrencyPrecisionServiceImpl(mock(SupportedCurrencyRepository.class));
        service = new BudgetConsumptionAndLimitServiceImpl(
                companyRepository,
                companyMemberRepository,
                userRepository,
                budgetRepository,
                reservationRepository,
                consumptionRecordRepository,
                financialLimitRepository,
                auditLogRepository,
                currencyPrecisionService,
                eventPublisher,
                objectMapper
        );

        companyId = 10L;
        campaignId = 20L;
        userId = 100L;

        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("admin@company.com")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        mockUser = new User();
        mockUser.setId(userId);
        mockUser.setEmail("admin@company.com");
        mockUser.setRole(Role.COMPANY_OWNER);

        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(userId)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(mockUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(member));
    }

    private CampaignReferralBudgetEntity createTestBudget() {
        return CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budgetCode("CRB-2026-001")
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(new BigDecimal("2000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("8000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();
    }

    private CampaignBountyReservationEntity createTestReservation(CampaignReferralBudgetEntity budget) {
        return CampaignBountyReservationEntity.builder()
                .id(1L)
                .reservationReference("RES-2026-TEST")
                .budget(budget)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(55L)
                .applicationId(77L)
                .rewardObligationReference("OBL-2026-001")
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .isPartiallyConsumed(false)
                .holdExpiresAt(LocalDateTime.now().plusDays(30))
                .build();
    }

    @Test
    @DisplayName("Full Consumption: Consumes entire reservation balance, updating budget and reservation to CONSUMED")
    void testFullConsumptionSuccess() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .payoutReference("PAY-2026-100")
                .notes("Successful candidate hire and verified completion")
                .build();

        CampaignBountyReservationDto result = service.consumeReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.CONSUMED, result.getStatus());
        assertEquals(0, result.getConsumedAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, result.getRemainingReservedAmount().compareTo(BigDecimal.ZERO));

        // Budget balances check: reserved decreased, consumed increased, available unchanged
        assertEquals(0, budget.getReservedAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, budget.getConsumedAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("8000.00")));

        verify(consumptionRecordRepository).save(any(ReferralBudgetConsumptionRecordEntity.class));
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Partial Consumption: Consumes portion of reservation, keeping remainder in PARTIALLY_CONSUMED status")
    void testPartialConsumptionSuccess() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("400.00"))
                .payoutReference("PAY-MILESTONE-1")
                .notes("Milestone 1 interview pass payout")
                .build();

        CampaignBountyReservationDto result = service.consumeReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.PARTIALLY_CONSUMED, result.getStatus());
        assertTrue(result.isPartiallyConsumed());
        assertEquals(0, result.getConsumedAmount().compareTo(new BigDecimal("400.00")));
        assertEquals(0, result.getRemainingReservedAmount().compareTo(new BigDecimal("600.00")));

        // Budget: reserved decreased by 400, consumed increased by 400, available unchanged
        assertEquals(0, budget.getReservedAmount().compareTo(new BigDecimal("1600.00")));
        assertEquals(0, budget.getConsumedAmount().compareTo(new BigDecimal("400.00")));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("8000.00")));

        verify(consumptionRecordRepository).save(any(ReferralBudgetConsumptionRecordEntity.class));
    }

    @Test
    @DisplayName("Partial Consumption with Release Remaining: Consumes partial amount and returns unconsumed balance to available budget")
    void testPartialConsumptionWithReleaseRemaining() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("400.00"))
                .releaseRemaining(true)
                .payoutReference("PAY-FINAL-ADJUSTED")
                .notes("Final partial bounty payment, remaining released back to campaign")
                .build();

        CampaignBountyReservationDto result = service.consumeReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.CONSUMED, result.getStatus());
        assertEquals(0, result.getConsumedAmount().compareTo(new BigDecimal("400.00")));
        assertEquals(0, result.getRemainingReservedAmount().compareTo(BigDecimal.ZERO));

        // Math check: reserved reduced by 1000, consumed increased by 400, available increased by 600
        assertEquals(0, budget.getReservedAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, budget.getConsumedAmount().compareTo(new BigDecimal("400.00")));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("8600.00")));
        // Invariant check: available == allocated - reserved - consumed
        assertEquals(budget.getAllocatedBudget().subtract(budget.getReservedAmount()).subtract(budget.getConsumedAmount()),
                budget.getAvailableBudget());
    }

    @Test
    @DisplayName("Idempotent Consumption: Repeat request with existing idempotency key returns state without double deduction")
    void testIdempotentConsumption() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);
        reservation.setStatus(BountyReservationStatus.CONSUMED);
        reservation.setConsumedAmount(new BigDecimal("1000.00"));
        reservation.setRemainingReservedAmount(BigDecimal.ZERO);

        ReferralBudgetConsumptionRecordEntity existingRecord = ReferralBudgetConsumptionRecordEntity.builder()
                .id(99L)
                .idempotencyKey("IDEMP-KEY-TEST")
                .reservation(reservation)
                .build();

        when(consumptionRecordRepository.findByIdempotencyKey("IDEMP-KEY-TEST")).thenReturn(Optional.of(existingRecord));

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .idempotencyKey("IDEMP-KEY-TEST")
                .build();

        CampaignBountyReservationDto result = service.consumeReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.CONSUMED, result.getStatus());
        verify(budgetRepository, never()).save(any());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Excess Consumption: Rejects consumption greater than remaining reserved balance with BadRequestException")
    void testExcessConsumptionRejected() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);
        reservation.setRemainingReservedAmount(new BigDecimal("300.00"));

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));

        ConsumeBountyReservationRequest request = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("500.00"))
                .build();

        assertThrows(BadRequestException.class, () ->
                service.consumeReservation(companyId, campaignId, "RES-2026-TEST", request, auth));
    }

    @Test
    @DisplayName("Full Release: Releases entire unconsumed reservation balance back to available budget")
    void testFullReleaseSuccess() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReleaseBountyReservationRequest request = ReleaseBountyReservationRequest.builder()
                .releaseReason("Candidate rejected by client")
                .build();

        CampaignBountyReservationDto result = service.releaseReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.RELEASED, result.getStatus());
        assertEquals(0, result.getRemainingReservedAmount().compareTo(BigDecimal.ZERO));

        // Math check: reserved decreased by 1000, available increased by 1000
        assertEquals(0, budget.getReservedAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("9000.00")));
        verify(eventPublisher).publish(any());
    }

    @Test
    @DisplayName("Partial Release: Releases partial unconsumed amount back to available budget")
    void testPartialReleaseSuccess() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity reservation = createTestReservation(budget);

        when(reservationRepository.findWithLockByReservationReference("RES-2026-TEST")).thenReturn(Optional.of(reservation));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReleaseBountyReservationRequest request = ReleaseBountyReservationRequest.builder()
                .amount(new BigDecimal("300.00"))
                .releaseReason("Partial release of excess reserve")
                .build();

        CampaignBountyReservationDto result = service.releaseReservation(companyId, campaignId, "RES-2026-TEST", request, auth);

        assertNotNull(result);
        assertEquals(0, result.getRemainingReservedAmount().compareTo(new BigDecimal("700.00")));
        assertEquals(0, budget.getReservedAmount().compareTo(new BigDecimal("1700.00")));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("8300.00")));
    }

    @Test
    @DisplayName("Financial Lock Enforcement: Rejects reservation or consumption when administrative financial lock is engaged")
    void testFinancialLockEnforced() {
        ReferralFinancialLimitEntity limit = ReferralFinancialLimitEntity.builder()
                .companyId(companyId)
                .isFinancialLocked(true)
                .lockReason("Suspicious referral pattern investigation in progress")
                .build();

        when(financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId)).thenReturn(Optional.of(limit));

        assertThrows(FinancialLockEngagedException.class, () ->
                service.checkAndEnforceReservationLimits(companyId, campaignId, new BigDecimal("500.00"), "USD"));
    }

    @Test
    @DisplayName("Limit Enforcement: Rejects reservation exceeding maximum individual reservation limit")
    void testMaxIndividualReservationExceeded() {
        ReferralFinancialLimitEntity limit = ReferralFinancialLimitEntity.builder()
                .companyId(companyId)
                .maxIndividualReservation(new BigDecimal("2000.00"))
                .isFinancialLocked(false)
                .build();

        when(financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId)).thenReturn(Optional.of(limit));

        assertThrows(FinancialLimitExceededException.class, () ->
                service.checkAndEnforceReservationLimits(companyId, campaignId, new BigDecimal("2500.00"), "USD"));
    }

    @Test
    @DisplayName("Limit Enforcement: Rejects reservation exceeding max outstanding active reservations commitment")
    void testMaxOutstandingReservationsExceeded() {
        ReferralFinancialLimitEntity limit = ReferralFinancialLimitEntity.builder()
                .companyId(companyId)
                .maxOutstandingReservationsAmount(new BigDecimal("5000.00"))
                .isFinancialLocked(false)
                .build();

        when(financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId)).thenReturn(Optional.of(limit));
        when(reservationRepository.sumActiveReservedAmountByCompanyId(companyId, "USD")).thenReturn(new BigDecimal("4500.00"));

        assertThrows(FinancialLimitExceededException.class, () ->
                service.checkAndEnforceReservationLimits(companyId, campaignId, new BigDecimal("1000.00"), "USD"));
    }

    @Test
    @DisplayName("Expire Stale Reservations: Identifies expired reservations, restores funds to budget, and marks as EXPIRED")
    void testExpireStaleReservations() {
        CampaignReferralBudgetEntity budget = createTestBudget();
        CampaignBountyReservationEntity staleRes = createTestReservation(budget);
        staleRes.setHoldExpiresAt(LocalDateTime.now().minusDays(1));

        when(reservationRepository.findExpiredActiveReservations(eq(companyId), any(LocalDateTime.class)))
                .thenReturn(List.of(staleRes));
        when(budgetRepository.findWithLockById(1L)).thenReturn(Optional.of(budget));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ExpiredReservationsSummaryDto summary = service.expireStaleReservations(companyId, auth);

        assertNotNull(summary);
        assertEquals(1, summary.getExpiredCount());
        assertEquals(0, summary.getTotalAmountReleased().compareTo(new BigDecimal("1000.00")));
        assertEquals(BountyReservationStatus.EXPIRED, staleRes.getStatus());
        assertEquals(0, staleRes.getRemainingReservedAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, budget.getAvailableBudget().compareTo(new BigDecimal("9000.00")));
        verify(eventPublisher).publish(any());
    }
}

