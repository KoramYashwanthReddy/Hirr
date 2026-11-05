# RETRY AND IDEMPOTENCY GOVERNANCE POLICY
## Safe, Bounded Retries with Idempotency Protection & Thundering-Herd Prevention

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  

---

## 1. Retry Principles & Invariants

Retrying network calls can rapidly turn a minor transient glitch into a severe outage if misapplied. HirrApp enforces five non-negotiable retry rules:
1. **Never Retry Non-Idempotent Mutations Blindly:** HTTP `POST` and `PATCH` requests that create side effects (e.g. charging a card, submitting a job application, creating an interview) are NEVER retried unless the request carries a unique `Idempotency-Key` header.
2. **Never Retry Permanent Client Errors (4xx):** HTTP 400, 401, 403, 404, and 422 errors represent domain rejections or client malformations; retrying them is futile and wastes system resources.
3. **Only Transient Failures Are Retryable:** HTTP 502 (Bad Gateway), 503 (Service Unavailable), 504 (Gateway Timeout), and network `SocketTimeoutException`/`IOException` are eligible.
4. **Exponential Backoff with Full Jitter:** Backoff duration is randomized (`random(0, min(maxBackoff, initialBackoff * 2^attempt))`) to break phase lock among concurrent clients.
5. **No Layered Retry Multiplication:** Retries are owned exclusively at the outbound client layer. Gateways, proxies, and intermediate hops must not stack independent retry loops.

---

## 2. Idempotency Evaluation Matrix

| Operation Type | HTTP Method | Default Retryable? | Idempotency Key Required? | Side-Effect Hazard |
|---|---|---|---|---|
| **Read Operations** | `GET`, `HEAD`, `OPTIONS` | **YES** | NO | None (Safe & Idempotent) |
| **Full Replacement** | `PUT` | **YES** | NO | Idempotent by definition |
| **Deletion** | `DELETE` | **YES** | NO | Idempotent by definition |
| **Application Submission** | `POST /api/v1/applications` | **NO** | **YES** | Duplicate application submission |
| **Job Posting Creation** | `POST /api/v1/jobs` | **NO** | **YES** | Duplicate billing / duplicate job posting |
| **Subscription Payment** | `POST /api/v1/billing/charge` | **NO** | **YES** | Double charging credit card |
| **Interview Scheduling** | `POST /api/v1/interviews` | **NO** | **YES** | Double booking calendar slot |
| **Profile Partial Update** | `PATCH /api/v1/users/{id}` | **NO** | **YES** | Increment/decrement side effects |

---

## 3. Backoff Math & Jitter Specification

The jitter algorithm follows the AWS "Full Jitter" model:

$$	ext{sleep} = 	ext{random}(0, \min(T_{	ext{max}}, T_{	ext{initial}} 	imes 2^{	ext{attempt}}))$$

For defaults ($T_{	ext{initial}} = 100	ext{ms}, T_{	ext{max}} = 1000	ext{ms}$):
- Attempt 1: random between $0$ and $200	ext{ms}$
- Attempt 2: random between $0$ and $400	ext{ms}$
- Attempt 3: random between $0$ and $800	ext{ms}$

This ensures even load dispersion across failing downstreams.
