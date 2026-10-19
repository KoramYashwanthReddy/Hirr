# HIRRAPP CALENDAR — MODULE 20
## ADVANCED RECURRING EVENTS & SCHEDULING RULES
### Enterprise-Grade Recurrence, Exceptions, Holidays, and Scheduling Policies

---

## 1. Executive Summary

Module 20 delivers an enterprise-grade recurrence and scheduling rules system directly integrated into HirrApp's Calendar and recruitment platform. It provides deterministic, bounded recurrence generation, full series lifecycle management (single occurrence edits, series-splitting with `THIS_AND_FOLLOWING`, and series-wide modifications), company-specific working-day schedules and holidays, automated conflict detection, and RFC 5545 iCalendar standard RRULE compatibility.

---

## 2. Core Architecture & Database Design

### 2.1 Database Migrations (`V39_1__calendar_advanced_recurrence_and_scheduling_rules.sql`)

1. **`calendar_events` Table Extensions**:
   - `monthly_pattern_type` (`VARCHAR(30)`): `DAY_OF_MONTH`, `ORDINAL_WEEKDAY`, `LAST_DAY`.
   - `monthly_ordinal` (`INTEGER`): `1`, `2`, `3`, `4`, `-1` (last).
   - `monthly_day_of_week` (`VARCHAR(30)`): `MONDAY` ... `SUNDAY`.
   - `holiday_policy` (`VARCHAR(30)`): `ALLOW`, `SKIP_OCCURRENCE`, `NEXT_WORKING_DAY`, `REJECT`.
   - `is_exception` (`BOOLEAN NOT NULL DEFAULT FALSE`): Identifies modified occurrences from a series.
   - `original_start_time` (`TIMESTAMP`): Tracks original unshifted schedule for exceptions.
   - `series_id` (`VARCHAR(100)`): Unique series identifier grouping all master and child instances.
   - Indexes added: `idx_calendar_events_series_id`, `idx_calendar_events_is_exception`.

2. **`company_holidays` Table**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `company_id` (BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE)
   - `holiday_date` (DATE NOT NULL)
   - `name` (VARCHAR(150) NOT NULL)
   - `is_recurring_yearly` (BOOLEAN NOT NULL DEFAULT FALSE)
   - `created_at`, `updated_at` (TIMESTAMP NOT NULL)
   - Indexes: `idx_company_holidays_comp_date`, `idx_company_holidays_comp_id`.

