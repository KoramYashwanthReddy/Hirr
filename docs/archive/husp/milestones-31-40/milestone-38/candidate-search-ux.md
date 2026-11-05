# Module 38 — Candidate and General User Search Experience Specification

## 1. Overview
Module 38 designs and delivers a dedicated, high-converting discovery experience tailored for candidate jobseekers and general community users on HirrApp.

---

## 2. Global Entry Points
1. **Topbar Omnibox (`#usr-global-search`)**:
   - Integrated in `frontend/app/user/layout/topbar/topbar.js`.
   - Keyboard shortcut `⌘K` (macOS) / `Ctrl+K` (Windows/Linux) focuses the omnibox instantly.
   - Enter or suggestion click redirects to `/app/user/search/search.html?q={query}`.
2. **Search Results Page Hero (`#srch-query-input`)**:
   - Main query input with WAI-ARIA Combobox 1.2 mechanics, instant autocomplete dropdown, and keyboard shortcut badge.
   - Clear input button (`#srch-btn-clear`) and submit button (`#srch-btn-submit`).

---

## 3. Presentation Architecture

### 3.1 Job Requisition Cards (`.srch-job-card`)
- **Header**:
  - Company logo or 3-letter initials avatar (`.srch-job-logo-box`).
  - Job title link (`.srch-job-title`) navigating to `/app/user/job-detail/job-detail.html?id={jobId}`.
  - Easy Apply badge (`.srch-easy-apply-badge`) displayed when `job.easyApply === true`.
- **Company & Metadata**:
  - Company name (`.srch-job-company`).
  - Metadata row (`.srch-job-meta-row`):
    - Location (`📍 {location}`)
    - Formatted salary (`formatSalary(job)`)
    - Work Mode pill (Remote, On-site, Hybrid)
    - Employment Type pill (Full Time, Contract, Part Time)
    - Experience Level pill (Entry Level, Mid Level, Senior, Lead)
- **Skills Row (`.srch-job-skills-row`)**:
  - Up to 4 skill badges (`.srch-pill`), sanitizing each string to prevent XSS.
- **Action**:
  - Direct "View Job" outline button linking to job detail.

### 3.2 Company Discovery Cards (`.srch-company-card`)
- **Header & Logo**:
  - Company logo or colored avatar monogram.
  - Company title link navigating to `/app/user/view-company/view-company.html?name={name}&companyId={id}`.
  - Verified employer badge (`.srch-verified-badge`) when `comp.verified === true`.
- **Metadata**:
  - Industry name and active open requisition count (`{industry} • {count} open roles`).
  - Headquarter / office locations (`📍 {location}`).
- **Interactive Action**:
  - FollowButton component mounted in `.srch-comp-follow-wrap`, allowing candidates to follow/unfollow companies directly from search results.

---

## 4. Domain Filtering & Section Visibility Rules
- **All Results (`ALL`) Tab**:
  - Balanced multi-domain presentation of Jobs and Companies.
  - Empty sections for `CANDIDATE` or `DOCUMENT` are suppressed (`display: none`), preventing empty boxes or unauthorized entity confusion.
- **Specific Domain Tabs**:
  - `JOB`: Displays open roles; if zero, shows friendly "No job openings found matching your search."
  - `COMPANY`: Displays organization profiles; if zero, shows "No companies found matching your search."
  - `CANDIDATE` / `DOCUMENT`: Handled securely via Module 37 backend authorization.

---

## 5. Recovery & Empty States
- **Zero Results (`#srch-empty-state`)**:
  - Search tips (check spelling, broaden terms, search across all categories).
  - One-click "Clear Active Filters" button (`#srch-btn-empty-clear-filters`) resetting location, work mode, company, and experience filters.
- **Restricted Access (403 Forbidden)**:
  - Clear message: "Talent profiles and internal recruitment documents require recruiter or administrative access."
  - Action buttons: "Browse Open Jobs" (switches to `JOB` domain) and "Explore Companies" (switches to `COMPANY` domain).

