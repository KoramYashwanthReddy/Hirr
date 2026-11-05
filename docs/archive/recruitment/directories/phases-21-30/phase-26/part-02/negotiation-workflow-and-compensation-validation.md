# Module 26 — Negotiation Workflow and Compensation Validation

## 1. Negotiation Architecture

Recruitment is inherently bilateral. Candidates who receive formal offers may seek adjustments to base salary, variable comp, sign-on bonus, or start date. Module 26 provides a formal negotiation channel that replaces unrecorded backchannel discussions with an auditable, rule-validated negotiation lifecycle.

```
Candidate receives offer (EXTENDED)
         |
Candidate reviews offer & terms
         |
Candidate submits Counterproposal (round N+1)
  * Validates proposed base salary > 0
  * Executes CompensationRulesEngine.validateCompensation
  * Updates Offer status -> NEGOTIATION_IN_PROGRESS
  * Emits notification to Hiring Team
         |
Employer / Recruiter reviews Counterproposal
         |
  +------+--------------------+--------------------+
  |                           |                    |
ACCEPT                      REJECT               COUNTER
  |                           |                    |
  * Optional supersession     * Restores EXTENDED  * Supersedes offer
  * Restores EXTENDED status    status if not      * Emits notification
  * Emits notification          expired              to Candidate
                              * Emits notification
```

---

## 2. Multi-Round Negotiation Management

1. **Round Numbering**:
   * Rounds are strictly sequential starting at 1 (`roundNumber = existingCount + 1`).
2. **Proposal Audit Entity**:
   * `OfferNegotiation` records all proposed values, notes, reviewer user ID, review timestamp, and final status (`PENDING_REVIEW`, `ACCEPTED`, `REJECTED`, `COUNTERED`, `REVISED`).
3. **Offer Status Synchronization**:
   * Submitting a counterproposal moves the parent offer from `EXTENDED` to `NEGOTIATION_IN_PROGRESS`.
   * An offer under negotiation cannot be accepted with old terms until the negotiation round is formally resolved.
   * If rejected, the offer reverts to `EXTENDED` so the candidate can decide whether to accept the original terms before expiration.
   * If accepted, the employer can supersede the offer with revised terms or update the offer parameters directly.

