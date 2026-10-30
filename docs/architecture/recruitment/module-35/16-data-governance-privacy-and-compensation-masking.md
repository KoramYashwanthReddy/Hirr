# Data Governance, Privacy, and Compensation Masking

## 1. Compliance and Privacy Framework

Module 35 conforms to Module 33 Data Governance, GDPR, CCPA, and Equal Pay transparency laws:

1. **Role-Based Compensation Masking**:
   - Offer analytics contain highly sensitive base salary and variable compensation figures.
   - Non-administrative recruiters can view offer volumes and acceptance rates, but compensation fields (`averageAnnualSalary`, `medianAnnualSalary`) are nullified.
   - Only `COMPANY_OWNER`, `COMPANY_ADMIN`, or platform `SUPER_ADMIN` receive unmasked salary statistics.
2. **Aggregated PII Protection**:
   - Analytics responses return statistical aggregations rather than individual candidate PII.
   - Candidate activity is rolled up into distinct counts without exposing personal identifiers in reporting payloads.
3. **Legal Hold and Retention Alignment**:
   - Materialized metrics respect Module 33 legal hold tags and GDPR right-to-erasure workflows.

