package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import com.hyrrapp.modules.billing.exception.dto.EffectiveSubscriptionAccessDto;
import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionEntity;
import com.hyrrapp.modules.billing.exception.repository.SubscriptionExceptionRepository;
import com.hyrrapp.modules.billing.exception.service.SubscriptionOverrideEvaluationServiceImpl;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Subscription Override Evaluation Engine Tests")
class SubscriptionOverrideEvaluationEngineTest {

    @Mock
    private SubscriptionExceptionRepository exceptionRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private CompanySeatPolicyRepository seatPolicyRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private BillingPermissionService permissionService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private SubscriptionOverrideEvaluationServiceImpl evaluationService;

    private User adminUser;
    private SubscriptionEntity standardSubscription;
    private SubscriptionExceptionEntity gracePeriodExtensionException;
    private SubscriptionExceptionEntity featureGrantException;
    private SubscriptionExceptionEntity seatOverrideException;
    private SubscriptionExceptionEntity quotaOverrideException;

    @BeforeEach
    void setUp() {
        adminUser = User.builder()
                .id(1L)
                .email("admin@hyrr.internal")
                .role(Role.SUPER_ADMIN)
                .build();

        standardSubscription = SubscriptionEntity.builder()
                .id(100L)
                .companyId(50L)
                .status(SubscriptionStatus.PAST_DUE)
                .startDate(LocalDateTime.now().minusMonths(1))
                .currentPeriodEnd(LocalDateTime.now().minusDays(2))
                .gracePeriodEndDate(LocalDateTime.now().minusDays(1))
                .autoRenew(true)
                .build();

        gracePeriodExtensionException = SubscriptionExceptionEntity.builder()
                .id(501L)
                .exceptionNumber("EXC-2026-0501")
                .companyId(50L)
                .subscriptionId(100L)
                .category(SubscriptionExceptionCategory.LIFECYCLE)
                .exceptionType(SubscriptionExceptionType.GRACE_PERIOD_EXTENSION)
                .status(SubscriptionExceptionStatus.ACTIVE)
                .title("10-day grace period extension")
                .justification("Bank transfer processing")
                .requestedDateValue(LocalDateTime.now().plusDays(10))
                .effectiveFrom(LocalDateTime.now().minusDays(1))
                .effectiveTo(LocalDateTime.now().plusDays(10))
                .build();

        featureGrantException = SubscriptionExceptionEntity.builder()
                .id(502L)
                .exceptionNumber("EXC-2026-0502")
                .companyId(50L)
                .subscriptionId(100L)
                .category(SubscriptionExceptionCategory.ENTITLEMENT)
                .exceptionType(SubscriptionExceptionType.FEATURE_GRANT)
                .status(SubscriptionExceptionStatus.ACTIVE)
                .title("Advanced Analytics Trial")
                .justification("Pilot evaluation")
                .targetFeatureCode("ADVANCED_ANALYTICS_REPORTING")
                .effectiveFrom(LocalDateTime.now().minusHours(1))
                .effectiveTo(LocalDateTime.now().plusDays(15))
                .build();

        seatOverrideException = SubscriptionExceptionEntity.builder()
                .id(503L)
                .exceptionNumber("EXC-2026-0503")
                .companyId(50L)
                .subscriptionId(100L)
                .category(SubscriptionExceptionCategory.CAPACITY)
                .exceptionType(SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION)
                .status(SubscriptionExceptionStatus.ACTIVE)
                .title("Temporary 35 seat capacity")
                .justification("Hiring sprint")
                .originalSeatLimit(5)
                .requestedSeatLimit(35)
                .effectiveFrom(LocalDateTime.now().minusHours(1))
                .effectiveTo(LocalDateTime.now().plusDays(30))
                .build();

        quotaOverrideException = SubscriptionExceptionEntity.builder()
                .id(504L)
                .exceptionNumber("EXC-2026-0504")
                .companyId(50L)
                .subscriptionId(100L)
                .category(SubscriptionExceptionCategory.CAPACITY)
                .exceptionType(SubscriptionExceptionType.QUOTA_INCREASE)
                .status(SubscriptionExceptionStatus.ACTIVE)
                .title("Job posting quota increase")
                .justification("Recruiting campaign")
                .targetMetricKey("JOB_POSTINGS")
                .originalQuotaLimit(BigDecimal.valueOf(20))
                .requestedQuotaLimit(BigDecimal.valueOf(250))
                .effectiveFrom(LocalDateTime.now().minusHours(1))
                .effectiveTo(LocalDateTime.now().plusDays(30))
                .build();
    }

    @Nested
    @DisplayName("Financial Safeguard & Access Extension Tests")
    class FinancialSafeguardTests {

        @Test
        @DisplayName("Financial Invariance: Grace period extension grants temporary access WITHOUT altering delinquent subscription status")
        void gracePeriodExtensionPreservesDelinquentStatusWithoutFabricatingPayment() {
            when(billingOwnershipGuard.resolvePrincipal(authentication)).thenReturn(adminUser);
            when(billingOwnershipGuard.isPlatformAdmin(adminUser)).thenReturn(true);
            when(subscriptionRepository.findById(100L)).thenReturn(Optional.of(standardSubscription));
            when(exceptionRepository.findActiveEffectiveExceptions(eq(50L), any(LocalDateTime.class)))
                    .thenReturn(List.of(gracePeriodExtensionException));

            EffectiveSubscriptionAccessDto result = evaluationService.getEffectiveAccess(50L, 100L, authentication);

            assertThat(result).isNotNull();
            assertThat(result.isAccessGranted()).isTrue();
            assertThat(result.getEffectiveStatus()).isEqualTo("GRACE_PERIOD_EXTENDED");

            // CRITICAL INVARIANCE: Real underlying subscription status remains PAST_DUE
            assertThat(result.getStandardStatus()).isEqualTo("PAST_DUE");
            assertThat(result.isFinancialIntegrityProtected()).isTrue();
            assertThat(result.getEffectiveGracePeriodEndDate()).isAfter(standardSubscription.getGracePeriodEndDate());
        }

