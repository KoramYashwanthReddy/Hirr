# Reporting API Design and Query Contracts

## 1. REST Endpoint Specifications

All endpoints are hosted under `/api/v1/recruitment/analytics` and `/api/recruiter/analytics`.

### A. Funnel Analytics
- **Path**: `GET /api/v1/recruitment/analytics/funnel`
- **Params**: `companyId`, `jobId`, `startDate`, `endDate`
- **Response**: `ApiResponse<RecruitmentFunnelAnalyticsDto>`
- **Fields**: `totalApplications`, `distinctCandidates`, `currentStageCounts`, `historicalStageEntries`, `applicationToScreeningRate`, `screeningToInterviewRate`, `interviewToOfferRate`, `offerToHireRate`, `overallHireConversionRate`, `dropOffRate`.

### B. Offer Analytics
- **Path**: `GET /api/v1/recruitment/analytics/offers`
- **Params**: `companyId`, `startDate`, `endDate`
- **Response**: `ApiResponse<RecruitmentOfferAnalyticsDto>`
- **Fields**: `offersGenerated`, `offersApproved`, `offersDelivered`, `offersAccepted`, `offersRejected`, `offersExpired`, `offersRevisionRequested`, `offersPending`, `acceptanceRate`, `decidedOffersCount`, `compensationMetricsVisible`, `averageAnnualSalary`, `medianAnnualSalary`.

### C. Interview Analytics
- **Path**: `GET /api/v1/recruitment/analytics/interviews`
- **Params**: `companyId`, `jobId`, `startDate`, `endDate`
- **Response**: `ApiResponse<RecruitmentInterviewAnalyticsDto>`
- **Fields**: `interviewsScheduled`, `interviewsCompleted`, `interviewsCancelled`, `interviewsRescheduled`, `interviewsNoShow`, `completionRate`, `roundBreakdown`, `evaluationsSubmitted`, `averageEvaluationScore`, `avgScorecardTurnaroundHours`.

### D. Duration Metrics
- **Path**: `GET /api/v1/recruitment/analytics/durations`
- **Params**: `companyId`, `startDate`, `endDate`
- **Response**: `ApiResponse<RecruitmentDurationMetricsDto>`
- **Fields**: `timeToScreenDays`, `timeToInterviewDays`, `timeToOfferDays`, `timeToHireDays` (each with `mean`, `median`, `p75`, `p90`, `min`, `max`, `sampleSize`).

### E. Operational Analytics
- **Path**: `GET /api/v1/recruitment/analytics/operations`
- **Params**: `companyId`
- **Response**: `ApiResponse<RecruiterOperationalAnalyticsDto>`
- **Fields**: `totalActiveRecruiters`, `unreviewedApplicationsCount`, `overdueInterviewEvaluationsCount`, `staleOffersCount`, `pipelineAging`, `recruiterWorkloads`.

### F. Recruiter Portal Dashboard
- **Path**: `GET /api/recruiter/analytics`
- **Params**: `period` ("7d", "30d", "90d", "12M"), `companyId`
- **Response**: `RecruitmentAnalyticsSummaryDto` with `metrics` and `conversions`.

