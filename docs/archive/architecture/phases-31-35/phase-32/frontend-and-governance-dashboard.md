# Module 32: Frontend Architecture & Administrative Governance UI

## 1. Frontend Design Baseline

In accordance with HirrApp's architectural principles, the administrative governance interface is constructed entirely in **HTML5, CSS3, and Vanilla JavaScript**:
- Zero React, Angular, Vue, or heavy frontend frameworks.
- Zero mock data or fabricated charts: all dashboard cards, evaluation tables, and findings render real backend data retrieved via `RecommendationGovernanceApi`.
- Fully responsive design using modern CSS Grid and Flexbox.
- Accessible ARIA semantics, status badges, and keyboard-navigable review modals.

---

## 2. Directory Layout & Components

```
frontend/app/superadmin/recommendation-governance/
├── index.html                           # Main dashboard layout & tab structure
├── recommendation-governance.css        # Responsive styling & badge taxonomy
├── recommendation-governance.api.js     # REST client wrapping /api/v1/recommendations/governance
└── recommendation-governance.js         # Reactive DOM controller & modal workflows
```

### Integrated Navigation Link
The governance dashboard is integrated into the Super Admin navigation sidebar in `frontend/app/superadmin/components/sidebar/sidebar.js`:
```html
<a class="sa-nav-item ${isRecGov ? 'active' : ''}" id="nav-recommendation-governance" 
   data-view="recommendation-governance" href="/app/superadmin/recommendation-governance/">
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
        <circle cx="12" cy="11" r="3"/>
    </svg>
    Recommendation Governance
</a>
```

---

## 3. Dashboard UI Views & Workflows

### 3.1 Executive Metrics Cards
Displays live percentages computed by the backend:
- Feedback Coverage Rate (Target $\ge 10.0\%$).
- Positive Feedback Rate (Target $\ge 60.0\%$).
- Action Rate (Downstream conversion).
- Dismissal Rate (Threshold $\le 30.0\%$).
- Explanation Completeness (SLA $\ge 95.0\%$).
- Data Quality Failures (Threshold $\le 5.0\%$).

### 3.2 Evaluation Runs Tab
Lists past evaluation runs with execution ID, scope, sample size, positive feedback rate, action rate, status, and completion timestamp. Includes a top-level **"Run Evaluation"** button that executes an ad-hoc run and reloads table records.

### 3.3 Governance Findings Tab
Displays reviewable defect findings with severity badges (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) and lifecycle status badges (`NEW`, `UNDER_REVIEW`, `CONFIRMED`, `RESOLVED`, `CLOSED`). Each finding includes a **"Review"** button opening the finding modal to update review status, notes, and remediation plans.

### 3.4 Operational Fairness Tab
Visualizes operational segments (Job Functions, Experience Bands, Work Modes) with their evaluated counts, action rates, dismissal rates, and disparity indices. Includes an **"Assess Operational Parity"** action.

### 3.5 Governance Audit Trail Tab
Displays an immutable, chronological log of all governance events, actor identities, and modification details.

