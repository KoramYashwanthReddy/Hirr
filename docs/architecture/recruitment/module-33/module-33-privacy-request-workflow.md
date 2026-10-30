# Module 33 — Privacy Request Workflow

## 1. Overview
Module 33 implements a state-machine driven Candidate Privacy Request Engine complying with GDPR Chapter III (Rights of the Data Subject) and CCPA/CPRA Consumer Rights requests (DSAR).

---

## 2. Request Lifecycle & State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING: Candidate Submits Request
    PENDING --> PROCESSING: Worker Picks Up
    PENDING --> UNDER_REVIEW: Active Legal Hold Detected
    UNDER_REVIEW --> PENDING: Legal Hold Released
    UNDER_REVIEW --> REJECTED: Erasure Rejected (Preservation Order)
    PROCESSING --> COMPLETED: Export Generated / Anonymization Complete
    COMPLETED --> [*]
    REJECTED --> [*]
```

---

## 3. Request Types (`PrivacyRequestType`)

1. `EXPORT` (GDPR Art. 15 Right of Access):
   - Automatically processes candidate personal dossier.
   - Generates temporary secure download URL (`/api/candidate/privacy/export?ref=...`).
   - Sets 7-day expiration timestamp (`export_expires_at = now() + 7 days`).
2. `DELETION` (GDPR Art. 17 Right to Erasure / "Right to be Forgotten"):
   - Inspects active legal holds on candidate and applications.
   - If clear, executes referential-safe pseudonymization across application snapshots.
3. `CORRECTION` (GDPR Art. 16 Right to Rectification):
   - Initiates candidate data update workflow.
4. `RESTRICTION_OF_PROCESSING` (GDPR Art. 18):
   - Temporarily restricts processing and notification triggers for the candidate profile.

---

## 4. Endpoints & Candidate Experience

- `POST /api/candidate/privacy/requests`: Candidate initiates request with type.
- `GET /api/candidate/privacy/requests`: Candidate tracks real-time fulfillment status.
- `GET /api/candidate/privacy/export`: Candidate downloads comprehensive JSON SAR export dossier.

