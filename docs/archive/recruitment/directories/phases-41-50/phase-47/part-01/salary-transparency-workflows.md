# Salary Transparency Workflows

## 1. Candidate Journeys

### Journey A — Inspecting Advertised Job Salary
1. Candidate views a job posting (`GET /api/v1/jobs/{jobId}`).
2. Candidate clicks `"⚖ Compare Compensation"` on the Job Detail view or calls `GET /api/v1/salary-transparency/job/{jobId}`.
3. HirrApp renders the canonical advertised range, decomposed components, monthly equivalent, and benefits summary.
4. If undisclosed, HirrApp displays `"Competitive / Undisclosed by Employer"` without inventing values.

### Journey B — Inspecting an Employment Offer
1. Candidate receives an extended employment offer (`JobOffer.status = EXTENDED`).
2. Candidate visits `/app/user/salary-comparison/salary-comparison.html?offerId={id}` or calls `GET /api/v1/salary-transparency/offer/{offerId}`.
3. Backend validates candidate ownership (`offer.candidateId == user.id`).
4. HirrApp separates guaranteed base salary from variable performance bonuses, one-time sign-on bonus, equity vesting conditions, and health benefits.

### Journey C — Side-by-Side Compensation Comparison
1. Candidate opens the Comparison Workspace.
2. Candidate adds up to 6 records (combination of job postings and authorized offers).
3. HirrApp dynamically pulls current canonical data for each record.
4. Matrix displays side-by-side columns with normalized base pay, monthly equivalents, Year 1 estimated cash, equity grants, benefits, and data provenance.
5. If currencies differ, a cross-currency notice highlights that numbers are not directly equivalent.

### Journey D — Saving & Reopening Comparison Workspaces
1. Candidate clicks `"💾 Save Comparison"`, entering a title (e.g. `"Q4 Senior Engineer Offers"`) and private notes.
2. HirrApp persists record references into `candidate_saved_comparisons`.
3. When reopened, the workspace dynamically resolves the current status of each referenced job and offer.
4. If an offer expired or was revised, the refreshed state is displayed accurately.

