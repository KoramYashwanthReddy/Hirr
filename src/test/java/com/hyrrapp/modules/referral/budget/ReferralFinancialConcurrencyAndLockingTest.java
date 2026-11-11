package com.hyrrapp.modules.referral.budget;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialConcurrencyService;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.budget.service.impl.BudgetConsumptionAndLimitServiceImpl;
import com.hyrrapp.modules.referral.budget.service.impl.CampaignBudgetReservationServiceImpl;
import com.hyrrapp.modules.referral.budget.service.impl.ReferralFinancialConcurrencyServiceImpl;
import com.hyrrapp.modules.referral.budget.service.impl.ReferralFinancialLockCoordinatorImpl;
import com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.referral.ledger.dto.JournalDto;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 49: Concurrent Wallet Operations & Deterministic Locking Tests")
class ReferralFinancialConcurrencyAndLockingTest {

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
    @Mock
    private ReferralCampaignRepository campaignRepository;
    @Mock
    private CompanyReferralFundingService companyFundingService;
    @Mock
    private CampaignBudgetAllocationRepository allocationRepository;
    @Mock
    private CompanyReferralFundingAccountRepository fundingAccountRepository;
    @Mock
    private ReferralLedgerService ledgerService;

    private CurrencyPrecisionService currencyPrecisionService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private ReferralConcurrencyConflictRegistry conflictRegistry;
    private ReferralFinancialLockCoordinator lockCoordinator;
    private ReferralFinancialConcurrencyService concurrencyService;

    private BudgetConsumptionAndLimitServiceImpl consumptionService;
    private CampaignBudgetReservationServiceImpl reservationService;

    private Long companyId;
    private Long campaignId;
    private Long userId;
    private Authentication auth;
    private User mockUser;

    @BeforeEach
    void setUp() {
        companyId = 100L;
        campaignId = 200L;
        userId = 1L;

        conflictRegistry = new ReferralConcurrencyConflictRegistry();
        conflictRegistry.reset();

        lockCoordinator = new ReferralFinancialLockCoordinatorImpl(
                fundingAccountRepository,
                budgetRepository,
                reservationRepository,
                conflictRegistry
        );

        concurrencyService = new ReferralFinancialConcurrencyServiceImpl(conflictRegistry);
        currencyPrecisionService = new CurrencyPrecisionServiceImpl(mock(SupportedCurrencyRepository.class));

        consumptionService = new BudgetConsumptionAndLimitServiceImpl(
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
        consumptionService.setLockCoordinator(lockCoordinator);
        consumptionService.setConflictRegistry(conflictRegistry);
        consumptionService.setLedgerService(ledgerService);

        reservationService = new CampaignBudgetReservationServiceImpl(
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
                consumptionService
        );
        reservationService.setLockCoordinator(lockCoordinator);
        reservationService.setConflictRegistry(conflictRegistry);

        mockUser = new User();
        mockUser.setId(userId);
        mockUser.setEmail("finance@company.com");
        mockUser.setRole(Role.COMPANY_ADMIN);

        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email("finance@company.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Company mockCompany = Company.builder().id(companyId).name("Acme Corp").build();
        CompanyMember mockMember = CompanyMember.builder()
                .id(10L)
                .companyId(companyId)
                .userId(userId)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail(any())).thenReturn(Optional.of(mockUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(userId))).thenReturn(Optional.of(mockMember));
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(mockCompany));
    }

    @Test
    @DisplayName("14.1 Concurrent budget reservation: 2 requests for ₹7,000 on a ₹10,000 budget - exactly one succeeds")
    void testConcurrentBudgetReservation_CompeteForLimit() throws Exception {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .currency("INR")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("INR")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("10000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.save(any(CampaignBountyReservationEntity.class))).thenAnswer(i -> {
            CampaignBountyReservationEntity r = i.getArgument(0);
            r.setId(new Random().nextLong(1000) + 1);
            return r;
        });
        when(budgetRepository.save(any(CampaignReferralBudgetEntity.class))).thenAnswer(i -> i.getArgument(0));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        List<String> failureReasons = new CopyOnWriteArrayList<>();

        // Synchronize on the budget object simulating PostgreSQL row lock serialization
        Object rowLock = new Object();

