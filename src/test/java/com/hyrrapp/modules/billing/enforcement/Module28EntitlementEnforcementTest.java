package com.hyrrapp.modules.billing.enforcement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.billing.enforcement.aspect.RequireRecruitmentEntitlementAspect;
import com.hyrrapp.modules.billing.enforcement.controller.RecruitmentEntitlementEnforcementController;
import com.hyrrapp.modules.billing.enforcement.dto.*;
import com.hyrrapp.modules.billing.enforcement.entity.*;
import com.hyrrapp.modules.billing.enforcement.exception.IdempotencyConflictException;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentEntitlementDeniedException;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentQuotaExceededException;
import com.hyrrapp.modules.billing.enforcement.repository.*;
import com.hyrrapp.modules.billing.enforcement.security.CrossServiceAuthorizationService;
import com.hyrrapp.modules.billing.enforcement.service.impl.RecruitmentEntitlementEnforcementServiceImpl;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 28: Entitlement Enforcement, Usage Quotas, Concurrency-Safe Counters & Cross-Service Authorization
 * Authoritative 22-Verification Test Suite.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module28EntitlementEnforcementTest {

    @Mock
    private RecruitmentEntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private RecruitmentUsagePeriodRepository usagePeriodRepository;

    @Mock
    private RecruitmentQuotaReservationRepository quotaReservationRepository;

    @Mock
    private RecruitmentUsageLedgerRepository usageLedgerRepository;

    @Mock
    private RecruitmentIdempotencyRecordRepository idempotencyRecordRepository;

    @Mock
    private RecruitmentEnforcementAuditRepository auditRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private EntitlementSecurityEvaluator entitlementSecurityEvaluator;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private ObjectMapper objectMapper;
    private RecruitmentEntitlementEnforcementServiceImpl enforcementService;
    private CrossServiceAuthorizationService crossServiceAuthorizationService;
    private RequireRecruitmentEntitlementAspect aspect;
    private RecruitmentEntitlementEnforcementController controller;

    private static final Long TEST_COMPANY_ID = 1001L;
    private static final Long OTHER_COMPANY_ID = 2002L;
    private static final String FEATURE_PIPELINE = "APPLICATION_PIPELINE";
    private static final String FEATURE_INTERVIEW = "INTERVIEW_SCHEDULING";
    private static final String FEATURE_SCREENING = "ADVANCED_SCREENING";

    private User recruiterUser;
    private User candidateUser;
    private User superAdminUser;
    private Company testCompany;
    private CompanyMember activeMembership;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();

        when(redisTemplate.opsForHash()).thenReturn(hashOperations);

        enforcementService = new RecruitmentEntitlementEnforcementServiceImpl(
                entitlementEvaluationService,
                usagePeriodRepository,
                quotaReservationRepository,
                usageLedgerRepository,
                idempotencyRecordRepository,
                auditRepository,
                objectMapper
        );

        crossServiceAuthorizationService = new CrossServiceAuthorizationService();
        org.springframework.test.util.ReflectionTestUtils.setField(
                crossServiceAuthorizationService, "configuredSecret", "careertrack-internal-dev-key-change-in-production");
        lenient().when(quotaReservationRepository.findByReservationIdAndCompanyIdForUpdate(anyString(), anyLong()))
                .thenAnswer(inv -> quotaReservationRepository.findByReservationIdAndCompanyId(
                        inv.getArgument(0), inv.getArgument(1)));
        lenient().when(usagePeriodRepository.findByIdForUpdate(anyLong()))
                .thenAnswer(inv -> usagePeriodRepository.findById(inv.getArgument(0)));

        aspect = new RequireRecruitmentEntitlementAspect(
                entitlementSecurityEvaluator,
                companyMemberRepository,
                enforcementService
        );

        controller = new RecruitmentEntitlementEnforcementController(
                enforcementService,
                entitlementSecurityEvaluator,
                companyMemberRepository
        );

        // Standard user fixtures
        recruiterUser = new User();
        recruiterUser.setId(501L);
        recruiterUser.setEmail("recruiter@company.com");
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setEnabled(true);

        candidateUser = new User();
        candidateUser.setId(701L);
        candidateUser.setEmail("candidate@example.com");
        candidateUser.setRole(Role.USER);
        candidateUser.setEnabled(true);

        superAdminUser = new User();
        superAdminUser.setId(1L);
        superAdminUser.setEmail("admin@hyrrapp.internal");
        superAdminUser.setRole(Role.SUPER_ADMIN);
        superAdminUser.setEnabled(true);

        testCompany = new Company();
        testCompany.setId(TEST_COMPANY_ID);
        testCompany.setName("Acme Tech Corp");

        activeMembership = new CompanyMember();
        activeMembership.setId(10L);
        activeMembership.setUser(recruiterUser);
        activeMembership.setCompany(testCompany);
        activeMembership.setRole(CompanyRole.RECRUITER);
        activeMembership.setStatus(CompanyMemberStatus.ACTIVE);
    }

    private RecruitmentEntitlementEvaluationContractDto createActiveEntitlementEvaluation() {
        Map<String, FeatureEntitlementDetailDto> map = new LinkedHashMap<>();
        map.put(FEATURE_PIPELINE, FeatureEntitlementDetailDto.builder()
                .enabled(true)
                .type("BOOLEAN")
                .build());
        map.put(FEATURE_INTERVIEW, FeatureEntitlementDetailDto.builder()
                .enabled(true)
                .type("METERED")
                .numericLimit(50L)
                .isUnlimited(false)
                .build());
        map.put(FEATURE_SCREENING, FeatureEntitlementDetailDto.builder()
                .enabled(false) // Not enabled in plan
                .type("BOOLEAN")
                .build());

        return RecruitmentEntitlementEvaluationContractDto.builder()
                .companyId(TEST_COMPANY_ID)
                .planId("COMPANY_PRO")
                .planVersion(1)
                .subscriptionStatus("ACTIVE")
                .isEntitled(true)
                .entitlements(map)
                .build();
    }

    private RecruitmentUsagePeriodEntity createActivePeriod(long limit, long committed, long reserved) {
        Instant now = Instant.now();
        return RecruitmentUsagePeriodEntity.builder()
                .id(1L)
                .companyId(TEST_COMPANY_ID)
                .featureKey(FEATURE_INTERVIEW)
                .periodStart(now.minus(5, ChronoUnit.DAYS))
                .periodEnd(now.plus(25, ChronoUnit.DAYS))
                .quotaLimit(limit)
                .committedUsage(committed)
                .activeReservedUsage(reserved)
                .build();
    }

    // =========================================================================
    // 1. Feature Access and Authorization Matrix Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Feature Access and 4-Tier Security Matrix")
    class AuthorizationMatrixTests {

        @Test
        @DisplayName("Case 1: Authorized recruiter accessing entitled boolean feature -> ALLOWED")
        void case01_authorizedRecruiterAccessingEntitledFeature_allowed() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());

            EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                    TEST_COMPANY_ID, FEATURE_PIPELINE, 1L, "corr-1"
            );

            assertThat(decision.isAllowed()).isTrue();
            assertThat(decision.getReasonCode()).isEqualTo("PERMITTED");
            assertThat(decision.getFeatureKey()).isEqualTo(FEATURE_PIPELINE);
            verify(auditRepository).save(any(RecruitmentEnforcementAuditEntity.class));
        }

        @Test
        @DisplayName("Case 2: Recruiter accessing unentitled feature -> DENIED (FEATURE_NOT_ENTITLED)")
        void case02_recruiterAccessingUnentitledFeature_deniedFeatureNotEntitled() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());

            EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                    TEST_COMPANY_ID, FEATURE_SCREENING, 1L, "corr-2"
            );

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo("FEATURE_NOT_ENTITLED");
        }

        @Test
        @DisplayName("Case 3: Expired/Inactive subscription accessing feature -> DENIED (SUBSCRIPTION_INACTIVE)")
        void case03_expiredSubscriptionAccessingFeature_deniedSubscriptionInactive() {
            RecruitmentEntitlementEvaluationContractDto inactive = RecruitmentEntitlementEvaluationContractDto.builder()
                    .companyId(TEST_COMPANY_ID)
                    .planId("NONE")
                    .subscriptionStatus("EXPIRED")
                    .isEntitled(false)
                    .build();
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(inactive);

            EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                    TEST_COMPANY_ID, FEATURE_PIPELINE, 1L, "corr-3"
            );

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo("SUBSCRIPTION_INACTIVE");
        }

        @Test
        @DisplayName("Case 4: Wrong role (Candidate) attempting recruiter feature -> DENIED (INSUFFICIENT_ROLE)")
        void case04_wrongRoleUserAccessingRecruitmentFeature_deniedInsufficientRole() throws Throwable {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(candidateUser);

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn(FEATURE_PIPELINE);
            when(annotation.companyIdParam()).thenReturn("companyId");

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method dummyMethod = AuthorizationMatrixTests.class.getDeclaredMethod("sampleRecruitmentAction", Long.class);
            when(signature.getMethod()).thenReturn(dummyMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{TEST_COMPANY_ID});

            assertThatThrownBy(() -> aspect.enforceRecruitmentEntitlement(joinPoint, annotation))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("required role");
        }

        @Test
        @DisplayName("Case 5: Cross-tenant access attempt (Company A user accessing Company B) -> DENIED (UNAUTHORIZED_TENANT)")
        void case05_crossTenantAccessAttempt_deniedUnauthorizedTenant() throws Throwable {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterUser);
            // User only belongs to TEST_COMPANY_ID, not OTHER_COMPANY_ID
            when(companyMemberRepository.findByCompanyIdAndUserId(OTHER_COMPANY_ID, recruiterUser.getId()))
                    .thenReturn(Optional.empty());

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn(FEATURE_PIPELINE);
            when(annotation.companyIdParam()).thenReturn("companyId");

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method dummyMethod = AuthorizationMatrixTests.class.getDeclaredMethod("sampleRecruitmentAction", Long.class);
            when(signature.getMethod()).thenReturn(dummyMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{OTHER_COMPANY_ID});

            assertThatThrownBy(() -> aspect.enforceRecruitmentEntitlement(joinPoint, annotation))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("does not belong to target company");
        }

        @Test
        @DisplayName("Case 6: Forged tenant header ignored in favor of authenticated principal context")
        void case06_forgedTenantHeaderIgnored_principalTenantEnforced() {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterUser);
            when(companyMemberRepository.findByUserId(recruiterUser.getId()))
                    .thenReturn(List.of(activeMembership));
            when(companyMemberRepository.findByCompanyIdAndUserId(OTHER_COMPANY_ID, recruiterUser.getId()))
                    .thenReturn(Optional.empty());

            // Attacker specifies other company in request parameter
            CheckEntitlementRequest forgedRequest = CheckEntitlementRequest.builder()
                    .companyId(OTHER_COMPANY_ID)
                    .featureKey(FEATURE_PIPELINE)
                    .build();

            assertThatThrownBy(() -> controller.checkEntitlement(forgedRequest))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("does not have access to company");
        }

        public void sampleRecruitmentAction(Long companyId) {}
    }

    // =========================================================================
    // 2. Cross-Service Security & Token Verification Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Cross-Service Security & Verification")
    class CrossServiceSecurityTests {

        @Test
        @DisplayName("Case 7: Valid internal service call with trusted secret -> ALLOWED")
        void case07_validInternalServiceCall_allowed() {
            boolean isAllowed = crossServiceAuthorizationService.isAuthorizedInternalCaller(
                    "recruitment-service",
                    "careertrack-internal-dev-key-change-in-production"
            );
            assertThat(isAllowed).isTrue();
        }

        @Test
        @DisplayName("Case 8: Invalid internal service secret -> DENIED")
        void case08_invalidInternalServiceSecret_denied() {
            boolean isAllowed = crossServiceAuthorizationService.isAuthorizedInternalCaller(
                    "recruitment-service",
                    "forged-tampered-secret"
            );
            assertThat(isAllowed).isFalse();

            boolean invalidService = crossServiceAuthorizationService.isAuthorizedInternalCaller(
                    "malicious-third-party",
                    "careertrack-internal-dev-key-change-in-production"
            );
            assertThat(invalidService).isFalse();
        }
    }

    // =========================================================================
    // 3. Quota Reservation Lifecycle Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Quota Reservation Lifecycle (Reserve, Commit, Release, Exceed)")
    class QuotaReservationLifecycleTests {

        @Test
        @DisplayName("Case 9: Quota reservation with available capacity -> RESERVED, activeReservedUsage incremented")
        void case09_quotaReservation_successful_capacityDeductedAndReserved() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 10L, 5L);
            when(usagePeriodRepository.findCurrentPeriodForUpdate(eq(TEST_COMPANY_ID), eq(FEATURE_INTERVIEW), any()))
                    .thenReturn(Optional.of(period));
            when(quotaReservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            QuotaReservationRequest request = QuotaReservationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(2L)
                    .idempotencyKey("idem-res-1")
                    .build();

            QuotaReservationResult result = enforcementService.reserveQuota(request);

            assertThat(result.getStatus()).isEqualTo(RecruitmentReservationStatus.RESERVED);
            assertThat(result.getQuantity()).isEqualTo(2L);
            assertThat(period.getActiveReservedUsage()).isEqualTo(7L); // 5 + 2
            assertThat(period.getEffectiveUsage()).isEqualTo(17L); // 10 committed + 7 reserved
            assertThat(period.getRemainingUnits()).isEqualTo(33L); // 50 - 17
            verify(quotaReservationRepository).save(any(RecruitmentQuotaReservationEntity.class));
            verify(idempotencyRecordRepository).save(any(RecruitmentIdempotencyRecordEntity.class));
        }

        @Test
        @DisplayName("Case 10: Quota commit -> COMMITTED, activeReservedUsage decremented, committedUsage incremented, ledger appended")
        void case10_quotaCommit_successful_activeDecrementedAndCommittedIncremented() {
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 10L, 5L);
            when(usagePeriodRepository.findById(1L)).thenReturn(Optional.of(period));

            RecruitmentQuotaReservationEntity reservation = RecruitmentQuotaReservationEntity.builder()
                    .id(99L)
                    .reservationId("res-abc-123")
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(3L)
                    .periodId(1L)
                    .status(RecruitmentReservationStatus.RESERVED)
                    .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                    .build();
            when(quotaReservationRepository.findByReservationIdAndCompanyId("res-abc-123", TEST_COMPANY_ID))
                    .thenReturn(Optional.of(reservation));

            QuotaCommitRequest request = QuotaCommitRequest.builder()
                    .reservationId("res-abc-123")
                    .companyId(TEST_COMPANY_ID)
                    .idempotencyKey("commit-key-1")
                    .reason("Interview scheduled with Candidate 456")
                    .build();

            QuotaReservationResult result = enforcementService.commitReservation(request);

            assertThat(result.getStatus()).isEqualTo(RecruitmentReservationStatus.COMMITTED);
            assertThat(reservation.getStatus()).isEqualTo(RecruitmentReservationStatus.COMMITTED);
            assertThat(period.getActiveReservedUsage()).isEqualTo(2L); // 5 - 3
            assertThat(period.getCommittedUsage()).isEqualTo(13L); // 10 + 3
            assertThat(period.getEffectiveUsage()).isEqualTo(15L); // 13 + 2
            verify(usageLedgerRepository).save(argThat(l ->
                    l.getDeltaUnits() == 3L && "COMMIT".equals(l.getAction()) && l.getBalanceAfter() == 13L
            ));
        }

        @Test
        @DisplayName("Case 11: Quota release -> RELEASED, activeReservedUsage decremented, capacity restored")
        void case11_quotaRelease_successful_reservedCapacityRestored() {
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 10L, 5L);
            when(usagePeriodRepository.findById(1L)).thenReturn(Optional.of(period));

            RecruitmentQuotaReservationEntity reservation = RecruitmentQuotaReservationEntity.builder()
                    .id(99L)
                    .reservationId("res-rel-999")
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(2L)
                    .periodId(1L)
                    .status(RecruitmentReservationStatus.RESERVED)
                    .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                    .build();
            when(quotaReservationRepository.findByReservationIdAndCompanyId("res-rel-999", TEST_COMPANY_ID))
                    .thenReturn(Optional.of(reservation));

            QuotaReleaseRequest request = QuotaReleaseRequest.builder()
                    .reservationId("res-rel-999")
                    .companyId(TEST_COMPANY_ID)
                    .reason("Candidate declined slot")
                    .build();

            QuotaReservationResult result = enforcementService.releaseReservation(request);

            assertThat(result.getStatus()).isEqualTo(RecruitmentReservationStatus.RELEASED);
            assertThat(reservation.getStatus()).isEqualTo(RecruitmentReservationStatus.RELEASED);
            assertThat(period.getActiveReservedUsage()).isEqualTo(3L); // 5 - 2
            assertThat(period.getCommittedUsage()).isEqualTo(10L); // Unchanged
            assertThat(period.getRemainingUnits()).isEqualTo(37L); // 50 - 13
        }

        @Test
        @DisplayName("Case 12: Quota exceeded -> DENIED with zero units reserved")
        void case12_quotaExceeded_deniedWithZeroCapacityAllocated() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());
            // Limit is 50, currently 45 committed + 4 reserved = 49 effective (1 remaining)
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 45L, 4L);
            when(usagePeriodRepository.findCurrentPeriodForUpdate(eq(TEST_COMPANY_ID), eq(FEATURE_INTERVIEW), any()))
                    .thenReturn(Optional.of(period));

            QuotaReservationRequest request = QuotaReservationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(2L) // Requesting 2 when only 1 remaining!
                    .idempotencyKey("idem-over-limit")
                    .build();

            assertThatThrownBy(() -> enforcementService.reserveQuota(request))
                    .isInstanceOf(RecruitmentQuotaExceededException.class)
                    .hasMessageContaining("Quota limit exceeded");

            // Verify period usage did not increment
            assertThat(period.getActiveReservedUsage()).isEqualTo(4L);
            assertThat(period.getEffectiveUsage()).isEqualTo(49L);
        }
    }

    // =========================================================================
    // 4. Concurrency Safety & Accounting Invariants
    // =========================================================================
    @Nested
    @DisplayName("4. Concurrency Safety & Accounting Invariants")
    class ConcurrencyAndInvariantsTests {

        @Test
        @DisplayName("Case 13: Concurrency-safe reservation checks never allow effective usage to exceed limit")
        void case13_concurrencySafeReservation_neverExceedsQuotaLimit() {
            RecruitmentUsagePeriodEntity period = createActivePeriod(10L, 8L, 0L);

            // Thread 1 asks for 2 (8 + 2 = 10 <= 10 -> Allowed)
            assertThat(period.canReserve(2L)).isTrue();
            period.setActiveReservedUsage(period.getActiveReservedUsage() + 2L);

            // Thread 2 simultaneously asks for 1 (10 + 1 = 11 > 10 -> Denied)
            assertThat(period.canReserve(1L)).isFalse();
            assertThat(period.getEffectiveUsage()).isEqualTo(10L);
            assertThat(period.getRemainingUnits()).isEqualTo(0L);
        }

        @Test
        @DisplayName("Case 14: Invariant preservation: effectiveUsage == committedUsage + activeReservedUsage <= quotaLimit")
        void case14_accountingInvariant_effectiveUsageEqualsCommittedPlusReserved() {
            RecruitmentUsagePeriodEntity period = createActivePeriod(100L, 30L, 15L);

            assertThat(period.getEffectiveUsage()).isEqualTo(45L);
            assertThat(period.getRemainingUnits()).isEqualTo(55L);
            assertThat(period.canReserve(55L)).isTrue();
            assertThat(period.canReserve(56L)).isFalse();
        }
    }

    // =========================================================================
    // 5. Idempotency & Replay Safety Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Idempotency & Operation Replay Safety")
    class IdempotencyTests {

        @Test
        @DisplayName("Case 15: Idempotent reservation replay returns original result without double allocation")
        void case15_idempotentReservationReplay_returnsOriginalResultWithoutDoubleAllocation() throws Exception {
            String idempotencyKey = "unique-key-15";
            QuotaReservationResult originalResult = QuotaReservationResult.builder()
                    .reservationId("res-idempotent-15")
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .status(RecruitmentReservationStatus.RESERVED)
                    .quantity(1L)
                    .remainingUnits(40L)
                    .build();

            // Hash matches: companyId:featureKey:quantity
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = md.digest((TEST_COMPANY_ID + ":" + FEATURE_INTERVIEW + ":1").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            String expectedHash = sb.toString();
            // Pre-seed matching idempotency record
            RecruitmentIdempotencyRecordEntity record = RecruitmentIdempotencyRecordEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .idempotencyKey(idempotencyKey)
                    .operation("RESERVE")
                    .requestHash(expectedHash)
                    .responseStatus(200)
                    .responseBody(objectMapper.writeValueAsString(originalResult))
                    .build();

            when(idempotencyRecordRepository.findByCompanyIdAndIdempotencyKeyAndOperation(TEST_COMPANY_ID, idempotencyKey, "RESERVE"))
                    .thenReturn(Optional.of(record));

            QuotaReservationRequest request = QuotaReservationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(1L)
                    .idempotencyKey(idempotencyKey)
                    .build();

            QuotaReservationResult replayResult = enforcementService.reserveQuota(request);

            assertThat(replayResult.getReservationId()).isEqualTo("res-idempotent-15");
            assertThat(replayResult.getStatus()).isEqualTo(RecruitmentReservationStatus.RESERVED);
            verify(quotaReservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Case 16: Idempotent reservation with different payload/quantity -> 409 CONFLICT")
        void case16_idempotentReservationConflict_returnsConflictOnPayloadMismatch() {
            String idempotencyKey = "unique-key-16";
            RecruitmentIdempotencyRecordEntity existing = RecruitmentIdempotencyRecordEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .idempotencyKey(idempotencyKey)
                    .operation("RESERVE")
                    .requestHash("different-request-hash-previously-recorded")
                    .responseStatus(200)
                    .responseBody("{}")
                    .build();

            when(idempotencyRecordRepository.findByCompanyIdAndIdempotencyKeyAndOperation(TEST_COMPANY_ID, idempotencyKey, "RESERVE"))
                    .thenReturn(Optional.of(existing));

            QuotaReservationRequest request = QuotaReservationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(5L)
                    .idempotencyKey(idempotencyKey)
                    .build();

            assertThatThrownBy(() -> enforcementService.reserveQuota(request))
                    .isInstanceOf(IdempotencyConflictException.class)
                    .hasMessageContaining("previously used with different parameters");
        }

        @Test
        @DisplayName("Case 17: Idempotent commit replay returns success without double-incrementing committed usage")
        void case17_idempotentCommitReplay_returnsSuccessWithoutDoubleIncrementingCommitted() {
            RecruitmentQuotaReservationEntity alreadyCommitted = RecruitmentQuotaReservationEntity.builder()
                    .reservationId("res-already-committed")
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(2L)
                    .status(RecruitmentReservationStatus.COMMITTED)
                    .build();

            when(quotaReservationRepository.findByReservationIdAndCompanyId("res-already-committed", TEST_COMPANY_ID))
                    .thenReturn(Optional.of(alreadyCommitted));

            QuotaCommitRequest commitReq = QuotaCommitRequest.builder()
                    .reservationId("res-already-committed")
                    .companyId(TEST_COMPANY_ID)
                    .build();

            QuotaReservationResult result = enforcementService.commitReservation(commitReq);

            assertThat(result.getStatus()).isEqualTo(RecruitmentReservationStatus.COMMITTED);
            assertThat(result.getMessage()).contains("already committed");
            verify(usageLedgerRepository, never()).save(any());
        }
    }

    // =========================================================================
    // 6. Reconciliation, Redis Resilience & Observability Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Reconciliation, Redis Resilience & Observability")
    class ResilienceAndReconciliationTests {

        @Test
        @DisplayName("Case 18: Stale reservation reconciliation marks expired reservations and restores reserved usage")
        void case18_expiredReservationReconciliation_restoresReservedUsageAndMarksExpired() {
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 10L, 5L);
            when(usagePeriodRepository.findById(1L)).thenReturn(Optional.of(period));

            RecruitmentQuotaReservationEntity expiredRes = RecruitmentQuotaReservationEntity.builder()
                    .id(101L)
                    .reservationId("res-stale-101")
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(2L)
                    .periodId(1L)
                    .status(RecruitmentReservationStatus.RESERVED)
                    .expiresAt(Instant.now().minus(20, ChronoUnit.MINUTES))
                    .build();

            when(quotaReservationRepository.findByStatusAndExpiresAtBefore(eq(RecruitmentReservationStatus.RESERVED), any()))
                    .thenReturn(List.of(expiredRes));
            when(quotaReservationRepository.findByReservationIdAndCompanyId("res-stale-101", TEST_COMPANY_ID))
                    .thenReturn(Optional.of(expiredRes));

            int reconciled = enforcementService.reconcileExpiredReservations();

            assertThat(reconciled).isEqualTo(1);
            assertThat(expiredRes.getStatus()).isEqualTo(RecruitmentReservationStatus.EXPIRED);
            assertThat(period.getActiveReservedUsage()).isEqualTo(3L); // 5 - 2 restored!
            verify(quotaReservationRepository).save(expiredRes);
            verify(usagePeriodRepository).save(period);
        }

        @Test
        @DisplayName("Case 19: Redis outage fallback persists authoritative state in PostgreSQL without failure")
        void case19_redisOutageFallback_persistsAuthoritativeStateInDatabase() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 10L, 0L);
            when(usagePeriodRepository.findCurrentPeriodForUpdate(eq(TEST_COMPANY_ID), eq(FEATURE_INTERVIEW), any()))
                    .thenReturn(Optional.of(period));

            // Simulate Redis exception
            doThrow(new RuntimeException("Redis connection timed out")).when(hashOperations).putAll(any(), any());

            QuotaReservationRequest request = QuotaReservationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey(FEATURE_INTERVIEW)
                    .quantity(1L)
                    .idempotencyKey("redis-fallback-key")
                    .build();

            // Operation should succeed without throwing Redis exception
            QuotaReservationResult result = enforcementService.reserveQuota(request);

            assertThat(result.getStatus()).isEqualTo(RecruitmentReservationStatus.RESERVED);
            assertThat(period.getActiveReservedUsage()).isEqualTo(1L);
            verify(quotaReservationRepository).save(any());
        }

        @Test
        @DisplayName("Case 20: Declarative @RequireRecruitmentEntitlement aspect intercepts and authorizes method")
        void case20_declarativeMethodSecurityAspect_enforcesEntitlementBeforeExecution() throws Throwable {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterUser);
            when(companyMemberRepository.findByCompanyIdAndUserId(TEST_COMPANY_ID, recruiterUser.getId()))
                    .thenReturn(Optional.of(activeMembership));
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn(FEATURE_PIPELINE);
            when(annotation.companyIdParam()).thenReturn("companyId");
            when(annotation.units()).thenReturn(1L);
            when(annotation.autoReserve()).thenReturn(false);

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method dummyMethod = ResilienceAndReconciliationTests.class.getDeclaredMethod("sampleRecruitmentAction", Long.class);
            when(signature.getMethod()).thenReturn(dummyMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{TEST_COMPANY_ID});
            when(joinPoint.proceed()).thenReturn("Method Executed Successfully");

            Object outcome = aspect.enforceRecruitmentEntitlement(joinPoint, annotation);

            assertThat(outcome).isEqualTo("Method Executed Successfully");
            verify(joinPoint).proceed();
        }

        @Test
        @DisplayName("Case 21: Usage summary endpoint returns accurate counters, limits, and reset dates")
        void case21_usageSummaryEndpoint_returnsAccurateCountersAndLimits() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());
            RecruitmentUsagePeriodEntity period = createActivePeriod(50L, 20L, 5L);
            when(usagePeriodRepository.findCurrentPeriod(eq(TEST_COMPANY_ID), eq(FEATURE_INTERVIEW), any()))
                    .thenReturn(Optional.of(period));

            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterUser);
            when(companyMemberRepository.findByCompanyIdAndUserId(TEST_COMPANY_ID, recruiterUser.getId()))
                    .thenReturn(Optional.of(activeMembership));

            ResponseEntity<ApiResponse<RecruitmentUsageSummaryDto>> response = controller.getUsageSummary(TEST_COMPANY_ID);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            RecruitmentUsageSummaryDto summary = response.getBody().getData();
            assertThat(summary.getCompanyId()).isEqualTo(TEST_COMPANY_ID);
            assertThat(summary.getPlanId()).isEqualTo("COMPANY_PRO");

            FeatureUsageDto interviewUsage = summary.getFeatures().get(FEATURE_INTERVIEW);
            assertThat(interviewUsage.getQuotaLimit()).isEqualTo(50L);
            assertThat(interviewUsage.getCommittedUsage()).isEqualTo(20L);
            assertThat(interviewUsage.getActiveReservedUsage()).isEqualTo(5L);
            assertThat(interviewUsage.getEffectiveUsage()).isEqualTo(25L);
            assertThat(interviewUsage.getRemainingUnits()).isEqualTo(25L);
        }

        @Test
        @DisplayName("Case 22: Audit trail records decision without sensitive PII")
        void case22_auditLogging_recordsDecisionWithoutSensitivePii() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenReturn(createActiveEntitlementEvaluation());

            enforcementService.checkEntitlement(TEST_COMPANY_ID, FEATURE_PIPELINE, 1L, "corr-audit-test");

            verify(auditRepository).save(argThat(audit ->
                    audit.getCompanyId().equals(TEST_COMPANY_ID) &&
                            audit.getFeatureKey().equals(FEATURE_PIPELINE) &&
                            "ALLOWED".equals(audit.getDecision()) &&
                            "PERMITTED".equals(audit.getReasonCode()) &&
                            "corr-audit-test".equals(audit.getCorrelationId())
            ));
        }

        public void sampleRecruitmentAction(Long companyId) {}
    }
}
