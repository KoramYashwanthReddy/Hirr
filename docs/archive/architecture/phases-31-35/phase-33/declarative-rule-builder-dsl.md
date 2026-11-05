# Module 33 — Declarative Rule Builder & Condition DSL

## 1. Domain-Specific Language (DSL) Specification
The HirrApp Automation Rule Builder uses a structured, declarative JSON DSL for specifying filtering conditions. This design completely avoids arbitrary script engines (such as Groovy, JavaScript eval, or SpEL) to ensure zero attack surface for code injection.

### JSON Structure
Conditions can be authored either as an array of clauses or as an object containing a `conditions` array:
```json
[
  {
    "field": "matchScore",
    "operator": "GREATER_THAN",
    "value": "85"
  },
  {
    "field": "stage",
    "operator": "EQUALS",
    "value": "SCREENING"
  }
]
```

Or nested with logical operators:
```json
{
  "operator": "AND",
  "conditions": [
    {
      "field": "status",
      "operator": "IN",
      "value": "SUBMITTED,SHORTLISTED"
    },
    {
      "field": "score",
      "operator": "GREATER_THAN",
      "value": "75"
    }
  ]
}
```

## 2. Whitelisted Operators
- `EQUALS`: Exact case-insensitive string equality or numerical equality.
- `NOT_EQUALS`: Negated equality check.
- `GREATER_THAN`: Strict numerical comparison (`actual > expected`).
- `GREATER_THAN_OR_EQUAL`: Numerical comparison (`actual >= expected`).
- `LESS_THAN`: Strict numerical comparison (`actual < expected`).
- `LESS_THAN_OR_EQUAL`: Numerical comparison (`actual <= expected`).
- `CONTAINS`: Substring matching (case-insensitive) or collection membership.
- `IN`: Comma-separated list membership check.
- `IS_NULL`: Checks if the payload field is absent or null.
- `IS_NOT_NULL`: Checks if the payload field is present and non-null.

## 3. Whitelisted Fields
Only approved fields from verified recruitment domain models are evaluated:
`status`, `newStatus`, `previousStatus`, `round`, `interviewType`, `company`, `jobTitle`, `applicationId`, `interviewId`, `eventId`, `title`, `calendarId`, `companyId`, `eventType`, `isAllDay`, `meetingMode`, `meetingProvider`, `participantRole`, `rsvpStatus`, `priority`, `durationMinutes`, `location`, `interviewStatus`, `jobId`, `jobStatus`, `recruiterId`, `assignedRecruiterId`, `candidateId`, `actor`, `score`, `matchScore`, `stage`, `evaluationResult`, `recommendationId`, `findingType`, `severity`.

## 4. Input Validation & Defense-in-Depth
1. **Size Limit:** Conditions JSON string must not exceed 16 KB (16,384 bytes).
2. **Clause Limit:** At most 10 conditions can be chained in a single automation rule.
3. **Secret Scrubbing:** Action configurations are inspected recursively; any JSON keys matching `secret`, `password`, `token`, `authorization`, `apikey`, or `accesskey` are rejected immediately.

