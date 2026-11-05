# Module 38 — Known Gaps, Technical Debt, and Scope Boundaries

## 1. Scope Boundary Acknowledgement
Module 38 strictly addresses the **Candidate and General User Search Experience**.
Per the canonical roadmap, recruiter-specific candidate search workflows, talent pipeline filters, resume preview sidecars, and bulk outreach actions belong to **Module 39 (Recruiter and Hiring Manager Search Experience)** and subsequent modules. No Module 39 functionality has been implemented.

---

## 2. Identified Non-Blocking Gaps & Future Enhancements

### 2.1 Currency Localization
- **Current Behavior**: `formatSalary()` formats currency using standard symbols (`$` for USD, `₹` for INR, or currency code for others) and commas.
- **Future Enhancement**: Integrate with user locale preferences for automated cross-currency conversion or local purchasing power parity display.

### 2.2 Client-Side Saved Job Shortlist Toggle
- **Current Behavior**: Candidates can navigate directly to the job detail page to apply or bookmark the job.
- **Future Enhancement**: Add a quick bookmark/save button directly on the search results job card that optimistic-syncs with `/app/user/jobs/jobs.html`.

### 2.3 Algolia-style Instant Facet Counts
- **Current Behavior**: Tab badges show counts returned from the search API response for each domain.
- **Future Enhancement**: When OpenSearch aggregation facets are returned from Module 22, dynamically render facet count badges next to individual checkbox options in the filter sidebar.

