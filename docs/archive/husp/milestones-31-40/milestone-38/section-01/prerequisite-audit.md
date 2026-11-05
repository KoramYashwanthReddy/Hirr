# Module 38 — Prerequisite Audit & Architectural Baseline

## 1. Executive Summary
This document records the architectural baseline and prerequisite audit conducted for **Module 38: Candidate and General User Search Experience** of the Hirr Unified Search Platform (HUSP).

The audit verified existing backend contracts (Modules 18, 22, 29, 32, 33, 37) and frontend infrastructure (Modules 34, 35, 36) in the repository before implementing candidate-specific UX enhancements.

---

## 2. Prerequisite Audit Matrix

| Module | Canonical Name | Expected Capability | Repository Status | Integration in Module 38 |
|---|---|---|---|---|
| **Module 18** | Multi-Entity Search API | `POST /api/v1/search` & `GET /api/v1/search` returning unified results across domains | **VERIFIED** (`GlobalSearchController`, `SearchServiceImpl`, `UnifiedSearchResponse`) | Used for fetching structured multi-entity search results |
| **Module 22** | Faceted Search & Filters | Structured facets for location, company, workMode, experience | **VERIFIED** (`flt-loc-input`, `flt-comp-input`, `flt-exp-select`, `.srch-mode-btn`) | Integrated in left sidebar and synchronized with URL search params |
| **Module 29** | Cross-Domain Diversification | Balanced interweaving of Job and Company results | **VERIFIED** (`CrossDomainResultBlender`, `DomainQuotaPlan`) | Ensures clean representation in `ALL` tab without recruiter entity clutter |
| **Module 32** | Autocomplete & Typeahead | Multi-domain instant suggestion API (`GET /api/v1/search/autocomplete`) | **VERIFIED** (`SearchAutocompleteEngine`, dropdown listbox) | Provides instant entity navigation for jobs and companies |
| **Module 33** | Recent & Popular Searches | Authenticated search history and trending queries | **VERIFIED** (`SearchQuerySuggestionService`, recent chips, trending sidebar) | Integrated in hero card and autocomplete dropdown |
| **Module 34** | Search Frontend & Results Page | Standalone page at `/app/user/search/search.html` | **VERIFIED** (Semantic layout, responsive columns) | Baseline UI updated with rich job and company cards |
| **Module 35** | Search State Management | Deep linking, popstate history, request sequencing, stale response dropping | **VERIFIED** (`search-state.js`, `SearchStateManager`) | Preserved canonical URL state and browser back/forward navigation |
| **Module 36** | Search Accessibility & Responsive Design | WCAG 2.1 AA, Combobox 1.2, ARIA live region, touch targets >= 44px | **VERIFIED** (`#srch-live-status`, `.srch-sr-only`, mobile filter drawer) | Preserved and extended with announcements for access restrictions |
| **Module 37** | Central Search Authorization | Role-based domain protection; non-recruiters blocked from `CANDIDATE` and `DOCUMENT` | **VERIFIED** (`SearchAuthorizationService`, 403 Forbidden enforcement) | Acts as authoritative backend boundary; UI gracefully maps 403 to "Access Restricted" |

---

## 3. Data Transfer Object (DTO) Verification

The following backend DTOs were verified in `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/dto/`:
- **`JobSearchResultDto`**: Includes `id`, `title`, `company`, `companyLogo`, `location`, `workMode`, `employmentType`, `experienceLevel`, `department`, `skills`, `salaryRange`, `salaryMin`, `salaryMax`, `currency`, `easyApply`, `postedAt`.
- **`CompanySearchResultDto`**: Includes `id`, `name`, `industry`, `location`, `logoUrl`, `activeJobsCount`, `verified`.
- **`CandidateSearchResultDto`**: Gated behind `RECRUITER` / `COMPANY_ADMIN` / `ADMIN` authorization.
- **`DocumentSearchResultDto`**: Gated behind recruiter/admin authorization.

---

## 4. Key Architectural Discoveries
1. **Frontend Visibility is Not Security**: Candidates and general members are blocked from searching candidates and documents at the backend controller level (Module 37). In the frontend, empty candidate or document results returned in the `ALL` domain are cleanly hidden, presenting a focused job/company experience.
2. **Access-Restricted Graceful Recovery**: When a non-recruiter user navigates directly or clicks on `type=CANDIDATE` or `type=DOCUMENT`, the backend returns HTTP 403 Forbidden. Module 38 catches this error and presents an informative "Access Restricted" notice with action buttons to "Browse Open Jobs" or "Explore Companies", rather than an ambiguous crash or generic network error.
3. **Rich Salary Formatting**: Jobs often contain either pre-formatted `salaryRange` or numeric `salaryMin` / `salaryMax` and `currency`. Module 38 introduces a dedicated `formatSalary()` utility that handles both scenarios with locale-aware number formatting and currency symbols ($ / ₹).

