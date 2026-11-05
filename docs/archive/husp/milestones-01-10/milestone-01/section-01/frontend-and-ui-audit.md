# Hirr Unified Search Platform (HUSP) — Module 01: Frontend & UI Audit

## 1. Audit Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_FRONTEND_AND_UI_AUDIT.md`

---

## 2. Frontend Architecture & Technology Baseline

The HirrApp frontend strictly adheres to a lightweight, standards-compliant architectural baseline:

* **Markup**: Semantic HTML5.
* **Styling**: Standard CSS3 organized into modular stylesheets, using modern CSS Custom Properties (Design Tokens) and CSS Grid / Flexbox layouts.
* **Scripting**: Pure **Vanilla JavaScript** (ES6+ modules and classic IIFE scripts).
* **Framework Constraint**: The codebase contains **zero** instances of React, Angular, Vue, Svelte, Next.js, or Nuxt.js. This architecture must be strictly preserved.
* **Delivery Mechanism**: Served directly by Spring Boot static resource handlers (`target/classes/static`) in development/monolith deployment, or via Alpine Nginx reverse proxy in containerized production (`frontend/Dockerfile`).

---

## 3. Frontend Directory Organization

The frontend codebase is organized cleanly into modular directories under `frontend/`:

```
frontend/
├── app/                          # Role-specific application interfaces
│   ├── admin/                    # Platform administration
│   ├── common/                   # Shared UI modals, alerts, and feedback components
│   ├── company-admin/            # Company administrator dashboard
│   ├── company-owner/            # Executive business management & billing
│   ├── hiring-manager/           # Hiring manager review and feedback
│   ├── interviewer/              # Interview schedule and scorecards
│   ├── recruiter/                # Recruiter sourcing and pipeline
│   ├── superadmin/               # Superadmin system operations and cache
│   └── user/                     # Candidate & general user application
│       ├── dashboard/            # Candidate home dashboard
│       ├── jobs/                 # Dedicated faceted job discovery
│       ├── layout/               # Topbar, sidebar, footer layouts
│       │   └── topbar/           # Global search input & autocomplete drawer
│       ├── network/              # Professional connections & talent search
│       └── search/               # Universal multi-category search page
├── assets/                       # SVG icons, company logos, illustrations
├── auth/                         # Authentication views (login, signup, OTP, 2FA)
├── css/                          # Global CSS variables, base styles, reset
├── js/                           # Shared utility libraries, HTTP client, auth helpers
└── tests/                        # Node.js DOM and integration tests
```

---

## 4. Search-Related Frontend Components Audit

### 4.1 Global Topbar Search Input (`frontend/app/user/layout/topbar`)
* **HTML Element**: `<input type="text" class="usr-search-input" id="usr-global-search" placeholder="Search jobs, skills, companies...">` with a keyboard shortcut badge `<kbd class="usr-search-kbd">?K</kbd>`.
* **Script (`topbar.js`)**:
  - Binds global `keydown` event listener for `Ctrl+K` / `Cmd+K` to focus the search input.
  - Dynamically injects an autocomplete dropdown container: `<div id="usr-search-autocomplete-dropdown">`.
  - Implements input debouncing (300ms) to prevent keystroke flooding.
  - Asynchronously queries `/api/v1/search/recent` on initial focus. If unauthenticated or backend fails, falls back gracefully to `localStorage.getItem('hirr_recent_searches')`.
  - Dispatches queries to `/api/v1/search/suggestions?q={term}` and renders categorized suggestion pills (`Jobs`, `Companies`, `Skills`).
  - Pressing `Enter` navigates to `/app/user/search/search.html?q={query}`.

### 4.2 Universal Search Page (`frontend/app/user/search`)
* **Files**: `search.html` (33 KB), `search.css` (24 KB), `search.js` (26 KB), `search.api.js` (1.1 KB).
* **User Interface**:
  - Top search header with query input, clear button, and category tab strip: `All Results`, `Jobs`, `People`, `Companies`, `Resume Templates`.
  - Left-hand facet sidebar: Filters for Location, Remote / Work Mode, Experience Level, Salary Range, and Company Size.
  - Main results stream: Dynamically renders result cards according to category (e.g., job title, company logo, salary range tags, easy-apply badge; or candidate headline, location, and skill badges).
  - Empty & loading states: Skeleton card placeholders during fetch; empty state graphics with search suggestions when no results match.
