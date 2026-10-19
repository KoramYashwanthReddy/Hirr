# API SPECIFICATION & ERROR SEMANTICS

---

## 1. Idempotency Header & Request Protocol

Clients sending mutating financial requests (checkout, payment order creation, refunds, credit adjustments) may supply the standard HTTP header:

```http
Idempotency-Key: <unique-uuid-or-client-token>
```

Alternatively, DTOs accept an optional `idempotencyKey` field in the JSON request body.

### Header / Parameter Rules
- **Length**: 1 to 128 characters.
- **Allowed Characters**: `a-z`, `A-Z`, `0-9`, `_`, `.`, `:`, `-`.
- **Scope**: Computed automatically from authenticated `SecurityContext` (e.g. `ACCOUNT:{id}`).

---

## 2. Super Admin Operational API

Base URL: `/api/super-admin/billing/idempotency`  
Authorization: Requires `ROLE_SUPER_ADMIN`.

### Endpoints

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/records` | Paginated search of idempotency records with optional `status`, `operationType`, and `search` query parameters. |
| `GET` | `/records/{id}` | Detailed inspection of a specific record including serialized response, retry count, and error category. |
| `GET` | `/stats` | Live summary metrics (total count, in-progress count, unknown count, conflicts, duplicates). |
| `POST` | `/records/{id}/reconcile` | Authorized manual resolution (`ALLOW_RETRY`, `RESOLVE_SUCCESS`, `TERMINATE_FAILURE`). |

### Example Reconciliation Request

```json
{
  "action": "ALLOW_RETRY",
  "notes": "Payment gateway verified charge was aborted. Permitting safe client re-attempt."
}
```

---

## 3. Error Response Codes & Semantics

| Scenario | HTTP Status | Exception | Message |
| :--- | :--- | :--- | :--- |
| **Invalid Key** | `400 Bad Request` | `IdempotencyValidationException` | Key is blank, exceeds 128 chars, or contains forbidden characters. |
| **Same Key, Altered Payload** | `409 Conflict` | `IdempotencyConflictException` | Payload fingerprint mismatch detected for this key. |
| **Same Key, In Progress** | `409 Conflict` | `IdempotencyInProgressException` | Previous operation is currently processing. Client should wait. |
| **Ambiguous Gateway Timeout** | `409 Conflict` | `IdempotencyReconciliationRequiredException` | Outcome unknown. Manual or gateway reconciliation required before retry. |
| **Same Key, Success** | `200 OK` / Original | *(None)* | Replays previously cached response without re-executing action. |
