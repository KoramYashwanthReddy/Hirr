# Module 31: Compensation Policy & Execution

## 1. The Legal & Domain Invariant
In enterprise recruitment platforms, actions such as offering employment, receiving a signed acceptance, or confirming an employee's hire are legally binding commitments. Unlike distributed systems in e-commerce or financial trading where a saga can roll back an order or debit, **recruitment state changes frequently cannot be rolled back automatically**.

Module 31 implements `RecruitmentCompensationGuard` to enforce domain-level authorization before any compensation action is attempted.

---

## 2. Compensation Eligibility Matrix

| Action / Entity | Attempted Operation | Eligibility Level | Policy Enforcement |
| :--- | :--- | :--- | :--- |
| **Accepted Offer (`JobOffer`)** | Rollback acceptance to `DELIVERED` or `DRAFT` | `REQUIRES_MANUAL_INTERVENTION` | **Blocked:** Throws `IllegalStateException`. System instructs operator that legal HR intervention is mandatory. |
| **Confirmed Hire (`FinalHiringConfirmation`)** | Revert confirmed hire to `OFFER_ACCEPTED` | `FORBIDDEN_POLICY` | **Strictly Forbidden:** Automated rollback is permanently blocked. Termination or rescission requires formal compliance workflows. |
| **Cancelled Interview (`Interview`)** | Cancel external calendar invitations | `AUTHORIZED` | **Permitted:** Automatically updates `ExternalCalendarEvent` to `CANCELLED` and marks sync pending. |
| **Draft Offer (`JobOffer`)** | Retract offer before delivery | `AUTHORIZED` | **Permitted:** Updates status to `RETRACTED` and logs audit entry. |
| **Delivered Offer (`JobOffer`)** | Retract offer before candidate accepts | `AUTHORIZED` | **Permitted:** Allowed prior to candidate acceptance signature. |

---

## 3. Code Implementation: `RecruitmentCompensationGuard`

Located in `com.hyrrapp.modules.recruitment.consistency.service`:

```java
@Component
public class RecruitmentCompensationGuard {

    public CompensationEligibility evaluateOfferCompensation(JobOffer offer) {
        if (offer == null) {
            return CompensationEligibility.REQUIRES_MANUAL_INTERVENTION;
        }
        if (OfferDeliveryStatus.ACCEPTED.name().equalsIgnoreCase(offer.getStatus())) {
            // Cannot automatically un-accept a signed offer
            return CompensationEligibility.REQUIRES_MANUAL_INTERVENTION;
        }
        return CompensationEligibility.AUTHORIZED;
    }

    public CompensationEligibility evaluateHiringConfirmationCompensation(FinalHiringConfirmation confirmation) {
        if (confirmation == null) {
            return CompensationEligibility.REQUIRES_MANUAL_INTERVENTION;
        }
        // Legally binding: automated reversal is forbidden
        return CompensationEligibility.FORBIDDEN_POLICY;
    }

    public CompensationEligibility evaluateInterviewCompensation(Interview interview) {
        if (interview == null) {
            return CompensationEligibility.REQUIRES_MANUAL_INTERVENTION;
        }
        return CompensationEligibility.AUTHORIZED;
    }
}
```

---

## 4. Execution of Authorized Compensation
When an interview is cancelled:
1. Recruiter triggers cancellation via `RecruitmentConsistencyOperationsController.compensateInterview(interviewId, reason)`.
2. `RecruitmentCompensationGuard` verifies eligibility is `AUTHORIZED`.
3. `Interview` entity status is set to `CANCELLED`.
4. Any associated `ExternalCalendarEvent` is updated:
   - `syncStatus = SyncStatus.PENDING`
   - `eventType = CalendarEventType.INTERVIEW_CANCELLED`
   - `lastSyncAttemptAt = LocalDateTime.now()`
5. A `recruitment_reconciliation_logs` record is written with `status = RESOLVED` and `remediation_action = 'CANCELLED_INTERVIEW_AND_SYNC_EVENT'`.