* **API Client (`search.api.js`)**:
  - Implements `searchAPI.globalSearch(params)` calling `GET /api/v1/search`.
  - Attaches standard `Authorization: Bearer <token>` header if user is logged in.

### 4.3 Job Discovery Search (`frontend/app/user/jobs`)
* **Files**: `jobs.html`, `jobs.css`, `jobs.js`, `jobs.api.js`.
* **User Interface**:
  - Dedicated job catalog with advanced salary filter sliders, job type toggles (`Full-Time`, `Contract`), and department chips.
  - Calls `GET /api/v1/jobs/search` and `GET /api/v1/jobs/search/filters`.
  - Updates URL query parameters dynamically without triggering full page reloads (`window.history.pushState`).

### 4.4 Recruiter Talent Sourcing (`frontend/app/recruiter`, `frontend/app/user/network`)
* **Script**: `network.api.js`.
* **Behavior**: Dispatches queries to `/api/v1/search?type=CANDIDATE&q={skill}` to discover potential candidates, restricted to authorized recruiter roles.

---

## 5. API Client Patterns & Authentication Handling

Across all frontend scripts, HTTP communication adheres to a verified uniform pattern:

1. **Token Retrieval**:
   ```javascript
   const token = localStorage.getItem('token') || sessionStorage.getItem('token');
   ```
2. **Request Dispatch**:
   ```javascript
   const response = await fetch(url, {
       method: 'GET',
       headers: {
           'Content-Type': 'application/json',
           ...(token ? { 'Authorization': `Bearer ${token}` } : {})
       }
   });
   ```
3. **Response Parsing & Error Handling**:
   ```javascript
   const data = await response.json();
   if (!response.ok) {
       showToast(data.message || 'Error executing search', 'error');
       throw new Error(data.message);
   }
   return data.data;
   ```
4. **Graceful Fallbacks**: Topbar and search pages gracefully downgrade when unauthenticated, suppressing user-specific history calls without throwing fatal console exceptions.

---

## 6. Accessibility (a11y) & Responsive Behavior Analysis

### 6.1 Accessibility Audit
* **Strengths**:
  - Semantic `<input type="search">` and button elements are used.
  - Keyboard shortcut `Ctrl+K` / `Cmd+K` is supported.
  - Focus outlines are styled and visible on keyboard navigation.
* **Gaps**:
  - Autocomplete dropdowns lack formal WAI-ARIA combobox roles (`role="combobox"`, `aria-autocomplete="list"`, `aria-expanded="false"`, `aria-activedescendant`).
  - Screen readers are not automatically notified of asynchronous search results (missing `aria-live="polite"` result announcement container).
  - Arrow key navigation (`Up` / `Down` arrows to highlight autocomplete suggestions) is not fully implemented in `topbar.js`.

### 6.2 Responsive Design
* Handled via standard media queries (`@media (max-width: 768px)` and `@media (max-width: 480px)`):
  - On mobile viewports, the facet sidebar collapses into an off-canvas drawer triggered by a "Filters" floating button.
  - Topbar search input shrinks into a search icon that expands into a full-screen overlay modal when tapped.

---

## 7. Recommended Architectural Placement for HUSP Components

To eliminate duplicated frontend code while preserving the Vanilla JavaScript architecture, HUSP components will be positioned as follows:

```
frontend/app/common/search/
├── husp-search-client.js          # Canonical search API client (OpenSearch / Gateway routes)
├── husp-autocomplete.js           # Shared typeahead & autocomplete controller (ARIA compliant)
├── husp-search-modal.html         # Unified global search overlay template
├── husp-search-modal.js           # Modal lifecycle, keyboard shortcuts, history drawer
├── husp-facet-drawer.js           # Shared multi-domain facet filtering component
└── husp-search.css                # Standardized CSS styles using HirrApp design tokens
```

---

## 8. Verified Frontend Gaps

1. **Duplicated Search Logic**: `topbar.js`, `search.js`, and `jobs.js` contain separate implementations of query debouncing, query string serialization, and history persistence.
2. **Missing WAI-ARIA Combobox Standard**: Search inputs lack `role="combobox"` and `aria-expanded` attributes, failing strict accessibility compliance.
3. **No Centralized Search State Store**: Navigating from the topbar autocomplete dropdown to the full search page causes facet states to reset unless manually reconstructed from URL query params.
4. **Lack of Instant Pre-Fetching**: High-confidence autocomplete suggestions are not pre-fetched or cached client-side in memory.

