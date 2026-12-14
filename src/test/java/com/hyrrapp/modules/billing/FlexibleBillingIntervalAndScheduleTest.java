package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.InvalidBillingIntervalException;
import com.hyrrapp.modules.billing.domain.exception.InvalidScheduleTransitionException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.domain.model.BillingScheduleConfiguration;
import com.hyrrapp.modules.billing.domain.model.SubscriptionSchedule;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.dto.SchedulePreviewDto;
import com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto;
import com.hyrrapp.modules.billing.dto.UpdateScheduleRequest;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.impl.SubscriptionScheduleServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Flexible Billing Interval & Subscription Schedule Engine Tests")
public class FlexibleBillingIntervalAndScheduleTest {

    @Spy
    private BillingScheduleCalculator calculator = new BillingScheduleCalculator();

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @Mock
    private com.hyrrapp.modules.billing.repository.BillingAccountRepository billingAccountRepository;

    @Mock
    private com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    private BillingOwnershipGuard ownershipGuard;
    private SubscriptionScheduleServiceImpl scheduleService;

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
        scheduleService = new SubscriptionScheduleServiceImpl(
                subscriptionRepository,
                calculator,
                ownershipGuard,
                auditLogRepository
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateUser(Long userId, String email, String role) {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                email,
                "credentials",
                List.of(new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role))
        );
        auth.setDetails(userId);
        SecurityContextHolder.getContext().setAuthentication(auth);
        lenient().when(userRepository.findByEmail(email)).thenReturn(Optional.of(
                com.hyrrapp.modules.auth.entity.User.builder()
                        .id(userId)
                        .email(email)
                        .role(com.hyrrapp.modules.auth.entity.Role.USER)
                        .active(true)
                        .build()
        ));
    }

    @Nested
    @DisplayName("1. Billing Interval Domain & Configuration Invariants")
    class IntervalDomainTests {

        @Test
        @DisplayName("Valid standard intervals are recognized and mapped")
        void testValidIntervalConfigurations() {
            BillingScheduleConfiguration monthly = BillingScheduleConfiguration.monthly();
            assertEquals(BillingIntervalUnit.MONTH, monthly.getUnit());
            assertEquals(1, monthly.getCount());
            assertEquals(BillingInterval.MONTHLY, monthly.toLegacyBillingInterval());

            BillingScheduleConfiguration quarterly = BillingScheduleConfiguration.quarterly();
            assertEquals(BillingIntervalUnit.MONTH, quarterly.getUnit());
            assertEquals(3, quarterly.getCount());
            assertEquals(BillingInterval.QUARTERLY, quarterly.toLegacyBillingInterval());

            BillingScheduleConfiguration annual = BillingScheduleConfiguration.annual();
            assertEquals(BillingIntervalUnit.YEAR, annual.getUnit());
            assertEquals(1, annual.getCount());
            assertEquals(BillingInterval.ANNUAL, annual.toLegacyBillingInterval());

            BillingScheduleConfiguration biweekly = BillingScheduleConfiguration.biweekly();
            assertEquals(BillingIntervalUnit.WEEK, biweekly.getUnit());
            assertEquals(2, biweekly.getCount());
            assertEquals(BillingInterval.BIWEEKLY, biweekly.toLegacyBillingInterval());
        }

        @Test
        @DisplayName("Invalid interval configurations reject null, zero, negative and overflow counts")
        void testInvalidIntervalConfigurations() {
            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(null, 1));

            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(BillingIntervalUnit.MONTH, 0));

            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(BillingIntervalUnit.DAY, -5));

            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(BillingIntervalUnit.MONTH, 25)); // Max 24

            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(BillingIntervalUnit.YEAR, 6)); // Max 5

            assertThrows(InvalidBillingIntervalException.class, () ->
                    BillingScheduleConfiguration.of(BillingIntervalUnit.WEEK, 53)); // Max 52
        }
    }

    @Nested
    @DisplayName("2. Deterministic Calendar-Aware Date Arithmetic & Anchor Preservation")
    class CalendarArithmeticTests {

        @Test
        @DisplayName("Boundary Case 1: January 31 to February in Leap Year (2024) snaps to Feb 29")
        void testJan31ToFebLeapYear() {
            LocalDateTime start = LocalDateTime.of(2024, 1, 31, 10, 0, 0);
            LocalDateTime next = calculator.calculateNextPeriodEnd(start, 31, BillingIntervalUnit.MONTH, 1);

            assertEquals(LocalDateTime.of(2024, 2, 29, 10, 0, 0), next);
        }

        @Test
        @DisplayName("Boundary Case 2: January 31 to February in Non-Leap Year (2025) snaps to Feb 28")
        void testJan31ToFebNonLeapYear() {
            LocalDateTime start = LocalDateTime.of(2025, 1, 31, 10, 0, 0);
            LocalDateTime next = calculator.calculateNextPeriodEnd(start, 31, BillingIntervalUnit.MONTH, 1);

            assertEquals(LocalDateTime.of(2025, 2, 28, 10, 0, 0), next);
        }

        @Test
        @DisplayName("Boundary Case 3: March 31 to April snaps to April 30")
        void testMar31ToApr() {
            LocalDateTime start = LocalDateTime.of(2025, 3, 31, 14, 30, 0);
            LocalDateTime next = calculator.calculateNextPeriodEnd(start, 31, BillingIntervalUnit.MONTH, 1);

            assertEquals(LocalDateTime.of(2025, 4, 30, 14, 30, 0), next);
        }

        @Test
        @DisplayName("Boundary Case 4: Anchor Day Preservation across 12 consecutive months has zero drift")
        void testAnchorDayPreservationAcrossFullYear() {
            // Anchor day 31 started on Jan 31, 2024
            int anchorDay = 31;
            LocalDateTime current = LocalDateTime.of(2024, 1, 31, 12, 0, 0);

            // Month 1: Feb 2024 (leap year) -> 29
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 2, 29, 12, 0, 0), current);

            // Month 2: Mar 2024 -> Anchor day 31 is restored (NOT March 29!)
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 3, 31, 12, 0, 0), current);

            // Month 3: Apr 2024 -> 30
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 4, 30, 12, 0, 0), current);

            // Month 4: May 2024 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 5, 31, 12, 0, 0), current);

            // Month 5: Jun 2024 -> 30
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 6, 30, 12, 0, 0), current);

            // Month 6: Jul 2024 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 7, 31, 12, 0, 0), current);

            // Month 7: Aug 2024 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 8, 31, 12, 0, 0), current);

            // Month 8: Sep 2024 -> 30
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 9, 30, 12, 0, 0), current);

            // Month 9: Oct 2024 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 10, 31, 12, 0, 0), current);

            // Month 10: Nov 2024 -> 30
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 11, 30, 12, 0, 0), current);

            // Month 11: Dec 2024 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2024, 12, 31, 12, 0, 0), current);

            // Month 12: Jan 2025 -> 31
            current = calculator.calculateNextPeriodEnd(current, anchorDay, BillingIntervalUnit.MONTH, 1);
            assertEquals(LocalDateTime.of(2025, 1, 31, 12, 0, 0), current);
        }

        @Test
        @DisplayName("Boundary Case 5: Annual Billing on Feb 29 Leap Year preserves anchor across 5 years")
        void testAnnualFeb29AnchorAcrossLeapYears() {
            int anchorDay = 29;
            LocalDateTime start = LocalDateTime.of(2024, 2, 29, 9, 0, 0);

            // 2025 (non-leap): snaps to Feb 28
            LocalDateTime y2025 = calculator.calculateNextPeriodEnd(start, anchorDay, BillingIntervalUnit.YEAR, 1);
            assertEquals(LocalDateTime.of(2025, 2, 28, 9, 0, 0), y2025);

            // 2026 (non-leap): snaps to Feb 28
            LocalDateTime y2026 = calculator.calculateNextPeriodEnd(y2025, anchorDay, BillingIntervalUnit.YEAR, 1);
            assertEquals(LocalDateTime.of(2026, 2, 28, 9, 0, 0), y2026);

            // 2027 (non-leap): snaps to Feb 28
            LocalDateTime y2027 = calculator.calculateNextPeriodEnd(y2026, anchorDay, BillingIntervalUnit.YEAR, 1);
            assertEquals(LocalDateTime.of(2027, 2, 28, 9, 0, 0), y2027);

            // 2028 (leap year): anchor 29 is restored to Feb 29!
            LocalDateTime y2028 = calculator.calculateNextPeriodEnd(y2027, anchorDay, BillingIntervalUnit.YEAR, 1);
            assertEquals(LocalDateTime.of(2028, 2, 29, 9, 0, 0), y2028);
        }

        @Test
        @DisplayName("Boundary Case 6: Weekly and Multi-Week intervals preserve exact day and time")
        void testWeeklyIntervals() {
            LocalDateTime start = LocalDateTime.of(2025, 5, 5, 8, 15, 0); // Monday

            LocalDateTime oneWeek = calculator.calculateNextPeriodEnd(start, 5, BillingIntervalUnit.WEEK, 1);
            assertEquals(LocalDateTime.of(2025, 5, 12, 8, 15, 0), oneWeek); // Next Monday

            LocalDateTime twoWeeks = calculator.calculateNextPeriodEnd(start, 5, BillingIntervalUnit.WEEK, 2);
            assertEquals(LocalDateTime.of(2025, 5, 19, 8, 15, 0), twoWeeks); // 14 days later
        }

        @Test
        @DisplayName("Boundary Case 7: Quarterly and Semi-Annual Multi-Month calculations across year boundaries")
        void testMultiMonthIntervalsAcrossYearBoundary() {
            LocalDateTime start = LocalDateTime.of(2025, 11, 15, 10, 0, 0);

            // Quarterly (3 months): Nov 15 -> Feb 15, 2026
            LocalDateTime quarterly = calculator.calculateNextPeriodEnd(start, 15, BillingIntervalUnit.MONTH, 3);
            assertEquals(LocalDateTime.of(2026, 2, 15, 10, 0, 0), quarterly);

            // Semi-annual (6 months): Nov 15 -> May 15, 2026
            LocalDateTime semiAnnual = calculator.calculateNextPeriodEnd(start, 15, BillingIntervalUnit.MONTH, 6);
            assertEquals(LocalDateTime.of(2026, 5, 15, 10, 0, 0), semiAnnual);
        }
    }

    @Nested
    @DisplayName("3. Trial-to-Paid Boundary & Schedule Invariants")
    class TrialAndInvariantTests {

        @Test
        @DisplayName("Active trial subscription does not advance to paid renewal before expiration")
        void testTrialSubscriptionDoesNotRenewPrematurely() {
            LocalDateTime now = LocalDateTime.of(2025, 6, 1, 10, 0, 0);
            LocalDateTime trialEnd = LocalDateTime.of(2025, 6, 15, 10, 0, 0);

            SubscriptionSchedule schedule = SubscriptionSchedule.builder()
                    .anchorDay(1)
                    .configuration(BillingScheduleConfiguration.monthly())
                    .currentPeriodStart(now)
                    .currentPeriodEnd(trialEnd)
                    .nextRenewalDate(trialEnd)
                    .trialExpirationDate(trialEnd)
                    .autoRenew(true)
                    .build();

            // At now (June 1), trial is active
            assertTrue(schedule.isTrialActive(now));
            assertFalse(schedule.isRenewalDue(now));

            // At trialEnd (June 15), trial has reached conversion boundary
            assertFalse(schedule.isTrialActive(trialEnd));
            assertTrue(schedule.isRenewalDue(trialEnd));

            // First paid period starts at trial expiration
            LocalDateTime firstPaidEnd = calculator.calculateFirstPeriodEndAfterTrial(
                    trialEnd, 15, BillingScheduleConfiguration.monthly());
            assertEquals(LocalDateTime.of(2025, 7, 15, 10, 0, 0), firstPaidEnd);
        }

        @Test
        @DisplayName("Schedule advancement requires verified transaction and cannot advance canceled subscription")
        void testScheduleAdvancementInvariants() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(100L)
                    .userId(1L)
                    .status(SubscriptionStatus.CANCELED)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusMonths(1))
                    .currentPeriodEnd(LocalDateTime.now())
                    .build();

            when(subscriptionRepository.findById(100L)).thenReturn(Optional.of(sub));

            // Canceled subscription cannot be advanced
            assertThrows(InvalidScheduleTransitionException.class, () ->
                    scheduleService.advanceScheduleOnConfirmedRenewal(100L, "TX-999", LocalDateTime.now()));

            // Blank transaction number cannot advance active subscription
            sub.setStatus(SubscriptionStatus.ACTIVE);
            assertThrows(InvalidScheduleTransitionException.class, () ->
                    scheduleService.advanceScheduleOnConfirmedRenewal(100L, "  ", LocalDateTime.now()));
        }

        @Test
        @DisplayName("Failed renewal payment DOES NOT advance billing period or next billing date")
        void testFailedPaymentDoesNotAdvanceSchedule() {
            LocalDateTime originalPeriodStart = LocalDateTime.of(2025, 1, 1, 0, 0);
            LocalDateTime originalPeriodEnd = LocalDateTime.of(2025, 2, 1, 0, 0);

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(200L)
                    .userId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(originalPeriodStart)
                    .currentPeriodEnd(originalPeriodEnd)
                    .nextBillingDate(originalPeriodEnd)
                    .retryCount(0)
                    .build();

            when(subscriptionRepository.findById(200L)).thenReturn(Optional.of(sub));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            SubscriptionEntity result = scheduleService.handleFailedPayment(200L, "Card declined: insufficient funds");

            assertNotNull(result);
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, result.getStatus());
            assertEquals(1, result.getRetryCount());
            assertEquals("PAYMENT_FAILED", result.getPaymentStatus());

            // CRITICAL INVARIANT: Schedule must NOT advance
            assertEquals(originalPeriodStart, result.getCurrentPeriodStart());
            assertEquals(originalPeriodEnd, result.getCurrentPeriodEnd());
            assertEquals(originalPeriodEnd, result.getNextBillingDate());
            assertNotNull(result.getGracePeriodEndDate());
        }
    }

    @Nested
    @DisplayName("4. Server-Side Security, IDOR Defense & Role Isolation")
    class SecurityAndIsolationTests {

        @Test
        @DisplayName("User A cannot access User B's subscription schedule (IDOR Defense)")
        void testIndividualScheduleIdorDefense() {
            authenticateUser(101L, "userA@hyrrapp.com", "ROLE_USER");

            SubscriptionEntity userBSub = SubscriptionEntity.builder()
                    .id(300L)
                    .userId(102L) // Owned by User B
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                    .build();

            when(subscriptionRepository.findById(300L)).thenReturn(Optional.of(userBSub));

            assertThrows(TenantAccessViolationException.class, () ->
                    scheduleService.getSubscriptionSchedule(300L));
        }

        @Test
        @DisplayName("Company member with RECRUITER role cannot view company subscription schedule")
        void testRecruiterCannotViewCompanySchedule() {
            authenticateUser(501L, "recruiter@acme.com", "ROLE_RECRUITER");

            SubscriptionEntity companySub = SubscriptionEntity.builder()
                    .id(400L)
                    .companyId(10L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.ANNUAL)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                    .build();

            when(subscriptionRepository.findById(400L)).thenReturn(Optional.of(companySub));

            com.hyrrapp.modules.superadmin.entity.Company testCompany = com.hyrrapp.modules.superadmin.entity.Company.builder().id(10L).name("Acme").build();
            com.hyrrapp.modules.auth.entity.User recruiterUser = com.hyrrapp.modules.auth.entity.User.builder().id(501L).email("recruiter@acme.com").build();
            CompanyMember member = CompanyMember.builder()
                    .company(testCompany)
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 501L)).thenReturn(Optional.of(member));

            assertThrows(TenantAccessViolationException.class, () ->
                    scheduleService.getSubscriptionSchedule(400L));
        }

        @Test
        @DisplayName("Company member with COMPANY_OWNER role can access company subscription schedule")
        void testCompanyOwnerCanAccessCompanySchedule() {
            authenticateUser(601L, "owner@acme.com", "ROLE_COMPANY_OWNER");

            SubscriptionEntity companySub = SubscriptionEntity.builder()
                    .id(400L)
                    .companyId(10L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.ANNUAL)
                    .currentPeriodStart(LocalDateTime.now())
                    .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                    .build();

            when(subscriptionRepository.findById(400L)).thenReturn(Optional.of(companySub));

            com.hyrrapp.modules.superadmin.entity.Company testCompany = com.hyrrapp.modules.superadmin.entity.Company.builder().id(10L).name("Acme").build();
            com.hyrrapp.modules.auth.entity.User ownerUser = com.hyrrapp.modules.auth.entity.User.builder().id(601L).email("owner@acme.com").build();
            CompanyMember member = CompanyMember.builder()
                    .company(testCompany)
                    .user(ownerUser)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(10L, 601L)).thenReturn(Optional.of(member));

            SubscriptionScheduleDto dto = scheduleService.getSubscriptionSchedule(400L);

            assertNotNull(dto);
            assertEquals(400L, dto.getSubscriptionId());
            assertEquals(10L, dto.getCompanyId());
        }
    }

    @Nested
    @DisplayName("5. Schedule Preview & Non-Mutating Projections")
    class SchedulePreviewTests {

        @Test
        @DisplayName("Preview schedule change accurately projects future period boundaries without persisting changes")
        void testPreviewScheduleChange() {
            authenticateUser(1L, "owner@individual.com", "ROLE_USER");

            LocalDateTime start = LocalDateTime.of(2025, 1, 31, 10, 0, 0);
            LocalDateTime end = LocalDateTime.of(2025, 2, 28, 10, 0, 0);

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(500L)
                    .userId(1L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .intervalUnit(BillingIntervalUnit.MONTH)
                    .intervalCount(1)
                    .billingAnchorDay(31)
                    .currentPeriodStart(start)
                    .currentPeriodEnd(end)
                    .build();

            when(subscriptionRepository.findById(500L)).thenReturn(Optional.of(sub));

            // Propose change to Quarterly (3 Months)
            SchedulePreviewDto preview = scheduleService.previewScheduleChange(500L, BillingIntervalUnit.MONTH, 3);

            assertNotNull(preview);
            assertEquals(BillingIntervalUnit.MONTH, preview.getCurrentIntervalUnit());
            assertEquals(1, preview.getCurrentIntervalCount());
            assertEquals(BillingIntervalUnit.MONTH, preview.getProposedIntervalUnit());
            assertEquals(3, preview.getProposedIntervalCount());
            assertEquals(end, preview.getProposedNextPeriodStart());

            // 3 Months from Feb 28, 2025 with anchor 31 lands on May 31, 2025!
            assertEquals(LocalDateTime.of(2025, 5, 31, 10, 0, 0), preview.getProposedNextPeriodEnd());

            // Verify repository save was NEVER called (strictly non-mutating preview)
            verify(subscriptionRepository, never()).save(any());
        }
    }
}