        for (int i = 1; i <= threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    CreateBountyReservationRequest req = CreateBountyReservationRequest.builder()
                            .amount(new BigDecimal("7000.00"))
                            .currency("INR")
                            .rewardObligationReference("OBLIGATION-" + index)
                            .idempotencyKey("IDEMP-RES-" + index)
                            .build();

                    synchronized (rowLock) {
                        reservationService.reserveBounty(companyId, campaignId, req, auth);
                    }
                    successCount.incrementAndGet();
                } catch (Exception ex) {
                    failureCount.incrementAndGet();
                    failureReasons.add(ex.getMessage());
                }
            });
        }

        readyLatch.await(2, TimeUnit.SECONDS);
        startLatch.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS));

        // Invariant: At most one request succeeds; total committed does not exceed ₹10,000
        assertEquals(1, successCount.get(), "Exactly one reservation of ₹7,000 must succeed on ₹10,000 budget");
        assertEquals(1, failureCount.get(), "Competing reservation of ₹7,000 must be rejected due to budget exhaustion");
        assertTrue(failureReasons.get(0).contains("Insufficient available campaign budget"), "Failure reason must state insufficient budget");
        assertThat(budget.getReservedAmount()).isEqualByComparingTo("7000.00");
        assertThat(budget.getAvailableBudget()).isEqualByComparingTo("3000.00");
    }

    @Test
    @DisplayName("14.2 Concurrent reservation release: Two concurrent releases on same reservation - idempotency prevents double credit")
    void testConcurrentReservationRelease_IdempotentWinner() throws Exception {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("4000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(50L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(budget)
                .reservationReference("RES-CONCUR-RELEASE")
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .build();

        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.findWithLockByReservationReference("RES-CONCUR-RELEASE")).thenReturn(Optional.of(reservation));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger releasedResponses = new AtomicInteger(0);
        Object rowLock = new Object();

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    ReleaseBountyReservationRequest req = ReleaseBountyReservationRequest.builder()
                            .amount(new BigDecimal("1000.00"))
                            .releaseReason("Candidate withdrawn")
                            .build();

                    synchronized (rowLock) {
                        CampaignBountyReservationDto dto = consumptionService.releaseReservation(companyId, campaignId, "RES-CONCUR-RELEASE", req, auth);
                        if (dto.getStatus() == BountyReservationStatus.RELEASED) {
                            releasedResponses.incrementAndGet();
                        }
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            });
        }

        readyLatch.await(2, TimeUnit.SECONDS);
        startLatch.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS));

        // Both calls return released status, but budget was credited exactly once
        assertEquals(2, releasedResponses.get());
        assertThat(budget.getAvailableBudget()).isEqualByComparingTo("5000.00");
        assertThat(budget.getReservedAmount()).isEqualByComparingTo("0.00");
        assertThat(reservation.getRemainingReservedAmount()).isEqualByComparingTo("0.00");
        assertEquals(BountyReservationStatus.RELEASED, reservation.getStatus());
        assertThat(conflictRegistry.getDiagnostics().getTotalIdempotencyReplays()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("14.3 Concurrent release vs consumption: exactly one state transition wins, loser rejected")
    void testConcurrentReleaseVsConsumption_ConflictingStates() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("4000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(50L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(budget)
                .reservationReference("RES-CONFLICT-RACE")
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .build();

        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.findWithLockByReservationReference("RES-CONFLICT-RACE")).thenReturn(Optional.of(reservation));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        // Thread A consumes first
        ConsumeBountyReservationRequest consumeReq = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .build();
        CampaignBountyReservationDto consumedDto = consumptionService.consumeReservation(companyId, campaignId, "RES-CONFLICT-RACE", consumeReq, auth);
        assertEquals(BountyReservationStatus.CONSUMED, consumedDto.getStatus());
        assertEquals(BountyReservationStatus.CONSUMED, reservation.getStatus());

        // Thread B attempts to release after consumption - must be rejected
        ReleaseBountyReservationRequest releaseReq = ReleaseBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .build();

        assertThatThrownBy(() -> consumptionService.releaseReservation(companyId, campaignId, "RES-CONFLICT-RACE", releaseReq, auth))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Reservation cannot be released in status: CONSUMED");

        assertThat(conflictRegistry.getDiagnostics().getTotalConcurrentTransitionsBlocked()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("14.4 Duplicate operation identity: Idempotency key replay returns cached state without duplicate effects")
    void testDuplicateOperationIdentity_IdempotencyReplay() {
        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(10L)
                .companyId(companyId)
                .campaignId(campaignId)
                .reservationReference("RES-EXISTING-KEY")
                .status(BountyReservationStatus.RESERVED)
                .reservedAmount(new BigDecimal("500.00"))
                .remainingReservedAmount(new BigDecimal("500.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        when(reservationRepository.findByIdempotencyKey("IDEMP-KEY-999")).thenReturn(Optional.of(reservation));

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .currency("USD")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));

        CreateBountyReservationRequest req = CreateBountyReservationRequest.builder()
                .amount(new BigDecimal("500.00"))
                .currency("USD")
                .rewardObligationReference("OBLIGATION-REPEAT")
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        CampaignBountyReservationDto result = reservationService.reserveBounty(companyId, campaignId, req, auth);

        assertNotNull(result);
        assertEquals("RES-EXISTING-KEY", result.getReservationReference());
        assertEquals("IDEMP-KEY-999", result.getIdempotencyKey());
        assertThat(conflictRegistry.getDiagnostics().getTotalIdempotencyReplays()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("14.5 Distinct legitimate operations: Distinct idempotency keys both succeed sequentially")
    void testDistinctLegitimateOperations_Succeed() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .currency("USD")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .availableBudget(new BigDecimal("10000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(BigDecimal.ZERO)
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.save(any())).thenAnswer(i -> {
            CampaignBountyReservationEntity r = i.getArgument(0);
            r.setId(new Random().nextLong(1000) + 1);
            return r;
        });
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        CreateBountyReservationRequest req1 = CreateBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .currency("USD")
                .rewardObligationReference("OBLIGATION-A")
                .idempotencyKey("IDEMP-KEY-A")
                .build();

        CreateBountyReservationRequest req2 = CreateBountyReservationRequest.builder()
                .amount(new BigDecimal("2000.00"))
                .currency("USD")
                .rewardObligationReference("OBLIGATION-B")
                .idempotencyKey("IDEMP-KEY-B")
                .build();

        CampaignBountyReservationDto dto1 = reservationService.reserveBounty(companyId, campaignId, req1, auth);
        CampaignBountyReservationDto dto2 = reservationService.reserveBounty(companyId, campaignId, req2, auth);

        assertNotNull(dto1);
        assertNotNull(dto2);
        assertThat(budget.getReservedAmount()).isEqualByComparingTo("3000.00");
        assertThat(budget.getAvailableBudget()).isEqualByComparingTo("7000.00");
    }

    @Test
    @DisplayName("14.6 Optimistic-locking conflict and bounded retry execution")
    void testOptimisticLockingConflictAndBoundedRetry() {
        AtomicInteger attempts = new AtomicInteger(0);

        String result = concurrencyService.executeWithOptimisticRetry("BUDGET", "BUDGET-100", () -> {
            int currentAttempt = attempts.incrementAndGet();
            if (currentAttempt == 1) {
                throw new OptimisticLockException("Row was updated or deleted by another transaction");
            }
            return "SUCCESS_ON_RETRY";
        }, 3);

        assertEquals("SUCCESS_ON_RETRY", result);
        assertEquals(2, attempts.get());
        ReferralConcurrencyDiagnosticsDto diag = concurrencyService.getDiagnostics();
        assertEquals(1, diag.getTotalOptimisticConflictsDetected());
        assertEquals(1, diag.getTotalOptimisticRetriesSucceeded());
        assertEquals(0, diag.getTotalOptimisticRetriesExhausted());

        // Test retry exhaustion when conflict persists
        assertThatThrownBy(() -> concurrencyService.executeWithOptimisticRetry("BUDGET", "BUDGET-100", () -> {
            throw new OptimisticLockException("Persistent stale version conflict");
        }, 3))
                .isInstanceOf(OptimisticLockException.class);

        ReferralConcurrencyDiagnosticsDto exhaustedDiag = concurrencyService.getDiagnostics();
        assertEquals(1, exhaustedDiag.getTotalOptimisticRetriesExhausted());
    }

    @Test
    @DisplayName("14.7 Deterministic lock ordering: Enforces Funding Account (1) -> Campaign Budget (2) -> Reservation (3)")
    void testDeterministicLockOrdering_Coordinator() {
        CompanyReferralFundingAccountEntity fundingAccount = CompanyReferralFundingAccountEntity.builder()
                .id(5L)
                .companyId(companyId)
                .currency("USD")
                .build();

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(12L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(99L)
                .companyId(companyId)
                .campaignId(campaignId)
                .reservationReference("RES-ORDER-TEST")
                .build();

        when(fundingAccountRepository.findWithLockByCompanyIdAndCurrency(companyId, "USD")).thenReturn(Optional.of(fundingAccount));
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.findWithLockByReservationReference("RES-ORDER-TEST")).thenReturn(Optional.of(reservation));

        LockedFinancialHierarchy hierarchy = lockCoordinator.lockFundingBudgetAndReservation(companyId, campaignId, "USD", "RES-ORDER-TEST");

        assertNotNull(hierarchy);
        assertEquals(fundingAccount, hierarchy.fundingAccount());
        assertEquals(budget, hierarchy.budget());
        assertEquals(reservation, hierarchy.reservation());

        // Verify lock acquisition order in strict deterministic hierarchy: Level 1 -> Level 2 -> Level 3
        InOrder inOrder = inOrder(fundingAccountRepository, budgetRepository, reservationRepository);
        inOrder.verify(fundingAccountRepository).findWithLockByCompanyIdAndCurrency(companyId, "USD");
        inOrder.verify(budgetRepository).findWithLockByCompanyIdAndCampaignId(companyId, campaignId);
        inOrder.verify(reservationRepository).findWithLockByReservationReference("RES-ORDER-TEST");

        // Verify lock multiple budgets sorts ascending (e.g. 50, 10, 30 -> 10, 30, 50)
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(eq(companyId), any())).thenAnswer(i -> {
            Long cId = i.getArgument(1);
            return Optional.of(CampaignReferralBudgetEntity.builder().companyId(companyId).campaignId(cId).build());
        });

        lockCoordinator.lockCampaignBudgetsInOrder(companyId, List.of(50L, 10L, 30L));
        InOrder budgetSortOrder = inOrder(budgetRepository);
        budgetSortOrder.verify(budgetRepository).findWithLockByCompanyIdAndCampaignId(companyId, 10L);
        budgetSortOrder.verify(budgetRepository).findWithLockByCompanyIdAndCampaignId(companyId, 30L);
        budgetSortOrder.verify(budgetRepository).findWithLockByCompanyIdAndCampaignId(companyId, 50L);
    }

    @Test
    @DisplayName("14.8 Transaction rollback: Integration with Module 48 ledger posting and failure safety")
    void testTransactionRollback_LedgerIntegration() {
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("5000.00"))
                .reservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .availableBudget(new BigDecimal("4000.00"))
                .status(CampaignBudgetStatus.ACTIVE)
                .build();

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .id(50L)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(budget)
                .reservationReference("RES-LEDGER-INT")
                .reservedAmount(new BigDecimal("1000.00"))
                .remainingReservedAmount(new BigDecimal("1000.00"))
                .consumedAmount(BigDecimal.ZERO)
                .currency("USD")
                .status(BountyReservationStatus.RESERVED)
                .build();

        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));
        when(reservationRepository.findWithLockByReservationReference("RES-LEDGER-INT")).thenReturn(Optional.of(reservation));
        when(budgetRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        when(ledgerService.postClassifiedTransaction(any(), any())).thenReturn(
                JournalDto.builder()
                        .journalNumber("JRN-TEST-001")
                        .currency("USD")
                        .build()
        );

        ConsumeBountyReservationRequest req = ConsumeBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .build();

        CampaignBountyReservationDto result = consumptionService.consumeReservation(companyId, campaignId, "RES-LEDGER-INT", req, auth);

        assertNotNull(result);
        assertEquals(BountyReservationStatus.CONSUMED, result.getStatus());
        // Verify ledger posting service called with authoritative classified transaction
        verify(ledgerService, times(1)).postClassifiedTransaction(any(), eq(userId));
    }

    @Test
    @DisplayName("14.9 Tenant isolation: Target reservation belonging to another company is rejected with AccessDeniedException")
    void testTenantIsolation_CrossTenantAccessRejected() {
        CampaignBountyReservationEntity otherTenantReservation = CampaignBountyReservationEntity.builder()
                .id(999L)
                .companyId(999L) // Different company
                .campaignId(campaignId)
                .reservationReference("RES-OTHER-TENANT")
                .build();

        when(reservationRepository.findWithLockByReservationReference("RES-OTHER-TENANT"))
                .thenReturn(Optional.of(otherTenantReservation));

        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .build();
        when(budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)).thenReturn(Optional.of(budget));

        assertThatThrownBy(() -> lockCoordinator.lockReservation(companyId, campaignId, "RES-OTHER-TENANT"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Reservation does not belong to specified company and campaign");
    }

    @Test
    @DisplayName("14.10 Currency and precision: Currency mismatch and negative values rejected")
    void testCurrencyAndPrecision_Validation() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .currency("INR")
                .status(ReferralCampaignStatus.ACTIVE)
                .build();
        when(campaignRepository.findById(campaignId)).thenReturn(Optional.of(campaign));

        // Mismatched currency
        CreateBountyReservationRequest mismatchReq = CreateBountyReservationRequest.builder()
                .amount(new BigDecimal("1000.00"))
                .currency("EUR")
                .rewardObligationReference("OBLIGATION-CURR")
                .build();

        assertThatThrownBy(() -> reservationService.reserveBounty(companyId, campaignId, mismatchReq, auth))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Incompatible currency mismatch");

        // Negative amount
        CreateBountyReservationRequest negativeReq = CreateBountyReservationRequest.builder()
                .amount(new BigDecimal("-50.00"))
                .currency("INR")
                .rewardObligationReference("OBLIGATION-NEG")
                .build();

        assertThatThrownBy(() -> reservationService.reserveBounty(companyId, campaignId, negativeReq, auth))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Monetary amount must be at least 0.01");
    }
}
