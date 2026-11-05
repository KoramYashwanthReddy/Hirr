# HUSP Module 70 — Security and Tenant Isolation Review

## 1. Security Architecture & Threat Matrix

Candidate search comparison involves processing sensitive professional records and job requisitions across multiple individuals in a single request. Strict fail-fast access controls are implemented.

| Threat ID | Threat Vector | Mitigation Strategy in Module 70 | Status |
|:---|:---|:---|:---:|
| **TH-01** | Cross-tenant candidate exposure via multi-ID array | Loop validates `cand.getCompanyId().equals(callerCompanyId)` for every ID in cohort. Immediate `SecurityException` (`403 Forbidden`) on mismatch. | **PASS** |
| **TH-02** | Cross-tenant job requisition leakage | Job requisition tenant ownership verified: `job.getCompanyId().equals(callerCompanyId)` before evaluation. | **PASS** |
| **TH-03** | Unauthorized role access (Job Seeker peering into cohort evaluations) | REST endpoints restricted strictly to `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, and `ROLE_COMPANY_ADMIN`. | **PASS** |
| **TH-04** | Candidate enumeration & DoS via unbounded arrays | Hard enforcement of cohort bounds: $2 \le K \le 10$. Requests outside bounds fail with `IllegalArgumentException` (`400 Bad Request`). | **PASS** |
| **TH-05** | Unauthorized access to saved comparisons | PostgreSQL queries explicitly filter `tenantId` and `ownerUserId`. Deletion checks ownership. | **PASS** |
| **TH-06** | Unauthorized bulk data exfiltration via CSV export | CSV export executes identical authorization pipeline; export permissions verified. | **PASS** |
| **TH-07** | Sensitive demographic characteristic bias | Absolute exclusion of protected demographic attributes (race, age, religion, gender, marital status, health). | **PASS** |

---

## 2. Re-Validation of Saved Snapshots

When an authorized user reopens a saved comparison snapshot:
1. The snapshot record in `search_saved_candidate_comparisons` contains only candidate ID references.
2. The service fetches fresh live candidate projections from PostgreSQL.
3. If a candidate was deleted, made private, or transferred to another tenant since the snapshot was saved, the authorization loop triggers immediately, preventing stale or unauthorized data exposure.

