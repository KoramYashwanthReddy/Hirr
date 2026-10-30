# Pipeline Aging and Bottleneck Detection

## 1. Aging Distribution Buckets

Candidate stagnation is a primary driver of candidate drop-off. Module 35 groups all active in-flight applications into standard operational aging buckets:

1. **Under 7 Days (`under7Days`)**: Healthy, fresh applications moving through active triage.
2. **7 to 14 Days (`7To14Days`)**: Standard interview scheduling and coordination phase.
3. **14 to 30 Days (`14To30Days`)**: Warning tier; candidates potentially awaiting delayed feedback.
4. **Over 30 Days (`over30Days`)**: High risk; dormant or blocked requisitions requiring immediate administrative review.

## 2. Terminal Exclusion

Applications in terminal states (`HIRED`, `REJECTED`, `WITHDRAWN`) are automatically excluded from aging buckets, ensuring that completed searches do not skew active operational queues.

## 3. Bottleneck Identification Workflow

1. Filter operational analytics by requisition or recruiter.
2. If `over30Days > 0`, highlight stalled applications in the UI.
3. Cross-reference with `overdueInterviewEvaluationsCount` to determine whether the delay stems from unsubmitted interviewer scorecards or delayed recruiter outreach.

