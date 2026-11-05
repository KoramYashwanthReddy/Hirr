# Module 67: Certification Matching and Expiration Verification

## 1. Professional Certification Evaluation

In specialized technical and compliance domains, professional certifications validate candidate competence. Module 67 evaluates certifications against requisition criteria using server-side validation.

---

## 2. Temporal Expiration Verification

Certifications are not valid indefinitely. The engine verifies the expiration date of candidate credentials against the evaluation reference date:

1. **Explicit Expiration Date**:
   $$\text{isExpired} = (\text{expirationDate} \ne \text{null}) \land (\text{expirationDate} < \text{referenceDate})$$
2. **Month/Year Expiration**:
   $$\text{isExpired} = (\text{expirationYear} < \text{currentYear}) \lor (\text{expirationYear} == \text{currentYear} \land \text{expirationMonth} < \text{currentMonth})$$

If a required certification has expired, its status is marked `EXPIRED`, and the candidate is flagged as `INELIGIBLE`.

---

## 3. Credential Verification Statuses

| Status | Verification Condition | Candidate Fit Impact |
| :--- | :--- | :--- |
| **`VERIFIED_MATCH`** | Active, unexpired certification with verified credential status | Satisfies mandatory requirement |
| **`MATCH_UNVERIFIED`** | Candidate lists certification, but credential is unverified where required | Yields `POTENTIALLY_ELIGIBLE` (manual review) |
| **`EXPIRED`** | Expiration date is in the past | Fails mandatory requirement (`INELIGIBLE`) |
| **`MISSING`** | Candidate profile does not list required certification | Fails mandatory requirement (`INELIGIBLE`) |
| **`NOT_REQUIRED`** | Optional/preferred certification not held by candidate | Does not penalize eligibility |
| **`NOT_EVALUATED`** | Job specifies no certification requirements | Neutral |

