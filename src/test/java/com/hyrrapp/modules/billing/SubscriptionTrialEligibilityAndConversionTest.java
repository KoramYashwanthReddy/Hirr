package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.*;
import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.model.TrialEligibilityReason;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.impl.SubscriptionTrialServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 08: Subscription Trials, Eligibility & Conversion Engine Tests")
public class SubscriptionTrialEligibilityAndConversionTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private BillingTrialHistoryRepository trialHistoryRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private BillingAccountService billingAccountService;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private PricingEngineService pricingEngineService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Spy
    private BillingScheduleCalculator scheduleCalculator = new BillingScheduleCalculator();

    private BillingOwnershipGuard ownershipGuard;
    private SubscriptionTrialServiceImpl trialService;

    private User testUser;
    private SubscriptionPlanEntity individualTrialPlan;
    private SubscriptionPlanEntity companyTrialPlan;
    private SubscriptionPlanEntity noTrialPlan;
    private Authentication testAuth;

    @BeforeEach
    void setUp() {
        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        trialService = new SubscriptionTrialServiceImpl(
                subscriptionRepository,
                planRepository,
                trialHistoryRepository,
                billingAccountRepository,
                billingAccountService,
                paymentTransactionRepository,
                invoiceRepository,
                auditLogRepository,
                pricingEngineService,
                ownershipGuard,
                companyMemberRepository,
                scheduleCalculator
        );

        testUser = new User();
        testUser.setId(101L);
        testUser.setEmail("developer@hyrrapp.com");

        individualTrialPlan = new SubscriptionPlanEntity();
        individualTrialPlan.setId(1L);
        individualTrialPlan.setCode("PLAN-CANDIDATE-PRO");
        individualTrialPlan.setName("Candidate Pro");
        individualTrialPlan.setAudience(PlanAudience.INDIVIDUAL_USER);
        individualTrialPlan.setPrice(new BigDecimal("499.00"));
        individualTrialPlan.setBillingInterval(BillingInterval.MONTHLY);
        individualTrialPlan.setTrialPeriodDays(14);
        individualTrialPlan.setStatus(PlanStatus.ACTIVE);

        companyTrialPlan = new SubscriptionPlanEntity();
        companyTrialPlan.setId(2L);
        companyTrialPlan.setCode("PLAN-COMPANY-GROWTH");
        companyTrialPlan.setName("Company Growth");
        companyTrialPlan.setAudience(PlanAudience.COMPANY);
        companyTrialPlan.setPrice(new BigDecimal("4999.00"));
        companyTrialPlan.setBillingInterval(BillingInterval.MONTHLY);
        companyTrialPlan.setTrialPeriodDays(30);
        companyTrialPlan.setStatus(PlanStatus.ACTIVE);

        noTrialPlan = new SubscriptionPlanEntity();
        noTrialPlan.setId(3L);
        noTrialPlan.setCode("PLAN-ENTERPRISE");
        noTrialPlan.setName("Enterprise");
        noTrialPlan.setAudience(PlanAudience.COMPANY);
        noTrialPlan.setPrice(new BigDecimal("19999.00"));
        noTrialPlan.setBillingInterval(BillingInterval.ANNUAL);
        noTrialPlan.setTrialPeriodDays(0);
        noTrialPlan.setStatus(PlanStatus.ACTIVE);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Authentication authenticateUser(Long userId, String email, String role) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                email,
                "credentials",
                List.of(new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        when(userRepository.findByEmail(email.toLowerCase())).thenReturn(Optional.of(testUser));
        testAuth = auth;
        return auth;
    }

    // =========================================================================
    // SECTION 1: TRIAL ELIGIBILITY EVALUATION
    // =========================================================================
    @Nested
    @DisplayName("1. Trial Eligibility Evaluation")
    class EligibilityTests {

        @Test
        @DisplayName("Scenario 1 & 6: Plan with trials disabled rejects eligibility (trialPeriodDays = 0)")
        void planWithoutTrials_returnsIneligible() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(3L)).thenReturn(Optional.of(noTrialPlan));

            TrialEligibilityDto result = trialService.evaluateEligibility(3L, auth);

            assertFalse(result.isEligible());
            assertEquals(TrialEligibilityReason.PLAN_DOES_NOT_SUPPORT_TRIAL, result.getReason());
        }

        @Test
        @DisplayName("Scenario 1: Eligible individual user receives affirmative eligibility with duration")
        void eligibleIndividual_returnsEligible() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));
            when(trialHistoryRepository.existsByUserId(101L)).thenReturn(false);
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            TrialEligibilityDto result = trialService.evaluateEligibility(1L, auth);

            assertTrue(result.isEligible());
            assertEquals(TrialEligibilityReason.ELIGIBLE, result.getReason());
            assertEquals(14, result.getTrialPeriodDays());
            assertEquals("INDIVIDUAL_USER", result.getAudience());
        }

        @Test
        @DisplayName("Scenario 2 & 4: Ineligible individual rejected if trial was previously consumed")
        void individualWithConsumedTrial_returnsIneligible() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));
            when(trialHistoryRepository.existsByUserId(101L)).thenReturn(true);

            TrialEligibilityDto result = trialService.evaluateEligibility(1L, auth);

            assertFalse(result.isEligible());
            assertEquals(TrialEligibilityReason.TRIAL_ALREADY_CONSUMED, result.getReason());
        }

        @Test
        @DisplayName("Scenario 2: Account with active subscription is rejected from trial")
        void individualWithActiveSubscription_returnsIneligible() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));
            when(trialHistoryRepository.existsByUserId(101L)).thenReturn(false);

            SubscriptionEntity activeSub = new SubscriptionEntity();
            activeSub.setId(50L);
            activeSub.setStatus(SubscriptionStatus.ACTIVE);
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(activeSub));

            TrialEligibilityDto result = trialService.evaluateEligibility(1L, auth);

            assertFalse(result.isEligible());
            assertEquals(TrialEligibilityReason.ACTIVE_SUBSCRIPTION_EXISTS, result.getReason());
        }

        @Test
        @DisplayName("Scenario 3 & 4: Eligible company evaluated through owner/admin membership")
        void eligibleCompany_returnsEligibleForCompanyOwner() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "COMPANY_OWNER");
            when(planRepository.findById(2L)).thenReturn(Optional.of(companyTrialPlan));

            Company company = new Company();
            company.setId(201L);
            CompanyMember member = new CompanyMember();
            member.setUser(testUser);
            member.setCompany(company);
            member.setRole(CompanyRole.COMPANY_OWNER);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(member));
            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 101L)).thenReturn(Optional.of(member));

            when(trialHistoryRepository.existsByCompanyId(201L)).thenReturn(false);
            when(subscriptionRepository.findByCompanyIdAndStatus(201L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            TrialEligibilityDto result = trialService.evaluateEligibility(2L, auth);

            assertTrue(result.isEligible());
            assertEquals(TrialEligibilityReason.ELIGIBLE, result.getReason());
            assertEquals(30, result.getTrialPeriodDays());
            assertEquals("COMPANY", result.getAudience());
        }

        @Test
        @DisplayName("Scenario 4: Company with consumed trial rejected across all company members")
        void companyWithConsumedTrial_rejectedForAllMembers() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "COMPANY_ADMIN");
            when(planRepository.findById(2L)).thenReturn(Optional.of(companyTrialPlan));

            Company company = new Company();
            company.setId(201L);
            CompanyMember member = new CompanyMember();
            member.setUser(testUser);
            member.setCompany(company);
            member.setRole(CompanyRole.COMPANY_ADMIN);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(member));
            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 101L)).thenReturn(Optional.of(member));

            when(trialHistoryRepository.existsByCompanyId(201L)).thenReturn(true);

            TrialEligibilityDto result = trialService.evaluateEligibility(2L, auth);

            assertFalse(result.isEligible());
            assertEquals(TrialEligibilityReason.TRIAL_ALREADY_CONSUMED, result.getReason());
        }

        @Test
        @DisplayName("Scenario 5: User without required role (RECRUITER) cannot check/start company trial")
        void nonAdminMember_rejectedWithUnauthorized() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "RECRUITER");
            when(planRepository.findById(2L)).thenReturn(Optional.of(companyTrialPlan));

            Company company = new Company();
            company.setId(201L);
            CompanyMember member = new CompanyMember();
            member.setUser(testUser);
            member.setCompany(company);
            member.setRole(CompanyRole.RECRUITER);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(member));
            when(companyMemberRepository.findByCompanyIdAndUserId(201L, 101L)).thenReturn(Optional.of(member));

            TrialEligibilityDto result = trialService.evaluateEligibility(2L, auth);

            assertFalse(result.isEligible());
            assertEquals(TrialEligibilityReason.UNAUTHORIZED, result.getReason());
        }
    }

    // =========================================================================
    // SECTION 2: TRIAL CREATION & ACTIVATION
    // =========================================================================
    @Nested
    @DisplayName("2. Trial Creation & Activation")
    class TrialStartTests {

        @Test
        @DisplayName("Scenario 1 & 8: Start eligible individual trial creates TRIALING subscription and history record")
        void startEligibleIndividualTrial_succeeds() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));
            when(trialHistoryRepository.existsByUserId(101L)).thenReturn(false);
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            BillingAccountEntity account = new BillingAccountEntity();
            account.setId(88L);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(account));

            SubscriptionEntity savedSub = new SubscriptionEntity();
            savedSub.setId(500L);
            savedSub.setUserId(101L);
            savedSub.setPlanId(1L);
            savedSub.setSubscriberType(PlanAudience.INDIVIDUAL_USER);
            savedSub.setStatus(SubscriptionStatus.TRIALING);
            savedSub.setStartDate(LocalDateTime.now());
            savedSub.setTrialExpirationDate(LocalDateTime.now().plusDays(14));
            savedSub.setPaymentStatus("TRIAL");
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenReturn(savedSub);

            StartTrialRequest request = new StartTrialRequest();
            request.setPlanId(1L);

            TrialStatusDto result = trialService.startTrial(request, auth);

            assertNotNull(result);
            assertEquals(500L, result.getSubscriptionId());
            assertEquals(TrialStatus.ACTIVE, result.getTrialStatus());

            verify(trialHistoryRepository).save(argThat(h ->
                    h.getUserId().equals(101L) &&
                    h.getStatus() == TrialStatus.ACTIVE
            ));
            verify(auditLogRepository).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Scenario 6: Starting trial on plan with 0 trial days throws TrialIneligibleException")
        void startTrial_noTrialDaysPlan_throwsIneligible() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(3L)).thenReturn(Optional.of(noTrialPlan));

            StartTrialRequest request = new StartTrialRequest();
            request.setPlanId(3L);

            assertThrows(TrialIneligibleException.class, () -> trialService.startTrial(request, auth));
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario 4 & 12: Duplicate trial caught by database constraint throws DuplicateTrialException")
        void concurrentTrialRequest_duplicateConstraintViolation_throwsDuplicateTrialException() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));
            when(trialHistoryRepository.existsByUserId(101L)).thenReturn(false);
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            BillingAccountEntity account = new BillingAccountEntity();
            account.setId(88L);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(account));

            SubscriptionEntity savedSub = new SubscriptionEntity();
            savedSub.setId(501L);
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenReturn(savedSub);

            when(trialHistoryRepository.save(any(BillingTrialHistoryEntity.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint uq_trial_history_user"));

            StartTrialRequest request = new StartTrialRequest();
            request.setPlanId(1L);

            assertThrows(DuplicateTrialException.class, () -> trialService.startTrial(request, auth));
        }
    }

    // =========================================================================
    // SECTION 3: TRIAL-TO-PAID CONVERSION
    // =========================================================================
    @Nested
    @DisplayName("3. Trial-to-Paid Conversion")
    class ConversionTests {

        @Test
        @DisplayName("Scenario 8: Conversion with verified payment transitions subscription to ACTIVE and persists invoice & payment")
        void convertTrial_verifiedPayment_transitionsToActive() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity trialSub = new SubscriptionEntity();
            trialSub.setId(500L);
            trialSub.setUserId(101L);
            trialSub.setPlanId(1L);
            trialSub.setSubscriberType(PlanAudience.INDIVIDUAL_USER);
            trialSub.setStatus(SubscriptionStatus.TRIALING);
            trialSub.setBillingInterval(BillingInterval.MONTHLY);
            trialSub.setIntervalUnit(BillingIntervalUnit.MONTH);
            trialSub.setIntervalCount(1);
            trialSub.setBillingAnchorDay(15);
            trialSub.setStartDate(LocalDateTime.now().minusDays(10));
            trialSub.setTrialExpirationDate(LocalDateTime.now().plusDays(4));
            trialSub.setCurrency("INR");
            trialSub.setCurrentPrice(new BigDecimal("499.00"));
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(trialSub));

            PlanPriceSnapshot snapshot = PlanPriceSnapshot.builder()
                    .planId(1L)
                    .planCode("PLAN-CANDIDATE-PRO")
                    .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("499.00"), "INR"))
                    .billingInterval(BillingInterval.MONTHLY)
                    .build();
            when(pricingEngineService.resolvePrice(eq(1L), any(LocalDateTime.class), eq("INR"), eq(BillingInterval.MONTHLY)))
                    .thenReturn(snapshot);

            PaymentTransactionEntity savedTx = new PaymentTransactionEntity();
            savedTx.setId(901L);
            savedTx.setTransactionNo("TX-CONV-12345678");
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenReturn(savedTx);

            BillingTrialHistoryEntity history = new BillingTrialHistoryEntity();
            history.setId(99L);
            history.setSubscriptionId(500L);
            history.setUserId(101L);
            history.setStatus(TrialStatus.ACTIVE);
            when(trialHistoryRepository.findBySubscriptionId(500L)).thenReturn(Optional.of(history));

            ConvertTrialRequest request = new ConvertTrialRequest();
            request.setSubscriptionId(500L);
            request.setProviderPaymentId("pay_razorpay_verified_12345");
            request.setPaymentMethod("CARD");

            TrialConversionResultDto result = trialService.convertTrialToPaid(request, auth);

            assertNotNull(result);
            assertTrue(result.isSuccess());
            assertEquals(SubscriptionStatus.ACTIVE, result.getStatus());
            assertEquals("TX-CONV-12345678", result.getTransactionNo());

            assertEquals(SubscriptionStatus.ACTIVE, trialSub.getStatus());
            assertEquals("PAID", trialSub.getPaymentStatus());
            assertEquals(TrialStatus.CONVERTED, history.getStatus());
            assertNotNull(history.getConvertedAt());

            verify(paymentTransactionRepository).save(any(PaymentTransactionEntity.class));
            verify(invoiceRepository).save(any(InvoiceEntity.class));
            verify(auditLogRepository).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Scenario 9: Missing or blank payment ID rejects conversion (Zero Fake Payments Rule)")
        void convertTrial_missingPaymentId_throwsTrialConversionException() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity trialSub = new SubscriptionEntity();
            trialSub.setId(500L);
            trialSub.setUserId(101L);
            trialSub.setStatus(SubscriptionStatus.TRIALING);
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(trialSub));

            ConvertTrialRequest request = new ConvertTrialRequest();
            request.setSubscriptionId(500L);
            request.setProviderPaymentId(""); // Empty payment ID

            TrialConversionException ex = assertThrows(TrialConversionException.class,
                    () -> trialService.convertTrialToPaid(request, auth));
            assertTrue(ex.getMessage().contains("Verified payment confirmation"));

            verify(paymentTransactionRepository, never()).save(any());
            verify(invoiceRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario 11: Attempting to convert an already active/converted subscription throws TrialConversionException")
        void convertTrial_alreadyActive_throwsTrialConversionException() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity activeSub = new SubscriptionEntity();
            activeSub.setId(500L);
            activeSub.setUserId(101L);
            activeSub.setStatus(SubscriptionStatus.ACTIVE);
            activeSub.setPaymentStatus("PAID");
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(activeSub));

            ConvertTrialRequest request = new ConvertTrialRequest();
            request.setSubscriptionId(500L);
            request.setProviderPaymentId("pay_verified_999");

            assertThrows(TrialConversionException.class, () -> trialService.convertTrialToPaid(request, auth));
        }
    }

    // =========================================================================
    // SECTION 4: TRIAL EXPIRATION PROCESSOR
    // =========================================================================
    @Nested
    @DisplayName("4. Trial Expiration Processor")
    class ExpirationProcessorTests {

        @Test
        @DisplayName("Scenario 7 & 10: Expired trials are detected, transitioned to EXPIRED, history updated, zero fake payments")
        void processExpiredTrials_transitionsExpiredTrials() {
            SubscriptionEntity expiredTrial1 = new SubscriptionEntity();
            expiredTrial1.setId(601L);
            expiredTrial1.setStatus(SubscriptionStatus.TRIALING);
            expiredTrial1.setTrialExpirationDate(LocalDateTime.now().minusHours(2));

            SubscriptionEntity expiredTrial2 = new SubscriptionEntity();
            expiredTrial2.setId(602L);
            expiredTrial2.setStatus(SubscriptionStatus.TRIALING);
            expiredTrial2.setTrialExpirationDate(LocalDateTime.now().minusDays(1));

            when(subscriptionRepository.findByNextBillingDateBeforeAndStatusIn(any(LocalDateTime.class), eq(List.of(SubscriptionStatus.TRIALING))))
                    .thenReturn(List.of(expiredTrial1, expiredTrial2));

            BillingTrialHistoryEntity h1 = new BillingTrialHistoryEntity();
            h1.setId(11L);
            h1.setSubscriptionId(601L);
            h1.setStatus(TrialStatus.ACTIVE);

            BillingTrialHistoryEntity h2 = new BillingTrialHistoryEntity();
            h2.setId(12L);
            h2.setSubscriptionId(602L);
            h2.setStatus(TrialStatus.ACTIVE);

            when(trialHistoryRepository.findBySubscriptionId(601L)).thenReturn(Optional.of(h1));
            when(trialHistoryRepository.findBySubscriptionId(602L)).thenReturn(Optional.of(h2));

            int processedCount = trialService.processExpiredTrials();

            assertEquals(2, processedCount);
            assertEquals(SubscriptionStatus.EXPIRED, expiredTrial1.getStatus());
            assertEquals(SubscriptionStatus.EXPIRED, expiredTrial2.getStatus());
            assertEquals(TrialStatus.EXPIRED, h1.getStatus());
            assertEquals(TrialStatus.EXPIRED, h2.getStatus());

            verify(subscriptionRepository, times(2)).save(any(SubscriptionEntity.class));
            // Zero fake payments!
            verify(paymentTransactionRepository, never()).save(any());
            verify(invoiceRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario 15: Active non-trial subscriptions are not affected by expiration processing")
        void processExpiredTrials_ignoresNonTrialSubscriptions() {
            when(subscriptionRepository.findByNextBillingDateBeforeAndStatusIn(any(LocalDateTime.class), eq(List.of(SubscriptionStatus.TRIALING))))
                    .thenReturn(List.of());

            int processedCount = trialService.processExpiredTrials();

            assertEquals(0, processedCount);
            verify(subscriptionRepository, never()).save(any());
        }
    }

    // =========================================================================
    // SECTION 5: TRIAL STATUS & CANCELLATION
    // =========================================================================
    @Nested
    @DisplayName("5. Trial Status & Cancellation")
    class StatusAndCancellationTests {

        @Test
        @DisplayName("Scenario 13: Trial status returns accurate countdown, expiration state, and plan details")
        void getTrialStatus_returnsAccurateStatus() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity trialSub = new SubscriptionEntity();
            trialSub.setId(500L);
            trialSub.setUserId(101L);
            trialSub.setPlanId(1L);
            trialSub.setStatus(SubscriptionStatus.TRIALING);
            trialSub.setStartDate(LocalDateTime.now().minusDays(4));
            trialSub.setTrialExpirationDate(LocalDateTime.now().plusDays(10));
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(trialSub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));

            BillingTrialHistoryEntity history = new BillingTrialHistoryEntity();
            history.setStatus(TrialStatus.ACTIVE);
            when(trialHistoryRepository.findBySubscriptionId(500L)).thenReturn(Optional.of(history));

            TrialStatusDto status = trialService.getTrialStatus(500L, auth);

            assertNotNull(status);
            assertEquals(500L, status.getSubscriptionId());
            assertEquals("Candidate Pro", status.getPlanName());
            assertFalse(status.getExpired());
            assertTrue(status.getRemainingDays() >= 9);
        }

        @Test
        @DisplayName("Scenario 14: Canceling trial transitions subscription to CANCELED and history to CANCELED")
        void cancelTrial_succeeds() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity trialSub = new SubscriptionEntity();
            trialSub.setId(500L);
            trialSub.setUserId(101L);
            trialSub.setStatus(SubscriptionStatus.TRIALING);
            trialSub.setPlanId(1L);
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(trialSub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            BillingTrialHistoryEntity history = new BillingTrialHistoryEntity();
            history.setId(99L);
            history.setSubscriptionId(500L);
            history.setStatus(TrialStatus.ACTIVE);
            when(trialHistoryRepository.findBySubscriptionId(500L)).thenReturn(Optional.of(history));

            when(planRepository.findById(1L)).thenReturn(Optional.of(individualTrialPlan));

            TrialStatusDto result = trialService.cancelTrial(500L, auth);

            assertNotNull(result);
            assertEquals(SubscriptionStatus.CANCELED, trialSub.getStatus());
            assertEquals(TrialStatus.CANCELED, history.getStatus());
        }

        @Test
        @DisplayName("Scenario 5: Cross-tenant trial access denied by ownership guard")
        void accessOtherUserTrial_denied() {
            Authentication auth = authenticateUser(101L, "developer@hyrrapp.com", "USER");

            SubscriptionEntity otherUserSub = new SubscriptionEntity();
            otherUserSub.setId(500L);
            otherUserSub.setUserId(999L); // Belongs to different user
            otherUserSub.setStatus(SubscriptionStatus.TRIALING);
            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(otherUserSub));

            assertThrows(TenantAccessViolationException.class,
                    () -> trialService.getTrialStatus(500L, auth));
        }
    }
}
