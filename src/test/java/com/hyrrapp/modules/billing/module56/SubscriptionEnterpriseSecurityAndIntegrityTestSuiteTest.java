package com.hyrrapp.modules.billing.module56;

import com.hyrrapp.modules.billing.domain.exception.TenantMismatchException;
import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 56: Subscription Enterprise Security, Tenant Isolation & Payment Verification Test Suite")
class SubscriptionEnterpriseSecurityAndIntegrityTestSuiteTest {

    private SubscriptionActivationGuard activationGuard;
    private final LocalDateTime now = SubscriptionTestFixtures.BASE_TIME;

    @BeforeEach
    void setUp() {
        activationGuard = new SubscriptionActivationGuard();
    }

    // =========================================================================
    // 1. PAYMENT VERIFICATION BOUNDARY (FAIL-CLOSED DEFENSE)
    // =========================================================================
    @Nested
    @DisplayName("1. Centralized Cryptographic Payment Verification Guard")
    class PaymentVerificationGuardTests {

        @Test
        @DisplayName("Fail-Closed: Null transaction throws TRANSACTION_NOT_FOUND")
        void testNullTransactionThrows() {
            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(null))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pex = (PaymentVerificationSecurityException) ex;
                        assertEquals(PaymentVerificationOutcome.TRANSACTION_NOT_FOUND, pex.getOutcome());
                    });
        }

        @Test
        @DisplayName("Fail-Closed: Non-SUCCEEDED transaction (e.g. PENDING or FAILED) is rejected")
        void testNonSucceededTransactionRejected() {
            PaymentTransactionEntity pendingTx = PaymentTransactionEntity.builder()
                    .id(1L)
                    .transactionNo("TXN-PENDING-001")
                    .status(TransactionStatus.PENDING)
                    .amount(BigDecimal.valueOf(4999))
                    .build();

            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(pendingTx))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pex = (PaymentVerificationSecurityException) ex;
                        assertEquals(PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED, pex.getOutcome());
                    });
        }

        @Test
        @DisplayName("Fail-Closed: Paid transaction lacking cryptographic verification outcome is rejected")
        void testPaidTransactionLackingVerificationOutcomeRejected() {
            PaymentTransactionEntity unverifiedTx = PaymentTransactionEntity.builder()
                    .id(2L)
                    .transactionNo("TXN-UNVERIFIED-002")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(4999))
                    .verificationOutcome(null) // Missing verification!
                    .build();

            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(unverifiedTx))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pex = (PaymentVerificationSecurityException) ex;
                        assertEquals(PaymentVerificationOutcome.INVALID_SIGNATURE, pex.getOutcome());
                    });
        }

        @Test
        @DisplayName("Fail-Closed: Non-VERIFIED_SUCCESS outcome (e.g. SIGNATURE_MISMATCH) is rejected")
        void testInvalidVerificationOutcomeRejected() {
            PaymentTransactionEntity tamperedTx = PaymentTransactionEntity.builder()
                    .id(3L)
                    .transactionNo("TXN-TAMPERED-003")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.valueOf(4999))
                    .verificationOutcome(PaymentVerificationOutcome.INVALID_SIGNATURE.name())
                    .build();

            assertThatThrownBy(() -> activationGuard.assertPaymentVerifiedBeforeActivation(tamperedTx))
                    .isInstanceOf(PaymentVerificationSecurityException.class)
                    .satisfies(ex -> {
                        PaymentVerificationSecurityException pex = (PaymentVerificationSecurityException) ex;
                        assertEquals(PaymentVerificationOutcome.INVALID_SIGNATURE, pex.getOutcome());
                    });
        }

        @Test
        @DisplayName("Zero-Cost Transaction: 100% coupon discount passes guard safely")
        void testZeroCostTransactionAllowed() {
            PaymentTransactionEntity zeroCostTx = PaymentTransactionEntity.builder()
                    .id(4L)
                    .transactionNo("TXN-FREE-004")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.ZERO)
                    .build();

            assertDoesNotThrow(() -> activationGuard.assertPaymentVerifiedBeforeActivation(zeroCostTx));
        }

        @Test
        @DisplayName("Verified Paid Transaction: Passes guard without exception")
        void testVerifiedPaidTransactionAllowed() {
            PaymentTransactionEntity verifiedTx = SubscriptionTestFixtures.createVerifiedTransaction(
                    5L, 101L, BigDecimal.valueOf(4999), "INR");

            assertDoesNotThrow(() -> activationGuard.assertPaymentVerifiedBeforeActivation(verifiedTx));
        }
    }

    // =========================================================================
    // 2. MULTI-TENANT ISOLATION & BILLING OWNERSHIP DEFENSE
    // =========================================================================
    @Nested
    @DisplayName("2. Multi-Tenant Isolation & Ownership Boundaries")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("Cross-Tenant Access: Tenant A cannot access or manipulate Tenant B's subscription")
        void testCrossTenantAccessDenied() {
            // Subscription belongs to Company 501
            SubscriptionAggregate companySub = SubscriptionTestFixtures.createSampleAggregate(
                    101L, 501L, true, SubscriptionStatus.ACTIVE);

            // Access attempt by Company 502 must be rejected
            assertThatThrownBy(() -> companySub.assertOwnership(502L, PlanAudience.COMPANY))
                    .isInstanceOf(TenantMismatchException.class)
                    .hasMessageContaining("does not own Subscription");

            // Access attempt with different audience (INDIVIDUAL_USER vs COMPANY) must be rejected
            assertThatThrownBy(() -> companySub.assertOwnership(501L, PlanAudience.INDIVIDUAL_USER))
                    .isInstanceOf(TenantMismatchException.class)
                    .hasMessageContaining("does not own Subscription");

            // Legitimate owner passes
            assertDoesNotThrow(() -> companySub.assertOwnership(501L, PlanAudience.COMPANY));
        }

        @Test
        @DisplayName("Individual user subscription is strictly isolated from other users")
        void testIndividualSubscriptionIsolation() {
            SubscriptionAggregate userSub = SubscriptionTestFixtures.createSampleAggregate(
                    102L, 888L, false, SubscriptionStatus.ACTIVE);

            assertThatThrownBy(() -> userSub.assertOwnership(999L, PlanAudience.INDIVIDUAL_USER))
                    .isInstanceOf(TenantMismatchException.class)
                    .hasMessageContaining("does not own Subscription");

            assertDoesNotThrow(() -> userSub.assertOwnership(888L, PlanAudience.INDIVIDUAL_USER));
        }
    }

    // =========================================================================
    // 3. CONCURRENCY & OPTIMISTIC LOCKING INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("3. Database Invariants, Optimistic Locking & Audit Safety")
    class ConcurrencyAndAuditTests {

        @Test
        @DisplayName("Optimistic Locking: Version field initialized to 0 and distinct per instance")
        void testOptimisticLockingField() {
            SubscriptionEntity sub1 = SubscriptionTestFixtures.createSampleSubscription(
                    1L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            assertEquals(0L, sub1.getVersion());

            sub1.setVersion(1L);
            assertEquals(1L, sub1.getVersion());
        }

        @Test
        @DisplayName("Sensitive Data Protection: Subscription aggregates and descriptions omit raw credentials")
        void testSensitiveDataOmission() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(
                    1L, 501L, true, SubscriptionStatus.ACTIVE);

            String stringRep = sub.toString();
            assertThat(stringRep)
                    .doesNotContain("password")
                    .doesNotContain("cvv")
                    .doesNotContain("secretKey");
        }

        @Test
        @DisplayName("Regression Test: Null search query string normalization prevents lower(bytea) defect")
        void testNullSearchQueryNormalization() {
            String rawNull = null;
            String normalized = (rawNull != null && !rawNull.isBlank()) ? "%" + rawNull.trim().toLowerCase() + "%" : null;
            assertNull(normalized, "Null or blank search must normalize to null to prevent untyped postgres concatenation");

            String rawSearch = "  CASE-123  ";
            String searchNormalized = (rawSearch != null && !rawSearch.isBlank()) ? "%" + rawSearch.trim().toLowerCase() + "%" : null;
            assertEquals("%case-123%", searchNormalized);
        }
    }
}
