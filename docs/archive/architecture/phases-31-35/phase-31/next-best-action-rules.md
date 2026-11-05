# Module 31 — Next-Best-Action Rules

## 1. Overview

The Next-Best-Action (NBA) engine coordinates operational guidance across two distinct user groups:
1. **Candidates & Job Seekers**: Guiding candidates toward profile optimization, upcoming interview preparation, and time-sensitive offer responses.
2. **Recruiters & Hiring Teams**: Driving recruiter productivity, resolving recruitment bottlenecks, and reminding interviewers to submit scorecards.

---

## 2. Candidate Next-Action Rules

Candidate next-best actions are evaluated deterministically in `CandidateCareerInsightsServiceImpl.getCandidateNextActions()`:

| Rule ID | Action Type | Priority | Preconditions & Trigger | Recommended Action | Target URL |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `ACT-OFFER-{id}` | `RESPOND_TO_OFFER` | `URGENT` | Candidate has a formal job offer in `EXTENDED` or `NEGOTIATION_IN_PROGRESS` status. | Review compensation package and accept or decline before deadline. | `/app/user/offers/{id}` |
| `ACT-INTERVIEW-{id}` | `REVIEW_UPCOMING_INTERVIEW` | `HIGH` | Candidate has an interview in `SCHEDULED` status with `scheduled_at > NOW()`. | Review interview round requirements, agenda, and interviewer background. | `/app/user/interviews/{id}` |
| `ACT-PROFILE-{id}` | `COMPLETE_PROFILE` | `MEDIUM` | Candidate `user_profiles.headline` or `about_summary` is null or empty. | Add professional headline and summary to boost visibility. | `/app/user/profile` |
| `ACT-SKILLS-{id}` | `UPDATE_SKILLS_OR_PREFERENCES` | `LOW` | Candidate has fewer than 3 skills in `user_skills`. | Register top technical and soft skills to unlock matching. | `/app/user/skills` |

---

## 3. Recruiter Next-Action Rules

Recruiter next actions are managed by `HiringActionRecommendationServiceImpl` and exposed through `NextBestActionEngineImpl`:

| Rule ID | Action Category | Priority | Preconditions & Trigger | Recommended Action | Entitlement Required |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `REC-APP-REVIEW` | `APPLICATION_REVIEW` | `HIGH` | Unreviewed applications in `APPLIED` / `SCREENING` for $> 3$ business days. | Review candidate resume and advance or reject application. | `APPLICATION_PIPELINE` |
| `REC-SCORECARD-DUE` | `INTERVIEW_FEEDBACK` | `URGENT` | Interview round completed $> 24$ hours ago without submitted scorecard. | Submit interviewer evaluation scorecard to unblock hiring decision. | `INTERVIEW_EVALUATION_SCORECARDS` |
| `REC-SCHEDULE-DUE` | `INTERVIEW_SCHEDULING` | `HIGH` | Application moved to `INTERVIEW` stage without any scheduled interview. | Schedule interview round with hiring manager and candidate. | `INTERVIEW_SCHEDULING` |
| `REC-DECISION-DUE` | `CANDIDATE_EVALUATION` | `URGENT` | All interview scorecards submitted; final hiring decision pending $> 48$ hours. | Record hiring decision (Offer, Reject, or Hold). | `HIRING_DECISION_WORKFLOW` |
| `REC-OFFER-FOLLOWUP` | `OFFER_FOLLOW_UP` | `HIGH` | Formal offer in `EXTENDED` status for $> 5$ days without candidate response. | Follow up with candidate regarding offer terms and questions. | `OFFER_MANAGEMENT` |

---

## 4. Prioritization & Suppression Logic

### Priority Ordering
Actions are strictly ordered by priority:
$$\text{URGENT} \succ \text{HIGH} \succ \text{MEDIUM} \succ \text{LOW}$$

Within the same priority tier, actions are sorted chronologically by impending deadline or creation timestamp.

### Dismissal & Suppression
- If a recruiter or candidate explicitly dismisses an action via `RecommendationFeedbackService` (`FeedbackType.DISMISS` or `FeedbackType.NOT_INTERESTED`), the recommendation is suppressed for that user for a configurable suppression window (default: 14 days).
- Completed actions (e.g. scorecard submitted, offer accepted) are evicted immediately from Redis caches and database recommendation views.

