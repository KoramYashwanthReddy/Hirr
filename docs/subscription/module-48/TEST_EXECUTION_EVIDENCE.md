# HirrApp Module 48: Test Execution Evidence

## Primary Test Suite: Module 48

```bash
./mvnw.cmd test -Dtest=CustomerBillingCenterAndInvoiceSecurityTest
```

### Execution Output Log

```text
[INFO] Scanning for projects...
[INFO] ------------------------< com.hyrrapp:hyrrapp >-------------------------
[INFO] Building  0.0.1-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Running Module 48: Billing History, Transactions & Invoice Center Security Tests
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.563 s -- in Module 48: Billing History, Transactions & Invoice Center Security Tests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  26.089 s
[INFO] Finished at: 2026-10-18T17:57:20+05:30
```

### Verified Test Cases

| Test Case | Scenario / Domain | Result |
|:---|:---|:---|
| `scenarioA_viewAuthorizedInvoiceSnapshot` | Scenario A: Customer views their authorized invoice matching immutable snapshot | PASS |
| `scenarioB_downloadInvoicePdf` | Scenario B: Authorized customer securely downloads invoice PDF stream | PASS |
| `scenarioC_documentGenerationStatus` | Scenario C: Invoice document metadata returns authoritative generation status | PASS |
| `scenarioD_viewPaymentTransactionsSafely` | Scenario D: Customer views payment transactions with provider secrets redacted | PASS |
| `scenarioE_viewRefundHistory` | Scenario E: Customer views authoritative refund records with clear status distinction | PASS |
| `scenarioF_crossTenantAttackPrevention` | Scenario F: Cross-tenant IDOR attack rejected across invoices, transactions, and PDFs | PASS |
| `scenarioG_historicalPriceIntegrity` | Scenario G: Administrative plan price increases do not alter finalized historical invoices | PASS |
| `scenarioH_largeHistoryPaginationAndFiltering` | Scenario H: Large transaction history supports bounded pagination and filtering | PASS |
| `authoritativeBillingOverviewCalculations` | Additional Validation: Server-authoritative billing overview balances and credits | PASS |

---

## Regression Test Suite: Modules 46 and 47

```bash
./mvnw.cmd test "-Dtest=CustomerSubscriptionManagementAndLifecycleSecurityTest,UnifiedCheckoutAndPlanSelectionSecurityTest"
```

### Execution Output Log

```text
[INFO] Running Module 47: Customer Subscription Management & Lifecycle Security Tests
17:57:58.475 [main] INFO com.hyrrapp.modules.billing.service.impl.SubscriptionPlanChangeServiceImpl -- Idempotent plan change hit for key idemp-duplicate-test. Returning existing operation op-existing-123
17:57:58.636 [main] INFO com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleManagerImpl -- Cancellation reversed for subscription 5001. Resumed as ACTIVE with auto-renew.
17:57:58.691 [main] INFO com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleManagerImpl -- Cancellation reversed for subscription 5001. Resumed as ACTIVE with auto-renew.
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.318 s -- in Module 47: Customer Subscription Management & Lifecycle Security Tests
[INFO] Running com.hyrrapp.modules.billing.UnifiedCheckoutAndPlanSelectionSecurityTest
[INFO] Running Scenario F: Cross-Tenant Isolation & Account Ownership
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.078 s -- in Scenario F: Cross-Tenant Isolation & Account Ownership
[INFO] Running Scenario E: Unknown Payment Outcome & Safe Recovery
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.017 s -- in Scenario E: Unknown Payment Outcome & Safe Recovery
[INFO] Running Scenario H: Interrupted Checkout Recovery
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in Scenario H: Interrupted Checkout Recovery
[INFO] Running Scenario B: Price Tampering Defense
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.183 s -- in Scenario B: Price Tampering Defense
[INFO] Running Scenario D: Payment Remains Pending State Machine Protection
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in Scenario D: Payment Remains Pending State Machine Protection
[INFO] Running Scenario A: Complete End-to-End Successful Checkout Journey
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.037 s -- in Scenario A: Complete End-to-End Successful Checkout Journey
[INFO] Running Scenario C: Duplicate Checkout Submission & Idempotency
17:58:00.155 [main] INFO com.hyrrapp.modules.billing.checkout.CheckoutOrchestrationServiceImpl -- Idempotent checkout hit: returning existing session chk_existing_idemp_777
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in Scenario C: Duplicate Checkout Submission & Idempotency
[INFO] Running Scenario G: Coupon Validation & Preview Recalculation
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.018 s -- in Scenario G: Coupon Validation & Preview Recalculation
[INFO] Tests run: 0, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.428 s -- in com.hyrrapp.modules.billing.UnifiedCheckoutAndPlanSelectionSecurityTest
[INFO] 
[INFO] Results:
[INFO] Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
