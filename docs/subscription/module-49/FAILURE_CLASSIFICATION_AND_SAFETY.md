# Module 49: Payment Failure Classification & Safety Rules

## 1. Failure Classification Engine

Raw gateway errors, HTTP status codes, and provider error codes are normalized by `PaymentFailureClassifier` into safe, client-facing failure categories (`PaymentFailureCategory`):

| Failure Category | Customer-Facing Explanation | Retryable Automatically? | Action Required |
|---|---|---|---|
| `CONFIRMED_PAYMENT_DECLINED` | Card declined by issuing bank | Yes | Customer retry or method update |
| `INSUFFICIENT_FUNDS` | Insufficient funds in account | Yes | Fund account & retry |
| `PAYMENT_METHOD_EXPIRED` | Card expired | No | Update card details |
| `PAYMENT_METHOD_REVOKED` | Auto-debit mandate revoked | No | Authorize new mandate |
| `CUSTOMER_ACTION_REQUIRED` | Strong Customer Authentication (SCA) / OTP required | No | Complete 3DS authentication |
| `PROVIDER_TEMPORARY_FAILURE` | Provider temporary outage | Yes | Automatic exponential backoff retry |
| `PROVIDER_RATE_LIMITED` | Gateway rate limit encountered | Yes | Automated backoff retry |
| `UNKNOWN_PAYMENT_OUTCOME` | Network timeout during charge | No | Status reconciliation check |
| `PAYMENT_VERIFICATION_FAILED` | Cryptographic signature mismatch | No | Administrative investigation |
| `PERMANENTLY_UNRECOVERABLE` | Card blocked, stolen, or restricted | No | Provide new payment method |

---

## 2. Sensitive Data Redaction & Security Invariants

In accordance with Module 44 and Module 45 standards:
1. **Zero Secret Disclosure:** Raw provider payloads, private API keys, webhook signing secrets, and credit card numbers/CVVs are strictly excluded from client DTOs and customer APIs.
2. **PCI-DSS Compliance:** The client never accepts or transmits raw 16-digit Primary Account Numbers (PAN) or 3-digit CVVs. Only tokenized references (`tok_...`, `man_...`) are accepted.
3. **No Financial Spoofing:** Clients cannot specify amounts, currency, attempt counters, or subscription status. All parameters are derived from server-side immutable database records.
4. **Tenant Isolation (IDOR Defense):** Both individual candidate accounts and multi-tenant company accounts are validated through `BillingOwnershipGuard`. Any attempt by User B to view or retry User A's case throws a `SecurityException` and logs an alert.
