# HirrApp Module 55 — Exception Queue & Remediation Engine

---

## 1. Exception Queue Lifecycle

The Exception Queue transitions discrepancies through an auditable, deterministic lifecycle:

```
    [DETECTED]
        |
        v
    [TRIAGED] ---------> [SUPPRESSED] (Temporary expiry with justification)
        |                     |
        v                     v (Expiry or Manual Lift)
  [IN_PROGRESS] <-------------+
        |
        +-----------------------------------+
        |                                   |
        v (Auto-Repair Eligible)            v (High-Risk / Dual-Approval Required)
  [AUTO_REPAIR_ELIGIBLE]              [AWAITING_APPROVAL]
        |                                   | (Independent Approval by distinct actor)
        |                                   v
        +-----------------------------> [REPAIRING]
                                            |
                         +------------------+------------------+
                         |                                     |
                         v                                     v
                    [RESOLVED]                           [REPAIR_PENDING]
                         |                                     | (Manual escalation)
                         v                                     v
              [CLOSED / ARCHIVED]                 [MANUAL_REVIEW_REQUIRED]
```

---

## 2. Deterministic Fingerprinting & Deduplication

### Fingerprint Formulation
Each discrepancy is assigned a deterministic fingerprint string generated from its fundamental identity:
`FP-{CATEGORY}-{ENTITY_TYPE}-{ENTITY_ID}-{RULE}`

### Deduplication Logic
When a reconciliation scan detects a discrepancy:
1. The engine queries `billing_reconciliation_discrepancies` for an active exception with that exact fingerprint (`status NOT IN ('RESOLVED', 'FALSE_POSITIVE', 'IGNORED_WITH_APPROVAL')`).
2. **If found**:
   - `occurrence_count` is incremented (`occurrenceCount + 1`).
   - `last_seen_at` is updated to the current timestamp.
   - `evidence_details_json` is refreshed with latest snapshot data.
   - SLA breach state is dynamically re-evaluated against the original `sla_target_at`.
   - **No duplicate alert or database row is created**.
3. **If not found**:
   - A new discrepancy is persisted with `occurrence_count = 1`, `first_seen_at = now()`, and `sla_target_at = now() + SLA_WINDOW`.

---

## 3. Investigation Notes Thread

Operators can append timestamped investigation notes to any discrepancy. These are stored in `investigation_notes_json` as a chronological JSON array:

```json
[
  {
    "id": "e2c39178-0129-4d6b-9c6f-a9cb9911e0aa",
    "timestamp": "2026-10-18T10:15:30",
    "author": "operator1@hyrrapp.internal",
    "note": "Initial investigation: checked provider gateway logs for TXN-101. Gateway shows 1200 INR settlement."
  },
  {
    "id": "78ff011b-9311-4ca3-b671-dc0082721019",
    "timestamp": "2026-10-18T11:30:00",
    "author": "lead.auditor@hyrrapp.internal",
    "note": "Verified with finance ledger. Prepared remediation preview for dual approval."
  }
]
```

---

## 4. Separation of Duties Enforcement

To comply with enterprise financial audit controls (SOC 1 / SOC 2 / ISO 27001):
- When an operator is assigned to an exception (`assignedTo = 'operator1@hyrrapp.internal'`), they **cannot approve their own remediation**.
- Attempting to approve one's own remediation triggers a hard server-side `SecurityException`:
  `Separation of duties violation: Assigned operator cannot approve their own remediation.`
- A distinct Super Admin or auditor must review the dry-run preview and issue the approval:
  `repairService.approveRemediation(discrepancy, "lead.auditor@hyrrapp.internal", "Approved after cross-checking bank statement.");`

---

## 5. Safe Remediation Engine

### Dry-Run Simulation (Zero Mutation)
Before any remediation is executed, the operator can request a dry run:
- Computes before and after states.
- Outlines the precise SQL and aggregate adjustments that will occur.
- Categorizes financial risk (HIGH / LOW).
- **Does not mutate database records or invoke external gateways**.

### Authoritative Domain Execution
Once approved:
1. **Invoice Balance Mismatch**: Recomputes itemized line items, corrects snapshot totals, and realigns customer accounts.
2. **Stale Paid Subscription**: Restores subscription to `ACTIVE`, aligns period dates, and provisions entitlements.
3. **Overdue Cancel Scheduled**: Safely executes lifecycle cancellation and revokes access.
4. **Duplicate Renewals**: Cancels redundant scheduled renewal occurrences while keeping the authoritative renewal pipeline intact.