        @Test
        @DisplayName("When no exceptions exist, standard delinquent status applies and access is not granted")
        void noExceptionsReturnsStandardDelinquentAccess() {
            when(billingOwnershipGuard.resolvePrincipal(authentication)).thenReturn(adminUser);
            when(billingOwnershipGuard.isPlatformAdmin(adminUser)).thenReturn(true);
            when(subscriptionRepository.findById(100L)).thenReturn(Optional.of(standardSubscription));
            when(exceptionRepository.findActiveEffectiveExceptions(eq(50L), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            EffectiveSubscriptionAccessDto result = evaluationService.getEffectiveAccess(50L, 100L, authentication);

            assertThat(result).isNotNull();
            assertThat(result.isAccessGranted()).isFalse();
            assertThat(result.getEffectiveStatus()).isEqualTo("PAST_DUE");
            assertThat(result.getStandardStatus()).isEqualTo("PAST_DUE");
        }
    }

    @Nested
    @DisplayName("Entitlement & Feature Override Tests")
    class FeatureOverrideTests {

        @Test
        @DisplayName("isFeatureGrantedByException returns true when active exception exists for feature")
        void featureGrantedWhenActiveExceptionExists() {
            when(exceptionRepository.findActiveFeatureGrants(eq(50L), eq("ADVANCED_ANALYTICS_REPORTING"), any(LocalDateTime.class)))
                    .thenReturn(List.of(featureGrantException));

            boolean granted = evaluationService.isFeatureGrantedByException(50L, "ADVANCED_ANALYTICS_REPORTING");

            assertThat(granted).isTrue();
        }

        @Test
        @DisplayName("isFeatureGrantedByException returns false when no active exception exists for feature")
        void featureNotGrantedWhenNoActiveException() {
            when(exceptionRepository.findActiveFeatureGrants(eq(50L), eq("UNGRANTED_FEATURE"), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            boolean granted = evaluationService.isFeatureGrantedByException(50L, "UNGRANTED_FEATURE");

            assertThat(granted).isFalse();
        }
    }

    @Nested
    @DisplayName("Capacity & Quota Override Tests")
    class CapacityAndQuotaOverrideTests {

        @Test
        @DisplayName("getEffectiveSeatLimit returns higher seat limit from active exception")
        void seatLimitExceptionOverridesStandardLimit() {
            when(exceptionRepository.findActiveEffectiveByType(eq(50L), eq(SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION), any(LocalDateTime.class)))
                    .thenReturn(List.of(seatOverrideException));

            Integer effectiveSeats = evaluationService.getEffectiveSeatLimit(50L, 5);

            assertThat(effectiveSeats).isEqualTo(35);
        }

        @Test
        @DisplayName("getEffectiveQuotaLimit returns higher quota limit from active exception")
        void quotaIncreaseOverridesStandardLimit() {
            when(exceptionRepository.findActiveQuotaExceptions(eq(50L), eq("JOB_POSTINGS"), any(LocalDateTime.class)))
                    .thenReturn(List.of(quotaOverrideException));

            BigDecimal effectiveQuota = evaluationService.getEffectiveQuotaLimit(50L, "JOB_POSTINGS", BigDecimal.valueOf(20));

            assertThat(effectiveQuota).isEqualByComparingTo(BigDecimal.valueOf(250));
        }

        @Test
        @DisplayName("getEffectiveGracePeriodEndDate resolves the latest extended date")
        void gracePeriodExtensionResolvesLatestDate() {
            LocalDateTime standardEnd = LocalDateTime.now().plusDays(2);
            when(exceptionRepository.findActiveEffectiveByType(eq(50L), eq(SubscriptionExceptionType.GRACE_PERIOD_EXTENSION), any(LocalDateTime.class)))
                    .thenReturn(List.of(gracePeriodExtensionException));

            LocalDateTime effectiveEnd = evaluationService.getEffectiveGracePeriodEndDate(50L, 100L, standardEnd);

            assertThat(effectiveEnd).isEqualTo(gracePeriodExtensionException.getRequestedDateValue());
        }

        @Test
        @DisplayName("isSuspensionExempt returns true when active exemption exists")
        void suspensionExemptWhenExceptionActive() {
            SubscriptionExceptionEntity exemption = SubscriptionExceptionEntity.builder()
                    .id(505L)
                    .companyId(50L)
                    .subscriptionId(100L)
                    .exceptionType(SubscriptionExceptionType.SUSPENSION_EXEMPTION)
                    .status(SubscriptionExceptionStatus.ACTIVE)
                    .build();

            when(exceptionRepository.findActiveEffectiveByType(eq(50L), eq(SubscriptionExceptionType.SUSPENSION_EXEMPTION), any(LocalDateTime.class)))
                    .thenReturn(List.of(exemption));

            boolean exempt = evaluationService.isSuspensionExempt(50L, 100L);

            assertThat(exempt).isTrue();
        }
    }
}
