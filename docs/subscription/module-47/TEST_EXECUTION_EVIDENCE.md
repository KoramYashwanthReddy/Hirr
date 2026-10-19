# HirrApp Module 47: Test Execution Evidence

## Test Command 1: Module 47 Primary Test Suite

```bash
./mvnw.cmd test -Dtest=CustomerSubscriptionManagementAndLifecycleSecurityTest
```

### Execution Log Output

```text
[INFO] Scanning for projects...
[INFO] ------------------------< com.hyrrapp:hyrrapp >-------------------------
[INFO] Building  0.0.1-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Running Module 47: Customer Subscription Management & Lifecycle Security Tests
17:42:27.860 [main] INFO com.hyrrapp.modules.billing.service.impl.SubscriptionPlanChangeServiceImpl -- Idempotent plan change hit for key idemp-duplicate-test. Returning existing operation op-existing-123
17:42:27.925 [main] INFO com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleManagerImpl -- Cancellation reversed for subscription 5001. Resumed as ACTIVE with auto-renew.
17:42:27.990 [main] INFO com.hyrrapp.modules.billing.lifecycle.SubscriptionLifecycleManagerImpl -- Cancellation reversed for subscription 5001. Resumed as ACTIVE with auto-renew.
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.706 s -- in Module 47: Customer Subscription Management & Lifecycle Security Tests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  29.014 s
[INFO] Finished at: 2026-10-18T17:42:28+05:30
```

### Verified Test Cases

| Test Case | Scenario / Domain | Result |
|:---|:---|:---|
| `scenarioA_viewActiveSubscription` | Scenario A: Customer views their active subscription with authoritative details | PASS |
| `scenarioA_companyOwnerViewsCompanySubscription` | Multi-Tenant: Company owner views authorized company subscription | PASS |
| `scenarioB_upgradeSubscription` | Scenario B: Server-authoritative plan upgrade preview and confirmation | PASS |
| `scenarioC_downgradeSubscription` | Scenario C: Server-authoritative plan downgrade preview and scheduled confirmation | PASS |
| `scenarioD_cancelAtPeriodEnd` | Scenario D: Period-end cancellation with policy preview and confirmation | PASS |
| `scenarioE_reverseCancellation` | Scenario E: Immediate cancellation reversal and auto-renew restoration | PASS |
| `scenarioF_recoverPastDueSubscription` | Scenario F: Payment recovery inspection and retry action execution | PASS |
| `scenarioG_crossTenantAttackPrevention` | Scenario G: Cross-tenant attack prevention and IDOR defense | PASS |
| `scenarioH_concurrencyAndIdempotencyDefense` | Scenario H: Idempotent plan change requests and duplicate prevention | PASS |
| `eligiblePlansDiscovery` | Eligible alternative plans discovery and audience filtering | PASS |
| `resumeSubscriptionLifecycleValidation` | State-based resumption validation across CANCEL_SCHEDULED, PAST_DUE, and EXPIRED | PASS |

---

## Test Command 2: Module 46 Checkout Regression Test Suite

```bash
./mvnw.cmd test -Dtest=UnifiedCheckoutAndPlanSelectionSecurityTest
```

### Execution Log Output

```text
[INFO] Running com.hyrrapp.modules.billing.UnifiedCheckoutAndPlanSelectionSecurityTest
[INFO] Running Scenario F: Cross-Tenant Isolation & Account Ownership
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.333 s -- in Scenario F: Cross-Tenant Isolation & Account Ownership
[INFO] Running Scenario E: Unknown Payment Outcome & Safe Recovery
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.032 s -- in Scenario E: Unknown Payment Outcome & Safe Recovery
[INFO] Running Scenario H: Interrupted Checkout Recovery
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in Scenario H: Interrupted Checkout Recovery
[INFO] Running Scenario B: Price Tampering Defense
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.188 s -- in Scenario B: Price Tampering Defense
[INFO] Running Scenario D: Payment Remains Pending State Machine Protection
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in Scenario D: Payment Remains Pending State Machine Protection
[INFO] Running Scenario A: Complete End-to-End Successful Checkout Journey
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.118 s -- in Scenario A: Complete End-to-End Successful Checkout Journey
[INFO] Running Scenario C: Duplicate Checkout Submission & Idempotency
17:43:06.766 [main] INFO com.hyrrapp.modules.billing.checkout.CheckoutOrchestrationServiceImpl -- Idempotent checkout hit: returning existing session chk_existing_idemp_777
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in Scenario C: Duplicate Checkout Submission & Idempotency
[INFO] Running Scenario G: Coupon Validation & Preview Recalculation
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.025 s -- in Scenario G: Coupon Validation & Preview Recalculation
[INFO] Tests run: 0, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.881 s -- in com.hyrrapp.modules.billing.UnifiedCheckoutAndPlanSelectionSecurityTest
[INFO] Results:
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
