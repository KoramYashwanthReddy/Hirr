# Hirr Unified Search Platform (HUSP) — Module 49: Frontend-to-Backend Verification

## 1. Frontend Search Client Architecture
The HirrApp frontend search interface (`frontend/app/user/search/search.js`) integrates directly with the backend Unified Search APIs. It dynamically adjusts user interface capabilities, search tabs, result cards, and action buttons based on the user's authenticated roles resolved from JWT credentials.

---

## 2. Role-to-UI Capability Mapping

| User Role / Persona | Visible Tabs | Candidate Actions (Shortlist/Contact) | Facet Filters Displayed | Manage / Admin Links |
|---|---|---|---|---|
| **Anonymous / Public** | Jobs, Companies | Hidden (Sign-in prompt) | Global Work Mode, Location | None |
| **Candidate / General User** | Jobs, Companies | Hidden | Global Work Mode, Location | Applications Dashboard |
| **Interviewer** | Jobs, Companies, Assigned Reviews | Hidden from general search | Global & Department | Interview Schedule |
| **Recruiter** | Jobs, Companies, Candidates, Documents | **Visible**: Shortlist, Schedule Interview, Unlock PII | Company Facets + Experience, Skills | Candidate Pipeline, Job Postings |
| **Hiring Manager** | Jobs, Companies, Candidates, Documents | **Visible**: Shortlist, Team Share | Company Facets + Experience, Skills | Team Requisitions |
| **Company Admin** | All Domains | **Visible**: All Actions | All Company Facets | Company Settings, Recruiter Access |
| **Company Owner** | All Domains | **Visible**: All Actions | All Company Facets | Billing, Company Governance |
| **Platform Admin** | All Domains + Governance | **Visible**: Full Admin Audit | All Facets Across All Tenants | Search Governance, Index Telemetry |

---

## 3. Verified Frontend Integration Behaviors

1. **Role Normalization**:
   `getUserRoles()` parses the JWT payload and normalizes role claims into uppercase strings (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`, etc.).
2. **Honest 403 Access Denied Alerts**:
   If an unprivileged user attempts to manipulate URL parameters to request the candidate tab (`tab=candidate`), the backend returns HTTP 403 Forbidden. The frontend captures this response code and renders an honest "Access Restricted: Recruiter or administrator authorization required" alert rather than displaying an empty result set or crashing.
3. **Candidate Contact PII Protection**:
   For candidates displayed in recruiter search results, contact details (phone, email) are gated behind an explicit "Unlock Profile" action that records a compliance audit log entry before revealing unmasked contact information.
4. **Search Autocomplete Debounce & State Management**:
   The search bar debounces user keystrokes by 250ms before dispatching requests to `/api/v1/search/autocomplete`. If the user has candidate access, candidate suggestions are populated with a distinct badge; otherwise, only jobs and companies appear.

