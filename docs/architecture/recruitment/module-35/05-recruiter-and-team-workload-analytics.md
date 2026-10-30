# Recruiter and Team Workload Analytics

## 1. Operational Workload Balance

Module 35 surfaces operational visibility into recruiter assignments, capacity, and active pipeline pressure.

```
RecruiterOperationalAnalyticsDto
├── totalActiveRecruiters
├── unreviewedApplicationsCount
├── overdueInterviewEvaluationsCount
├── staleOffersCount
├── pipelineAging: { under7Days, 7To14Days, 14To30Days, over30Days }
└── recruiterWorkloads: [
      {
        recruiterId,
        recruiterName,
        assignedJobsCount,
        activeApplicationsCount,
        pendingReviewsCount
      }
    ]
```

## 2. Workload Metrics per Recruiter

- **Assigned Jobs**: Distinct open job postings assigned to the recruiter.
- **Active Applications**: In-flight candidates (`status.isActive() == true`) under recruiter ownership.
- **Pending Reviews**: Applications in initial `APPLIED` status awaiting initial screening.

## 3. SLA Alerts and Friction Indicators

1. **Unreviewed Backlog**: Applications unreviewed for $> 48$ hours.
2. **Overdue Scorecards**: Completed interviews with no scorecard submitted after $> 24$ hours.
3. **Stale Offers**: Offers delivered to candidates with no response after $> 7$ days.

