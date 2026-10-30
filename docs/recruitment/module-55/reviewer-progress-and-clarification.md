# Module 55 — Reviewer Progress Tracking & Clarification Requests

## 1. Overview

One of the most persistent bottlenecks in enterprise recruitment calibration is missing evaluations or unclear ratings. Module 55 provides real-time visibility into the completion status of every interview panelist, flags missing submissions, and facilitates rapid clarification requests.

---

## 2. Reviewer Progress State Machine

For every scheduled interview panelist, the progress state is computed dynamically based on Module 23 scorecard records:

```
+---------------+
|  NOT_STARTED  | (Interview scheduled, no evaluation draft or submission)
+-------+-------+
        |
        v
+---------------+
|  IN_PROGRESS  | (Draft evaluation exists in Module 23)
+-------+-------+
        |
        v
+---------------+
|   COMPLETED   | (Formal evaluation submitted with score & recommendation)
+-------+-------+
        ^
        | (If panel member requests further context)
        v
+---------------------------+
|  CLARIFICATION_REQUESTED  | (Action item or discussion topic assigned to reviewer)
+---------------------------+
```

---

## 3. Reviewer Progress DTO

```json
{
  "interviewId": 201,
  "roundName": "System Architecture Deep-Dive",
  "reviewerId": 11,
  "reviewerName": "Alice Zhang",
  "progressState": "COMPLETED",
  "overallScore": 4.5,
  "recommendation": "STRONG_HIRE",
  "submittedAt": "2026-10-29T14:30:00Z",
  "hasDisparity": false
}
```

---

## 4. Requesting Clarification

When a calibration participant (recruiter or hiring manager) reviews an evaluation that lacks sufficient evidence or diverges significantly from other panelists:
1. The participant clicks **"Request Clarification"** on the reviewer card.
2. The system allows creating an **Action Item** assigned directly to the reviewer with a specified due date, or initiating a **Discussion Topic** linked to the divergent scorecard criterion.
3. The reviewer's status reflects `CLARIFICATION_REQUESTED` until the assigned item is marked resolved.