3. **`company_scheduling_policies` Table**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `company_id` (BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE)
   - `working_days` (VARCHAR(100) DEFAULT 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY')
   - `daily_start_time` (TIME DEFAULT '09:00:00')
   - `daily_end_time` (TIME DEFAULT '17:00:00')
   - `default_holiday_policy` (VARCHAR(30) DEFAULT 'SKIP_OCCURRENCE')
   - `min_notice_hours` (INTEGER DEFAULT 2)
   - `max_scheduling_horizon_days` (INTEGER DEFAULT 90)
   - `buffer_between_interviews_minutes` (INTEGER DEFAULT 15)
   - `allow_holiday_scheduling` (BOOLEAN DEFAULT FALSE)
   - `created_at`, `updated_at` (TIMESTAMP NOT NULL)

---

## 3. Recurrence Patterns & Generation

1. **Daily Recurrence**:
   - Respects configurable interval (`every N days`).
   - Supports weekdays-only schedules (`MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY`).
2. **Weekly Recurrence**:
   - Supports arbitrary day-of-week selections (`MO`, `WE`, `FR`, etc.).
   - Emits RFC 5545 compliant RRULE (`FREQ=WEEKLY;BYDAY=MO,WE,FR;COUNT=N`).
3. **Monthly Recurrence**:
   - `DAY_OF_MONTH`: Preserves wall-clock day (with shorter month clamped to end-of-month).
   - `ORDINAL_WEEKDAY`: Computes ordinal weekday occurrences (e.g. 1st Monday, 2nd Tuesday, 4th Thursday).
   - `LAST_DAY`: Dynamically targets the last day of each respective month (28th, 29th, 30th, 31st).
4. **Yearly Recurrence**:
   - Evaluates leap-year boundaries: An event scheduled on February 29 automatically adjusts to February 28 on non-leap years without date drift.
5. **Bounded Safety Controls**:
   - Hard upper limit (`MAX_OCCURRENCES_LIMIT = 365`) prevents unbounded generation.
   - Prevents memory exhaustion or infinite recursion on open-ended series.

---

## 4. Series Modification & Cancellation Workflows

1. **`THIS_EVENT` Scope**:
   - Modifies or cancels strictly the selected occurrence.
   - Marks the entity with `isException = true` and saves `originalStartTime`.
   - Sibling occurrences remain linked to the original series.
2. **`THIS_AND_FOLLOWING` Scope**:
   - Splits the series at the selected occurrence.
   - Preserves earlier occurrences under the original `seriesId`.
   - Re-keys current and future occurrences with a newly generated `seriesId`.
   - On cancellation, cancels the selected and future occurrences while retaining past event history.
3. **`ALL_EVENTS` Scope**:
   - Updates or cancels every occurrence in the series sharing the root `parentEventId` / `seriesId`.
   - Automatically invalidates pending notification reminders across the series.

---

## 5. Company Holidays & Scheduling Policies

- **Policies Supported**:
  - `ALLOW`: Permitted to schedule on holidays.
  - `SKIP_OCCURRENCE`: Silently skips any recurrence instance landing on a configured company holiday.
  - `NEXT_WORKING_DAY`: Rolls the occurrence forward to the immediate next eligible working day, setting `isHolidayAdjusted = true`.
  - `REJECT`: Blocks event creation and returns HTTP 400 Bad Request if an occurrence falls on a company holiday.
- **Tenant Isolation**:
  - Holidays and scheduling policies are strictly scoped by company tenant boundaries.
  - Cross-tenant holiday access or modification returns HTTP 403 Forbidden.
  - Role-based authorization requires `COMPANY_ADMIN` or `COMPANY_OWNER` to mutate company scheduling policies.

---

## 6. Endpoints Implemented

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/calendars/recurrence/preview` | Preview computed occurrences, RRULE string, and holiday adjustments without persisting |
| `GET` | `/api/v1/calendars/holidays` | List company holidays for tenant |
| `POST` | `/api/v1/calendars/holidays` | Create new company holiday |
| `DELETE` | `/api/v1/calendars/holidays/{id}` | Delete company holiday |
| `GET` | `/api/v1/calendars/scheduling-policy` | Fetch company scheduling policy |
| `PUT` | `/api/v1/calendars/scheduling-policy` | Update company scheduling policy |
| `POST` | `/api/v1/calendars/{id}/events` | Create recurring event with auto-materialized bounded instances |
| `PUT` | `/api/v1/calendars/events/{id}` | Update occurrence (`THIS_EVENT`, `THIS_AND_FOLLOWING`, `ALL_EVENTS`) |
| `POST` | `/api/v1/calendars/events/{id}/cancel` | Cancel occurrence (`THIS_EVENT`, `THIS_AND_FOLLOWING`, `ALL_EVENTS`) |
| `DELETE` | `/api/v1/calendars/events/{id}` | Delete occurrence (`THIS_EVENT`, `THIS_AND_FOLLOWING`, `ALL_EVENTS`) |

---

## 7. Verification & Automated Test Results

- Test Class: `com.hyrrapp.modules.calendar.controller.CalendarModule20AdvancedRecurrenceAndSchedulingTest`
  - Tests run: **12**
  - Failures: **0**
  - Errors: **0**
  - Result: **BUILD SUCCESS (100% Pass Rate)**
- Regression Test Suites:
  - `CalendarCoreControllerIntegrationTest`: 7/7 Passed
  - `CalendarViewsIntegrationTest`: 3/3 Passed
  - `CalendarEventLifecycleIntegrationTest`: 10/10 Passed
  - Result: **20/20 Passed (Zero Regressions)**
