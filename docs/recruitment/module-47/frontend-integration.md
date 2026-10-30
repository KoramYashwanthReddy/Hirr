# Frontend Integration — Salary Comparison Workspace

## 1. Candidate Workspace UI Architecture

- **Path**: `src/main/resources/static/app/user/salary-comparison/`
  - `salary-comparison.html`: Semantic, responsive workspace page.
  - `salary-comparison.js`: Vanilla JavaScript state controller.
  - `salary-comparison.css`: Clean, design system compliant styling.
  - `salary-comparison.api.js`: Reusable API client adapter.

---

## 2. Key UI Components

### 2.1 Selected Records Bar
- Renders blue chips for Job Advertisements (`📋 Job #101`) and green chips for Personal Offers (`💼 Offer #201`).
- Provides one-click chip removal with instant matrix re-rendering.
- Support adding up to 6 records via the `+ Add Job or Offer` modal.

### 2.2 Side-by-Side Comparison Matrix
- **Header**: Tag, Job Title, Company Name.
- **Base Compensation**: Annual base band and pay period.
- **Monthly Equivalent**: Standardized monthly rate.
- **Variable / Incentive**: Target bonuses and conditions.
- **One-Time Bonus**: Sign-on / relocation payments.
- **Estimated Year 1 Cash**: Highlighted total cash calculation combining base + bonuses.
- **Equity / Stock Details**: Grant terms and vesting schedules.
- **Benefits & Perks**: Non-monetary perks and medical packages.
- **Provenance & Status**: Employer-Provided vs Candidate-Entered tags.

### 2.3 Modals
- **Save Comparison Modal**: Allows naming the comparison and adding notes.
- **My Saved Comparisons Modal**: Lists past workspaces with quick "Open" and "Delete" actions.
- **Add Record Modal**: Allows entering Job IDs or Offer IDs.

---

## 3. Platform Navigation Integration

1. **User Topbar Dropdown** (`/app/user/layout/topbar/topbar.js`):
   Added `Salary & Offer Comparison` under the "Manage" section.
2. **Job Detail Action Bar** (`/app/user/job-detail/job-detail.js`):
   Added `⚖ Compare Compensation` button next to the Star button, passing `?jobId={id}` directly to the workspace.

