# HirrApp Calendar — Module 19: Advanced Calendar Views & Personalization

## 1. Executive Summary

Module 19 implements an enterprise-grade advanced calendar viewing and personalization subsystem for HirrApp. Built directly into the existing Spring Boot and vanilla JavaScript architecture, it empowers recruiters, hiring managers, interviewers, and administrators to seamlessly manage complex interview schedules, customize personal visual workflows, track interviewer workload, and filter events across multiple dimensions—all while strictly enforcing tenant isolation and role-based access boundaries.

---

## 2. Architecture & Design

### 2.1 Backend Architecture

- **Entities & Enumerations**:
  - `CalendarViewType`: `MONTH`, `WEEK`, `DAY`, `AGENDA`, `TIMELINE`.
  - `LandingDateBehavior`: `TODAY`, `LAST_VIEWED`.
  - `CalendarUserPreference`: Stores per-user preferences including `defaultView`, `weekStartDay`, `displayTimeZone`, `landingDateBehavior`, `workingHoursStart`, `workingHoursEnd`, `showWeekends`, `compactDensity`, `highlightConflicts`, and `defaultDateRangeDays`.
- **Repositories**:
  - `CalendarUserPreferenceRepository`: Scoped queries for user preferences by `userId`.
- **Services**:
  - `CalendarPreferenceService` & `CalendarPreferenceServiceImpl`: Manages retrieval, updating, patching, and resetting of user preferences. Falls back seamlessly to platform `UserPreference` / `company.timezone` or system defaults (`09:00`-`17:00`, Monday start, etc.).
  - `CalendarViewService` & `CalendarViewServiceImpl`: Provides JPA Specification-based dynamic filtering, specialized search across events/interviews/candidates, and team interviewer workload aggregation with real-time conflict detection. Enforces that candidates (`USER` role) cannot access internal workload matrices.
- **Controllers**:
  - `CalendarPreferenceController` (`/api/v1/calendars/preferences`): Full CRUD, partial updates, and preference resets.
  - `CalendarViewController` (`/api/v1/calendars/views/*`): Dedicated endpoints for filtered events, keyword search, and team workload analysis.
  - `CalendarCoreController` (`/api/v1/calendars/events`): Backward-compatible legacy endpoints extended with new filter parameters (`search`, `interviewRound`, `meetingMode`).

### 2.2 Database Migration

- `src/main/resources/db/manual/V38_1__calendar_views_and_personalization.sql`:
  - Table: `calendar_user_preferences`
  - Constraints: Unique constraint on `user_id`, foreign key referencing `users(id)`.
  - Indexes: `idx_cal_user_pref_user_id` for $O(1)$ preference lookup; index on `calendar_events(company_id, start_time)` for high-throughput range filtering.

---

## 3. Frontend Implementation & Personalization

### 3.1 JavaScript Client & View Controller

- `calendar-client.js`:
  - Added `getUserPreferences()`, `updateUserPreferences()`, `resetUserPreferences()`, `searchViewEvents()`, and `getTeamWorkload()`.
- `calendar-view.js`:
  - **Preference Integration**: Initializes preferences on calendar load; applies `compactDensity`, default view, and time zone.
  - **URL Synchronization & History State**: Binds `?view=...&date=...` to `window.history.pushState` and handles `popstate` for native browser back/forward navigation.
  - **Accessible Keyboard Navigation**:
    - `T`: Jump to Today.
    - `M` / `W` / `D` / `A` / `L`: Switch between Month, Week, Day, Agenda, and Timeline views.
    - `P` / `N`: Previous / Next period.
    - `/`: Focus search input.
    - `?`: Toggle keyboard shortcuts cheatsheet.
    - `Escape`: Close modals and side panels.
  - **Dynamic Filtering**:
    - Multi-select and dropdown filters for Event Type, Status, Interview Round, and Meeting Mode.
    - Active filter counter badge with instant "Clear all" capability.
  - **Timeline & Team Workload View**:
    - Specialized rendering for team interview workloads, conflict flags, and interviewer distribution metrics.
  - **Preferences Modal**:
    - In-app modal enabling users to adjust view types, week start day, working hours, weekend toggling, compact mode, and conflict highlighting.

### 3.2 Styling System

- `shared-calendar.css`:
  - Enterprise styling for compact density (`.hyrr-cal-compact`), active filter badge (`.hyrr-cal-filter-badge`), preference modal (`.hyrr-pref-modal-card`), workload summary metrics (`.hyrr-workload-summary-bar`), and timeline grid table (`.hyrr-timeline-table`).

---

## 4. Security & Tenant Isolation

1. **Role Enforcement**:
   - `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`: Full access to company calendars and workload views.
   - `CANDIDATE` / `USER`: Strictly blocked from internal team workload analysis (`403 Forbidden`).
2. **Tenant Isolation**:
   - Calendar queries enforce `company_id` match against authenticated user token.
   - Cross-company access attempts are met with `AccessDeniedException` (HTTP 403).
3. **User Preference Isolation**:
   - Preference endpoints are scoped exclusively to the authenticated user ID extracted from Spring Security context.

---

## 5. Verification & Testing

- **Integration Test Suite**: `CalendarModule19AdvancedViewsAndPersonalizationTest`
  - 14 automated tests covering preference lifecycle, unauthenticated requests, specification filtering, workload aggregation, conflict detection, candidate access restriction, and cross-company tenant isolation.
  - Result: 14/14 tests passing (`BUILD SUCCESS`).
