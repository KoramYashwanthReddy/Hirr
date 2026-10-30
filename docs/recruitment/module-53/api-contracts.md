# API Contracts — Module 53: Candidate Career Analytics

Base URI: `/api/v1/candidates/analytics`  
Authentication: Bearer JWT Token (`@PreAuthorize("isAuthenticated()")`)

---

## 1. Get Overview Metrics
- **Method**: `GET /overview`
- **Query Parameters**:
  - `window` (*optional*, enum): `LAST_30_DAYS`, `LAST_90_DAYS`, `LAST_6_MONTHS`, `LAST_YEAR`, `ALL_TIME`, `CUSTOM`
  - `customStart` (*optional*, ISO-8601 string): `2026-01-01T00:00:00`
  - `customEnd` (*optional*, ISO-8601 string): `2026-06-30T23:59:59`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "candidateId": 42,
    "timeWindow": "Last 90 Days",
    "windowStart": "2026-07-31T00:00:00",
    "windowEnd": "2026-10-29T23:59:59",
    "totalApplications": 24,
    "activeApplications": 7,
    "screeningApplications": 3,
    "interviewApplications": 3,
    "offerApplications": 1,
    "hiredApplications": 0,
    "rejectedApplications": 15,
    "withdrawnApplications": 2,
    "responseRate": 70.8,
    "interviewRate": 29.2,
    "offerRate": 4.2,
    "offerAcceptanceRate": 0.0,
    "totalInterviews": 5,
    "completedInterviews": 4,
    "upcomingInterviews": 1,
    "cancelledInterviews": 0,
    "avgDaysToFirstResponse": 4.2,
    "avgDaysToFirstInterview": 8.5,
    "avgDaysToFinalDecision": 14.1,
    "responseTimeSampleSize": 17,
    "targetApplicationsMonthly": 10,
    "actualApplicationsThisMonth": 6,
    "applicationTargetProgressPct": 60.0,
    "targetInterviewsMonthly": 3,
    "actualInterviewsThisMonth": 2,
    "interviewTargetProgressPct": 66.7,
    "calculatedAt": "2026-10-30T00:15:00",
    "methodologyNote": "Deterministic recruitment calculations based strictly on verified applicant tracking records."
  }
}
```

---

## 2. Get Application Progression Funnel
- **Method**: `GET /funnel`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "candidateId": 42,
    "timeWindow": "Last 90 Days",
    "totalApplications": 24,
    "stages": [
      {
        "stageKey": "APPLIED",
        "stageLabel": "Applications Submitted",
        "order": 1,
        "count": 24,
        "percentageOfTotal": 100.0,
        "conversionFromPrevious": 100.0,
        "dropOffCount": 0
      },
      {
        "stageKey": "SCREENING",
        "stageLabel": "Screening & Review",
        "order": 2,
        "count": 17,
        "percentageOfTotal": 70.8,
        "conversionFromPrevious": 70.8,
        "dropOffCount": 7
      },
      {
        "stageKey": "INTERVIEW",
        "stageLabel": "Interview Rounds",
        "order": 3,
        "count": 7,
        "percentageOfTotal": 29.2,
        "conversionFromPrevious": 41.2,
        "dropOffCount": 10
      },
      {
        "stageKey": "OFFER",
        "stageLabel": "Formal Job Offers",
        "order": 4,
        "count": 1,
        "percentageOfTotal": 4.2,
        "conversionFromPrevious": 14.3,
        "dropOffCount": 6
      },
      {
        "stageKey": "HIRED",
        "stageLabel": "Offer Accepted / Hired",
        "order": 5,
        "count": 0,
        "percentageOfTotal": 0.0,
        "conversionFromPrevious": 0.0,
        "dropOffCount": 1
      }
    ],
    "overallFunnelConversionRate": 0.0,
    "keyStageDropOff": "INTERVIEW",
    "calculatedAt": "2026-10-30T00:15:00",
    "calculationExplanation": "Conversion rates represent progression through successive hiring milestones."
  }
}
```

---

## 3. Get Interview Breakdown
- **Method**: `GET /interviews`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "candidateId": 42,
    "totalInterviews": 5,
    "completedInterviews": 4,
    "scheduledUpcoming": 1,
    "cancelledInterviews": 0,
    "completionRate": 100.0,
    "avgDurationMinutes": 48.0,
    "roundBreakdown": {
      "TECHNICAL": 3,
      "HR_ROUND": 1,
      "SYSTEM_DESIGN": 1
    },
    "formatBreakdown": {
      "VIDEO": 4,
      "ONSITE": 1
    },
    "totalPracticeSessionsLogged": 8,
    "totalPracticeMinutesLogged": 240
  }
}
```

---

## 4. Get Response Time Metrics
- **Method**: `GET /response-times`
- **Response**: `200 OK`
```json
{
  "success": true,
  "data": {
    "candidateId": 42,
    "totalApplicationsSampled": 24,
    "applicationsWithResponse": 17,
    "applicationsAwaitingResponse": 7,
    "avgDaysToFirstResponse": 4.2,
    "medianDaysToFirstResponse": 3.0,
    "minDaysToFirstResponse": 0.8,
    "maxDaysToFirstResponse": 14.5,
    "avgDaysToFirstInterview": 8.5,
    "avgDaysToFinalDecision": 14.1,
    "responseTimeBuckets": {
      "UNDER_3_DAYS": 8,
      "DAYS_3_TO_7": 6,
      "DAYS_8_TO_14": 3,
      "DAYS_15_TO_30": 0,
      "OVER_30_DAYS": 0
    }
  }
}
```

---

## 5. Get Monthly Time Series
- **Method**: `GET /time-series?lookbackMonths=6`
- **Response**: `200 OK` (Array of monthly points)

---

## 6. Compare Historical Periods
- **Method**: `GET /comparison?periodA=CURRENT_MONTH&periodB=PREVIOUS_MONTH`
- **Entitlement**: Requires `CANDIDATE_CAREER_ANALYTICS_ADVANCED` (Pro / Premium). Returns `403 Forbidden` for Free users.
- **Response**: `200 OK`

---

## 7. Paginated Stage Drill-Down
- **Method**: `GET /drill-down?stageOrStatus=SCREENING&page=0&size=10`
- **Response**: `200 OK`

---

## 8. Export CSV
- **Method**: `GET /export/csv?window=LAST_90_DAYS`
- **Entitlement**: Requires `CANDIDATE_CAREER_ANALYTICS_ADVANCED`. Returns `403 Forbidden` for Free users.
- **Response**: `200 OK` with `Content-Type: text/csv; charset=UTF-8` and RFC 4180 sanitization.

---

## 9. Get & Update Preferences
- **Method**: `GET /preferences`
- **Method**: `PUT /preferences`
  - Body: `{ "defaultPeriod": "LAST_30_DAYS", "targetApplicationsMonthly": 15, "targetInterviewsMonthly": 4 }`
  - Response: `200 OK`

