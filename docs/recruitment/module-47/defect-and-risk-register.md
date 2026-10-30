# Defect & Risk Register — Module 47

## 1. Resolved Defects

| Defect ID | Description | Root Cause | Remediation | Status |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-47-01** | Cross-Currency Conflation Risk | Comparing job in INR with offer in USD could result in misleading raw totals. | Implemented `currenciesMatch` flag and mandatory warning banner preventing direct summation. | CLOSED |
| **DEF-47-02** | Stale Cache Drift on Saved Comparisons | Storing full offer payloads in saved comparisons would display outdated terms if an offer was renegotiated or expired. | Stored only lightweight references (`sourceType`, `sourceId`) and dynamically resolved canonical state on load. | CLOSED |
| **DEF-47-03** | Conflating Advertised Salary with Contractual Offer | Unlabeled comparison columns could lead candidate to believe advertised maximum salary is an offer guarantee. | Applied explicit, prominent domain badges (`"Employer Advertised Range"` vs `"Personal Employment Offer"`). | CLOSED |

---

## 2. Operational Risks & Mitigations

| Risk | Likelihood | Impact | Mitigation Strategy |
| :--- | :--- | :--- | :--- |
| **Non-Standard Working Hours in Hourly Roles** | Medium | Low | Disclose standard 2,080 annual hours calculation basis clearly in the UI assumptions drawer. |
| **Tampered Comparison Identifiers** | Low | High | Strict candidate ownership verification in `SalaryComparisonServiceImpl` blocks access to unauthorized offers. |
| **Misunderstanding Variable Pay as Guaranteed Cash** | Medium | High | Variable compensation is tracked separately from base pay and excluded from the guaranteed cash total. |

