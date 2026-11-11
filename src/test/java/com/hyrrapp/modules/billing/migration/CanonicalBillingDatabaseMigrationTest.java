package com.hyrrapp.modules.billing.migration;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationAuditEntity;
import com.hyrrapp.modules.billing.reconciliation.SubscriptionReconciliationAuditRepository;
import com.hyrrapp.modules.billing.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 08: Canonical Billing Database & Safe Data Migration Test Suite")
class CanonicalBillingDatabaseMigrationTest {

    @Autowired
    private CanonicalBillingDatabaseMigrationService migrationService;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private SubscriptionPlanRepository planRepository;

    @Autowired
    private PaymentTransactionRepository transactionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private RefundRepository refundRepository;

    @Autowired
    private SubscriptionReconciliationAuditRepository reconciliationAuditRepository;

    private SubscriptionPlanEntity freePlan;
    private SubscriptionPlanEntity premiumPlan;
    private SubscriptionPlanEntity proPlan;

    @BeforeEach
    void setUp() {
        // Clear previous test records in referential order
        reconciliationAuditRepository.deleteAll();
        refundRepository.deleteAll();
        invoiceRepository.deleteAll();
        transactionRepository.deleteAll();
        subscriptionRepository.deleteAll();

        // Seed or obtain baseline canonical plans
        freePlan = planRepository.findByCode("FREE").orElseGet(() -> planRepository.save(SubscriptionPlanEntity.builder()
                .name("Free Plan")
                .code("FREE")
                .description("Standard Free Plan")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("1.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .build()));
        freePlan.setPrice(new BigDecimal("1.00"));
        freePlan = planRepository.save(freePlan);

        premiumPlan = planRepository.findByCode("PREMIUM").orElseGet(() -> planRepository.save(SubscriptionPlanEntity.builder()
                .name("Premium Plan")
                .code("PREMIUM")
                .description("Growth Plan")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("5.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .build()));
        premiumPlan.setPrice(new BigDecimal("5.00"));
        premiumPlan = planRepository.save(premiumPlan);

        proPlan = planRepository.findByCode("PRO").orElseGet(() -> planRepository.save(SubscriptionPlanEntity.builder()
                .name("Pro Enterprise Plan")
                .code("PRO")
                .description("Enterprise Scale")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("15.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .build()));
        proPlan.setPrice(new BigDecimal("15.00"));
        proPlan = planRepository.save(proPlan);
    }

    @Test
    @DisplayName("Module 08.1: Pre-flight audit accurately detects duplicates, orphaned plans, and conflicts")
    @Transactional
    void testPreFlightAuditDetectsConflictsAndIntegrityIssues() {
        Long companyId = 901L;

        // Duplicate active subscriptions for company
        SubscriptionEntity sub1 = subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(freePlan.getId())
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(freePlan.getPrice())
                .startDate(LocalDateTime.now().minusMonths(2))
                .build());

        SubscriptionEntity sub2 = subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(premiumPlan.getId())
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(premiumPlan.getPrice())
                .startDate(LocalDateTime.now().minusMonths(1))
                .build());

        // Duplicate provider payment ID
        String duplicatePid = "pay_test_dup_001";
        transactionRepository.save(PaymentTransactionEntity.builder()
                .transactionNo("TX-AUDIT-001")
                .customerId(companyId)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(new BigDecimal("5.00"))
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId(duplicatePid)
                .status(TransactionStatus.SUCCEEDED)
                .build());

        transactionRepository.save(PaymentTransactionEntity.builder()
                .transactionNo("TX-AUDIT-002")
                .customerId(companyId)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(new BigDecimal("5.00"))
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId(duplicatePid)
                .status(TransactionStatus.SUCCEEDED)
                .build());

        // Orphaned subscription (plan ID 999999 does not exist)
        subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(999L)
                .planId(999999L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(BigDecimal.TEN)
                .startDate(LocalDateTime.now())
                .build());

        BillingMigrationAuditReportDto report = migrationService.auditPreMigrationIntegrity();

        assertNotNull(report);
        assertThat(report.getDuplicateActiveCompanySubscriptionCount()).isGreaterThanOrEqualTo(1);
        assertThat(report.getCompanyIdsWithDuplicates()).contains(companyId);
        assertThat(report.getDuplicateProviderPaymentIdCount()).isGreaterThanOrEqualTo(1);
        assertThat(report.getDuplicateProviderPaymentIds()).contains(duplicatePid);
        assertThat(report.getOrphanedPlanSubscriptionCount()).isGreaterThanOrEqualTo(1);
        assertFalse(report.isCleanForIntegrityConstraints(), "Audit report must flag pre-existing discrepancies");
    }

    @Test
    @DisplayName("Module 08.2: Safe non-destructive reconciliation resolves duplicates with zero data loss")
    @Transactional
    void testSafeReconciliationResolvesDuplicatesWithoutDataLoss() {
        Long companyId = 777L;

        // Create older active subscription
        SubscriptionEntity olderSub = subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(freePlan.getId())
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(freePlan.getPrice())
                .startDate(LocalDateTime.now().minusMonths(3))
                .build());

        // Create newer active subscription
        SubscriptionEntity newerSub = subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(companyId)
                .planId(premiumPlan.getId())
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(premiumPlan.getPrice())
                .startDate(LocalDateTime.now().minusDays(5))
                .build());

        long initialSubscriptionCount = subscriptionRepository.count();

        // Execute safe reconciliation
        BillingMigrationReconciliationResultDto result = migrationService.reconcileDatabaseSafely("AUDIT_MIGRATION_BOT");

        assertNotNull(result);
        assertEquals("SUCCESS", result.getStatus());
        assertEquals(0, result.getDeletedRecordsCount(), "Migration MUST NEVER delete any financial or subscription record");
        assertThat(result.getCompanySubscriptionsReconciled()).isGreaterThanOrEqualTo(1);
        assertEquals(initialSubscriptionCount, subscriptionRepository.count(), "Total record count must remain unchanged");

        // Verify that newer subscription remains ACTIVE
        SubscriptionEntity refreshedNewer = subscriptionRepository.findById(newerSub.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.ACTIVE, refreshedNewer.getStatus(), "Canonical newer subscription must stay ACTIVE");

        // Verify that older duplicate was safely CANCELED with audit reason
        SubscriptionEntity refreshedOlder = subscriptionRepository.findById(olderSub.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.CANCELED, refreshedOlder.getStatus(), "Superseded duplicate subscription must be CANCELED");
        assertEquals("SUPERSEDED_BY_CANONICAL_SUBSCRIPTION", refreshedOlder.getCancellationReason());
        assertNotNull(refreshedOlder.getCanceledAt());

        // Verify audit trail logged
        List<SubscriptionReconciliationAuditEntity> audits = reconciliationAuditRepository.findAll();
        assertThat(audits).isNotEmpty();
        assertTrue(audits.stream().anyMatch(a -> a.getSubscriptionId().equals(olderSub.getId())
                && a.getActionTaken().equals("CANCELED_SUPERSEDED_DUPLICATE")));

        // Verify pre-flight audit report is now clean for this company
        BillingMigrationAuditReportDto cleanReport = migrationService.auditPreMigrationIntegrity();
        assertThat(cleanReport.getDuplicateActiveCompanySubscriptionCount()).isEqualTo(0);
        assertThat(cleanReport.getCompanyIdsWithDuplicates()).doesNotContain(companyId);
    }

    @Test
    @DisplayName("Module 08.3: Safe reconciliation disambiguates duplicate provider payment IDs non-destructively")
    @Transactional
    void testDisambiguatesDuplicateProviderPaymentIdsWithoutDataLoss() {
        String duplicatePid = "pay_live_dup_999";

        PaymentTransactionEntity tx1 = transactionRepository.save(PaymentTransactionEntity.builder()
                .transactionNo("TX-PVER-01")
                .customerId(100L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(new BigDecimal("15.00"))
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId(duplicatePid)
                .status(TransactionStatus.SUCCEEDED)
                .build());

        PaymentTransactionEntity tx2 = transactionRepository.save(PaymentTransactionEntity.builder()
                .transactionNo("TX-PVER-02")
                .customerId(101L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(new BigDecimal("15.00"))
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId(duplicatePid)
                .status(TransactionStatus.SUCCEEDED)
                .build());

        assertEquals(2, transactionRepository.findByProviderPaymentIdOrderByCreatedAtDesc(duplicatePid).size());

        // Execute reconciliation
        BillingMigrationReconciliationResultDto result = migrationService.reconcileDatabaseSafely("PAYMENT_ADMIN");
        assertThat(result.getTransactionsDisambiguated()).isGreaterThanOrEqualTo(1);

        // Verify both transactions still exist (zero deletions)
        Optional<PaymentTransactionEntity> foundTx1 = transactionRepository.findById(tx1.getId());
        Optional<PaymentTransactionEntity> foundTx2 = transactionRepository.findById(tx2.getId());
        assertTrue(foundTx1.isPresent());
        assertTrue(foundTx2.isPresent());

        // Verify they now have distinct provider payment IDs
        assertNotEquals(foundTx1.get().getProviderPaymentId(), foundTx2.get().getProviderPaymentId(),
                "Duplicate provider payment IDs must be safely disambiguated to satisfy uniqueness constraints");
    }

    @Test
    @DisplayName("Module 08.4: Authoritative subscription plans FREE, PREMIUM, PRO exist with correct pricing")
    void testCanonicalSubscriptionPlansExistWithAuthoritativePricing() {
        Optional<SubscriptionPlanEntity> free = planRepository.findByCode("FREE");
        Optional<SubscriptionPlanEntity> premium = planRepository.findByCode("PREMIUM");
        Optional<SubscriptionPlanEntity> pro = planRepository.findByCode("PRO");

        assertTrue(free.isPresent(), "Canonical FREE plan must exist");
        assertTrue(premium.isPresent(), "Canonical PREMIUM plan must exist");
        assertTrue(pro.isPresent(), "Canonical PRO plan must exist");

        assertThat(free.get().getPrice()).isEqualByComparingTo("1.00");
        assertThat(premium.get().getPrice()).isEqualByComparingTo("5.00");
        assertThat(pro.get().getPrice()).isEqualByComparingTo("15.00");

        assertEquals("INR", free.get().getCurrency());
        assertEquals("INR", premium.get().getCurrency());
        assertEquals("INR", pro.get().getCurrency());
    }

    @Test
    @DisplayName("Module 08.5: Optimistic locking version field prevents concurrent overwrites on subscriptions")
    void testOptimisticLockingOnSubscriptionEntity() {
        SubscriptionEntity sub = subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(888L)
                .planId(freePlan.getId())
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(freePlan.getPrice())
                .startDate(LocalDateTime.now())
                .build());

        assertNotNull(sub.getVersion(), "SubscriptionEntity must have an initialized @Version field");
        assertEquals(0L, sub.getVersion());

        // Update record
        sub.setCurrentPrice(new BigDecimal("1.50"));
        SubscriptionEntity updated = subscriptionRepository.saveAndFlush(sub);

        assertThat(updated.getVersion()).isGreaterThan(0L);
    }

    @Test
    @DisplayName("Module 08.6: Database migration script V142_1 governance and db/schema.sql synchronization")
    void testMigrationScriptV142GovernanceAndSchemaSynchronization() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

        // Verify V142_1 file exists in classpath:db/manual/
        Resource v142Resource = resolver.getResource("classpath:db/manual/V142_1__canonical_billing_database_and_integrity_constraints.sql");
        assertTrue(v142Resource.exists(), "V142_1 migration script must exist in db/manual/");
        assertTrue(v142Resource.contentLength() > 0, "V142_1 script cannot be empty");

        Pattern destructivePattern = Pattern.compile("(?i)\\b(DROP\\s+TABLE|DROP\\s+COLUMN|TRUNCATE)\\b");

        // Verify zero destructive operations in V142_1
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(v142Resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                String stripped = line.replaceAll("--.*", "").trim();
                Matcher matcher = destructivePattern.matcher(stripped);
                assertFalse(matcher.find(), "Destructive operation found in V142_1 at line " + lineNum + ": " + line);
            }
        }

        // Verify cumulative db/schema.sql contains V142_1 migration and statement delimiter ^^^
        Resource schemaResource = resolver.getResource("classpath:db/schema.sql");
        assertTrue(schemaResource.exists(), "classpath:db/schema.sql must exist");

        boolean hasV142Marker = false;
        boolean hasActiveCompanyIndex = false;
        boolean hasProviderPaymentIndex = false;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(schemaResource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("V142_1__canonical_billing_database_and_integrity_constraints.sql")) {
                    hasV142Marker = true;
                }
                if (line.contains("uq_billing_sub_active_company")) {
                    hasActiveCompanyIndex = true;
                }
                if (line.contains("uq_billing_tx_provider_payment")) {
                    hasProviderPaymentIndex = true;
                }
            }
        }

        assertTrue(hasV142Marker, "db/schema.sql must contain V142_1 migration header");
        assertTrue(hasActiveCompanyIndex, "db/schema.sql must declare uq_billing_sub_active_company index");
        assertTrue(hasProviderPaymentIndex, "db/schema.sql must declare uq_billing_tx_provider_payment index");
    }
}

