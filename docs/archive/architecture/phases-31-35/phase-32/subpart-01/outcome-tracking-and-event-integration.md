# Module 32: Outcome Tracking & Event Integration Architecture

## 1. Overview & Correlation vs. Causation Principle

A primary engineering requirement of Module 32 is tracking verifiable recruitment outcomes (applications, interview completions, offer responses) *without confusing correlation with causation*.

### Architectural Rules
- An application or interview occurring after a recommendation is recorded as an *attributed outcome*, not causal proof that the recommendation was solely responsible.
- Outcome coverage measures the percentage of recommendation impressions followed by observable workflow progression.
- Lack of an immediate outcome must not be treated as a recommendation failure.

```mermaid
sequenceDiagram
    autonumber
    actor Candidate
    participant RecFeed as Recommendation Feed
    participant Tracking as Recommendation Tracking
    participant AppService as Application Service
    participant GovService as Module 32 Governance

    Candidate->>RecFeed: Request Job Recommendations
    RecFeed->>Tracking: Record Impression (TrackingId: TRK-101)
    RecFeed-->>Candidate: Return 10 Deterministic Matches
    Candidate->>RecFeed: Submit Feedback (HELPFUL)
    RecFeed->>GovService: Record Feedback (TRK-101)
    Candidate->>AppService: Submit Job Application
    AppService->>Tracking: Record Activity (JOB_APPLICATION_SUBMITTED)
    AppService->>GovService: Update Outcome Attribution (TRK-101 -> Actioned)
    GovService->>GovService: Update Action Rate & Conversion Metric
```

---

## 2. Supported Domain Events & Activity Signals

Module 32 aggregates interaction signals from `RecommendationActivityRepository` and `RecommendationFeedbackRepository`:

| Activity Signal | Source | Evaluated Outcome Metric |
| :--- | :--- | :--- |
| `JOB_RECOMMENDATION_CLICKED` | Candidate Feed Interaction | Click-Through Rate (CTR) |
| `JOB_SAVED` | Candidate Bookmark Action | Save Rate |
| `JOB_APPLICATION_SUBMITTED` | Job Application Service | Action Rate / Conversion Rate |
| `INTERVIEW_CONFIRMED` | Interview Scheduling Service | Workflow Completion Rate |
| `OFFER_ACCEPTED` | Offer Negotiation Service | Downstream Hire Attribution |
| `FEEDBACK_DISMISSED` | Candidate / Recruiter Action | Dismissal Rate |

---

## 3. Idempotency & Duplicate Delivery Protection

1. **Impression Idempotency**: `RecommendationImpression` uses `(userId, idempotencyKey)` unique index to guarantee that duplicate delivery does not artificially inflate impressions.
2. **Activity Idempotency**: `RecommendationActivity` enforces `(userId, idempotencyKey)` uniqueness, discarding redundant network retries.
3. **Evaluation Run Idempotency**: Each evaluation run generates a deterministic execution UUID (`EVAL-XXXXXXXX`) tied to an immutable window snapshot.

---

## 4. Stale Recommendation Detection

Recommendations become stale when underlying recruitment conditions change between delivery and evaluation:
1. **Job Closed**: The target job posting status changed to `CLOSED`, `ARCHIVED`, or `FILLED`.
2. **Application Already Exists**: Candidate submitted an application through an alternative channel.
3. **Expired Requisition**: Target requisition passed its closing deadline.

Stale recommendations are calculated as:
$$\text{Stale Rate} = \frac{\text{Impressions targeting inactive/closed jobs}}{\text{Total eligible impressions}} \times 100\%$$

If Stale Rate exceeds 15.0%, Module 32 triggers a `HIGH` severity finding (`STALE_RATE_EXCEEDED`) requiring cache invalidation review.

