# Module 21 — Frontend Integration Report

## 1. Overview & Architecture

Module 21 provides client-side recruitment scheduling capabilities via vanilla JavaScript adapters designed to integrate cleanly into the HirrApp Recruiter and Candidate Workspaces.

In strict alignment with HirrApp frontend architectural standards:
- Pure Vanilla JavaScript (ES6+), zero heavy framework dependencies.
- Standard `fetch` API wrapping JSON request/response contracts.
- Centralized token management via `sessionStorage` / `localStorage` Bearer tokens.
- Automatic client time zone resolution using `Intl.DateTimeFormat().resolvedOptions().timeZone`.
- Clear error translation ensuring user-friendly toast and inline conflict alerts.

---

## 2. API Adapter Implementation

The client adapter is located at:
`src/main/resources/static/app/recruiter/interview-scheduling.api.js`

### 2.1 Key Functions Exported by `InterviewSchedulingApi`:

1. `getUserTimezone()`:
   Detects the browser's current IANA time zone (e.g., `'America/New_York'`, `'Asia/Kolkata'`) with fallback to `'UTC'`.

2. `scheduleInterview(interviewId, scheduledAt, durationMinutes, interviewerIds, timezone)`:
   Calls `POST /api/recruitment/interviews/scheduling/{interviewId}/schedule`.

3. `rescheduleInterview(interviewId, scheduledAt, durationMinutes, reason, timezone)`:
   Calls `PUT /api/recruitment/interviews/scheduling/{interviewId}/reschedule`.

4. `cancelInterview(interviewId, reason)`:
   Calls `PUT /api/recruitment/interviews/scheduling/{interviewId}/cancel`.

5. `checkConflict(interviewId, applicationId, proposedStartUtc, durationMinutes, interviewerIds, excludeInterviewId)`:
   Calls `POST /api/recruitment/interviews/scheduling/conflict-check` for real-time pre-flight conflict warnings in the date-picker UI.

6. `getInterviewSchedule(interviewId, targetTimezone)`:
   Calls `GET /api/recruitment/interviews/scheduling/{interviewId}?targetTimezone=...` to populate the interview modal with localized time representations.

7. `findAvailableSlots(interviewerIds, startDate, endDate, durationMinutes, stepMinutes, timezone)`:
   Calls `POST /api/recruitment/interviews/scheduling/available-slots` to render candidate slot-picker chips.

8. `getCandidateInterviews(targetTimezone)`:
   Calls `GET /api/candidate/interviews?targetTimezone=...` to display the candidate's personal schedule dashboard.

---

## 3. UI Component Integration Patterns

### 3.1 Recruiter Scheduling Modal with Pre-Flight Conflict Checking
```javascript
async function onSelectSlot(proposedDate, proposedTime, duration) {
    const tz = InterviewSchedulingApi.getUserTimezone();
    const isoString = `${proposedDate}T${proposedTime}:00`;
    
    // Pre-flight check
    const check = await InterviewSchedulingApi.checkConflict(
        currentInterviewId,
        currentAppId,
        isoString,
        duration,
        selectedInterviewerIds,
        currentInterviewId
    );

    const banner = document.getElementById('conflict-warning-banner');
    if (check.hasConflict) {
        banner.textContent = check.message;
        banner.classList.remove('hidden');
        document.getElementById('btn-confirm-schedule').disabled = true;
    } else {
        banner.classList.add('hidden');
        document.getElementById('btn-confirm-schedule').disabled = false;
    }
}
```

### 3.2 Candidate Self-Service View
The candidate portal consumes `getCandidateInterviews()`, presenting upcoming rounds formatted in the candidate's detected local time zone, accompanied by direct meeting links and preparation instructions.
Internal scorecards, recruiter feedback, and notes are not present in the payload.

