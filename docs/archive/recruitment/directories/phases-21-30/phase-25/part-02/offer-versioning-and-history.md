# Module 25: Offer Versioning & History

## 1. Offer Supersession & Version Lineage

In competitive recruitment, candidate negotiations frequently result in revised compensation, adjusted start dates, or increased sign-on incentives. HirrApp never deletes or mutates historically approved or rejected offers in-place; instead, it utilizes an immutable supersession model.

```
+--------------------------------------------------------------------------+
|                       Offer Lineage & Version Chain                      |
|                                                                          |
|  [Offer v1: Id=10]               [Offer v2: Id=15]                       |
|  Status: SUPERSEDED      ----->  Status: SUPERSEDED      ----->  [Offer v3: Id=22]
|  is_superseded: TRUE             is_superseded: TRUE             Status: APPROVED
|  superseded_by_id: 15            superseded_by_id: 22            is_superseded: FALSE
|  superseded_offer_id: null       superseded_offer_id: 10         superseded_by_id: null
|                                                                  superseded_offer_id: 15
+--------------------------------------------------------------------------+
```

### 1.1 Lineage Pointers:
- `isSuperseded`: Set to `true` on the prior offer when superseded.
- `supersededById`: Forward pointer to the newly created replacing offer.
- `supersededOfferId`: Backward pointer referencing the immediate parent offer.
- Only exactly **one** offer per `JobApplication` may have `isSuperseded = false` at any given time.
- Queries for the candidate's active offer always filter by `isSuperseded = false`:
  ```sql
  SELECT * FROM job_offers 
  WHERE application_id = ? AND is_superseded = FALSE 
  ORDER BY created_at DESC LIMIT 1;
  ```

---

## 2. Comprehensive Action Ledger (`job_offer_actions`)

Every state mutation, approval, exception request, rejection, or document generation generates an append-only row in `job_offer_actions`:

| Field | Description | Example |
| :--- | :--- | :--- |
| `id` | BigSerial primary key | `1001` |
| `offer_id` | Foreign key referencing `job_offers(id)` | `10` |
| `action_type` | `JobOfferActionType` enum | `SUPERSEDED` |
| `actor_id` | Foreign key referencing `users(id)` | `42` |
| `actor_name` | Snapshot of actor's full name | `"Sarah Recruiter"` |
| `actor_email` | Snapshot of actor's email | `"sarah@acme.com"` |
| `actor_role` | Role held at action time | `"COMPANY_ADMIN"` |
| `previous_status` | Status before this mutation | `"RETURNED_FOR_REVISION"` |
| `new_status` | Status following mutation | `"SUPERSEDED"` |
| `notes` | Human-readable explanation / diff | `"Superseded by offer ID 15 with increased bonus"` |
| `created_at` | High-precision audit timestamp | `2026-10-29 05:45:00` |

### 2.1 Action History Endpoint (`GET /api/v1/recruitment/offers/{id}/history`)
Allows recruiters and auditors to view the complete chronological journey of an offer package from initial inception to final candidate delivery.

