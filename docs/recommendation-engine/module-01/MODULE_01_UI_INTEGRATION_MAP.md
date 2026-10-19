# MODULE 01 — HIRRAPP RECOMMENDATION ENGINE UI INTEGRATION MAP

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 01 — Recommendation Engine Architecture & Existing Codebase Audit  
**Status:** COMPLETE (Audited & Verified)  
**Author:** Principal Frontend Architect & UX Engineering Review  
**Date:** October 2026  

---

## 1. Overview & Frontend Philosophy

The HirrApp frontend is built with high-performance native web standards: semantic HTML5, modern CSS3 (custom CSS variables, flexbox, CSS grid, glassmorphism accents), and native ES6+ JavaScript modules.

The Recommendation Engine UI must integrate directly into existing role workspaces without creating fragmented pages or duplicating navigation bars, topbars, or authentication states.

---

## 2. Role-Specific Workspace Inventory & Integration Map

```mermaid
graph TD
    Root["HirrApp Workspaces (/app/)"]
    Root --> User["/user (Job Seeker)"]
    Root --> Recruiter["/recruiter (Talent Acquisition)"]
    Root --> HiringMgr["/hiring-manager (Dept Hiring)"]
    Root --> Interviewer["/interviewer (Evaluator)"]
    Root --> Admin["/admin & /superadmin (Governance)"]

    User --> U1["jobs/index.html -> Feed: Recommended Jobs"]
    User --> U2["job-detail/ -> Widget: Similar Jobs"]
    User --> U3["network/index.html -> Feed: Recommended Connections"]
    User --> U4["dashboard/ -> Widget: Top Matches For You"]

    Recruiter --> R1["candidates/ -> Feed: Recommended Candidates"]
    Recruiter --> R2["jobs/ -> Widget: Suggested Candidate Matches"]
    Recruiter --> R3["dashboard/ -> Widget: Urgent Hiring Actions"]

    HiringMgr --> H1["candidates/ -> Feed: Department Matches"]
    HiringMgr --> H2["dashboard/ -> Widget: Overdue Reviews"]

    Interviewer --> I1["dashboard/ -> Widget: Prep Guidance for Today"]

    Admin --> A1["EXCLUDED FROM RECOMMENDATION FEEDS"]
```

### 2.1 Workspace Inventory Details

| Workspace | Directory Path | Existing Page Entry Point | Proposed Recommendation Section / Widget | Reusable Components & APIs |
| :--- | :--- | :--- | :--- | :--- |
| **Job Seeker** | `src/main/resources/static/app/user/` | `jobs/index.html`, `network/index.html`, `dashboard/index.html` | 1. **"Recommended for you"** tab in Job Search.<br/>2. **"Similar Jobs"** drawer on Job Details.<br/>3. **"People You May Know"** in Network.<br/>4. **"Top Hiring Companies"** in Sidebar. | `profile-card.js`, `FollowButton`, `jobs.api.js`, `network.api.js`, `preferences-modal.js`. |
| **Recruiter** | `src/main/resources/static/app/recruiter/` | `candidates/candidates.html`, `jobs/jobs.html`, `dashboard/dashboard.html` | 1. **"Candidate Discovery Feed"** in Candidates view.<br/>2. **"Top Matched Candidates"** inside Requisition Details.<br/>3. **"Recommended Actions"** in Recruiter Dashboard. | `candidates.api.js` (replace mock fallback with real API), `topbar.js`, `sidebar.js`. |
| **Hiring Manager**| `src/main/resources/static/app/hiring-manager/`| `candidates/candidates.html`, `dashboard/dashboard.html` | 1. **"Shortlisted Candidate Matches"** for assigned department.<br/>2. **"Actionable Requisitions"** needing approval. | HM dashboard cards, application pipeline badges. |
| **Interviewer** | `src/main/resources/static/app/interviewer/` | `dashboard/dashboard.html`, `interviews/interviews.html` | 1. **"Interview Preparation Insights"** (skills to probe, sample rubrics).<br/>2. **"Schedule Optimization Suggestions"**. | Interview response cards, candidate evaluation modals. |
| **Admin & SuperAdmin** | `src/main/resources/static/app/admin/`, `/superadmin/` | `dashboard/dashboard.html`, `system-health/index.html` | **NONE** (Explicitly Excluded). Only operational telemetry and recommendation hit-ratio charts in system health. | Diagnostic metrics tables. |

---

## 3. Reusable Frontend UI Components

The HirrApp frontend provides rich, battle-tested UI components ready for recommendation feed integration:

1. **`ProfileCard` Component:**
   * File: [src/main/resources/static/js/components/follow/profile-card.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/components/follow/profile-card.js)
   * Already supports recommendation reason badges (`.hirr-rec-reason`) and match highlight tags.
   * Can be reused for both candidate discovery cards and professional networking suggestions.
2. **`FollowButton` Component:**
   * File: [src/main/resources/static/js/components/follow/follow-button.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/components/follow/follow-button.js)
   * Handles optimistic follow/unfollow states, follower counters, and error recovery.
3. **Modal Infrastructure:**
   * [preferences-modal.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/preferences-modal/preferences-modal.js): Ready-to-use modal for updating desired job titles, locations, work modes, and salary expectations.
   * `job-alerts-modal.js`: Manages user notification thresholds.
4. **Layout & Navigation:**
   * Standardized `topbar.js` and `sidebar.js` across all roles (`user`, `recruiter`, `hiring-manager`, `interviewer`).

---

## 4. UI States & Experience Standards

To maintain HirrApp's production quality, every recommendation component must implement four mandatory states:

```mermaid
stateDiagram-v2
    [*] --> Loading: User navigates to feed
    Loading --> Loaded: Recommendations received
    Loading --> Empty: Zero recommendations found
    Loading --> Error: API or network failure

    Loaded --> Dismissed: User dismisses card
    Dismissed --> Loaded: Remaining cards restacked
    Dismissed --> Empty: All cards dismissed

    Empty --> Retry: User modifies preferences
    Retry --> Loading: Refetching feed

    Error --> RetryAction: User clicks "Try Again"
    RetryAction --> Loading: Refetching feed
```

1. **Loading State:** Smooth CSS skeleton loaders matching card layouts (no jarring layout shifts or CLS).
2. **Empty State:** Informative illustrations with actionable guidance:
   * *Job Seeker:* "No matching jobs found for your current criteria. Try expanding your target locations or work mode preferences." with a one-click button to launch `PreferencesModal`.
   * *Recruiter:* "No active candidates match 100% of these requisition skills. Click 'Broaden Search' to include candidates with adjacent skill sets."
3. **Error State:** Non-intrusive alert toast with a "Retry" button.
4. **Explanations & Badges:** Every card must display an explicit explanation tag (e.g. `95% Match • Shares 5 skills`, `Actively hiring in Bengaluru`).

---

## 5. Responsive Design & Accessibility Considerations

* **Breakpoints:**
  * Desktop (≥1200px): Multi-column grid (3–4 cards per row) with sticky filter sidebar.
  * Tablet (768px–1199px): 2-column grid with collapsible filter drawer.
  * Mobile (<768px): Single-column swipeable feed with bottom sheet filters.
* **Accessibility (WCAG 2.1 AA):**
  * Semantic `<article>` and `<section>` containers for recommendation cards.
  * `aria-label` attributes on dismiss and bookmark buttons (`aria-label="Dismiss recommendation for Senior Backend Engineer at Stripe"`).
  * Minimum touch target size: 44px × 44px on mobile devices.
