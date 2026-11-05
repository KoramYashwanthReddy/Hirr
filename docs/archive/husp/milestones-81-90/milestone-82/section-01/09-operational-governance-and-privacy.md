# HUSP Module 82: Operational Governance and Privacy Safeguards

## 1. Access Control & Authorization

Search quality monitoring and evaluation capabilities are strictly access-controlled:
* **Viewing Overview, Relevance, and Experience Telemetry**: Requires `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN`, or `RECRUITER` roles.
* **Triggering Continuous Evaluations**: Restricted to `SUPER_ADMIN` and `ADMIN` operators via `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")`.
* **Managing Regression Alerts**: Restricted to Platform Governance Administrators.

## 2. Privacy & PII Protection

1. **Synthetic Evaluation Ground Truth**: Benchmark evaluation sets use synthetic, anonymized candidate and job descriptors. Candidate resumes, personal contact info, and private applicant tracking notes are **never** committed to versioned evaluation datasets.
2. **Aggregated Behavioral Signals**: Interaction telemetry (refinements, open rates, filter changes) is processed in aggregate without exposing individual recruiter search queries or candidate shortlists.
3. **Cross-Tenant Boundary Integrity**: Multi-tenant partitioning guarantees that one enterprise tenant cannot view another tenant's query frequencies, zero-result patterns, or search interaction behaviors.

