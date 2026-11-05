# Module 57 — Relevance Configuration Governance

## 1. Principles of Relevance Governance
Relevance scoring directly controls recruiter discovery and applicant job matching. In accordance with Module 57 Section 3 Rules 8 & 18:
- **No AI Ranking**: Automated AI-based ranking or unsupervised weight drift is strictly prohibited.
- **Evaluation Evidence Required**: No relevance weight may be modified in production without prior evaluation against the deterministic relevance benchmark suite from Module 31 / 47.

---

## 2. Benchmark Verification Protocol
Before any proposed weight change is approved for activation:
1. **Benchmark Execution**:
   The proposed weights are evaluated against the synthetic test dataset using `SearchRelevanceBenchmarkSuite`:
   - Target $\text{NDCG}@10 \ge 0.75$.
   - Target $\text{Precision}@10 \ge 0.80$.
   - Target $\text{MRR} \ge 0.85$.
2. **Regression Check**:
   Must demonstrate non-regression across all 4 domain ranking strategies (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`).
3. **Audit Trail Reference**:
   The benchmark run identifier must be cited in the `changeReason` field of `UpdateSearchConfigRequest`.

