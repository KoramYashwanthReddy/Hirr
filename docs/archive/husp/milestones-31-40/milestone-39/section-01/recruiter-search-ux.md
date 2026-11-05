# HirrApp Unified Search Platform (HUSP) — Module 39 Recruiter Search UX
## User Experience, Interaction Design, and Workflow Specification for Recruiters and Hiring Managers

### 1. Overview and Core Philosophy

In enterprise talent acquisition, search speed, candidate relevance, and requisition context directly impact hiring velocity. Recruiters and Hiring Managers operate with specific objectives:
- Sourcing candidates matching technical skillsets, experience ranges, and current employer profiles.
- Evaluating candidate suitability via AI match scores and profile previews.
- Taking immediate pipeline actions (shortlisting candidates directly from search hits).
- Tracking open job requisitions, departmental allocations, and recruitment documents (resumes, interview feedback, candidate verification packets).

Module 39 tailors the unified search interface (`/app/user/search/search.html`) to dynamically present recruiter-specific capabilities while maintaining platform coherence and reusing shared components.

---

### 2. Global Search Entry Points

Recruiters and hiring managers spend most of their time in dedicated workspaces. Module 39 unifies their search experience through two high-efficiency entry points:

#### 2.1 Recruiter Workspace Topbar (`#rc-global-search`)
- **Location**: `frontend/app/recruiter/layout/topbar/` (rendered across all recruiter views).
- **Keyboard Shortcut**: `Ctrl+K` (Windows/Linux) / `⌘K` (macOS) globally focuses the search input.
- **Typeahead Suggestions**: Debounced (250ms) asynchronous querying against `/api/v1/search/autocomplete` returning blended results:
  - Candidates: Displays name, headline, avatar, and navigation link to `/app/recruiter/candidate-profile/candidate-profile.html?id=...`.
  - Jobs: Displays title, company name, and link to `/app/recruiter/job-details/job-details.html?id=...`.
  - Companies: Displays organization name, industry, and link to view company.
  - Documents: Displays recruitment document title, category, and direct search filter.
- **Full Search Navigation**: Pressing `Enter` redirects the browser to `/app/user/search/search.html?q=<query>`, maintaining search state and active filters.

#### 2.2 Hiring Manager Workspace Topbar (`#hm-global-search`)
- **Location**: `frontend/app/hiring-manager/dashboard/index.html`.
- **Keyboard Shortcut**: `Ctrl+K` / `⌘K` shortcut actively bound in `script.js`.
- **Navigation**: Pressing `Enter` with a non-empty query redirects immediately to unified search `/app/user/search/search.html?q=<query>`.

---

### 3. Role-Aware Candidate Search Experience

When an authorized recruiter or hiring manager navigates to the search page:

1. **Profile Navigation**:
   - The primary candidate name link and "View Candidate Profile" action button direct to the recruiter's candidate review tool: `/app/recruiter/candidate-profile/candidate-profile.html?id=<candidateId>`.
   - In contrast, general users are directed to the standard public view `/app/user/view-profile/view-profile.html`.

2. **Match Score Badge (`.srch-score-pill`)**:
   - When candidate match scoring is enabled and returned by the search ranking engine (`person.matchScore`), a prominent badge displays: `🎯 Match: 94%`.
   - Uses high-contrast styling (`#F5F3FF` background, `#7C3AED` border/text) with an accessible title attribute.

3. **Recruiter Metadata**:
   - Displays candidate's current employer: `🏢 Current Company`.
   - Displays cumulative experience: `⏳ X yrs exp`.
   - Displays up to 5 top candidate skills in searchable pill badges.

4. **One-Click Candidate Shortlisting (`.srch-shortlist-btn`)**:
   - Recruiters can add promising candidates to their requisition shortlist without leaving the search results page.
   - Triggers `POST /api/v1/recommendations/candidates/<candidateId>/save`.
   - Optimistically transitions the button to `✓ Shortlisted` (`.shortlisted` CSS class) and triggers an `aria-live` announcement for screen readers.

---

### 4. Job Requisition & Department Management

Recruiters frequently search across company job openings to evaluate team capacity, check requisition drafts, or cross-reference roles:

1. **Departmental Attribution**:
   - Requisition search cards display the associated organizational unit: `📁 Department Name` (e.g., *Engineering*, *Product Design*, *Marketing*).

2. **Requisition Management Link**:
   - Beside the standard "View Job" link, recruiter search cards provide a direct "Manage Requisition" button linking to `/app/recruiter/job-details/job-details.html?id=<jobId>`.
   - This provides rapid access to applicant review, interview pipelines, and requisition settings.

---

### 5. Recruitment Content & Document Discovery

Internal recruitment collateral (resumes, assessment rubrics, verification packets) is indexed under the `DOCUMENT` domain:

1. **Document Attributes**:
   - Original filename and file size formatted with human-readable units (e.g., `450.2 KB`, `2.4 MB`).
   - Document classification category (e.g., `RESUME`, `INTERVIEW_NOTES`, `OFFER_LETTER`, `BACKGROUND_CHECK`).
   - Verification status pill (e.g., `VERIFIED`, `PENDING`, `REJECTED`).

2. **Candidate Attribution**:
   - When a document is linked to a candidate (`doc.candidateId`), a direct link `👤 Candidate Name` is rendered, routing directly to the recruiter's candidate profile page.

