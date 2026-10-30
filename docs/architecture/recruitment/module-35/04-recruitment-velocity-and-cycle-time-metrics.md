# Recruitment Velocity and Cycle Time Metrics

## 1. Velocity Milestones

Cycle times track the latency of candidate movement across milestones:

1. **Time-to-Screen (TTS)**: Hours or days from `application.createdAt` to `application.updatedAt` when entering `SCREENING` or `SHORTLISTED`.
2. **Time-to-Interview (TTI)**: Duration between `application.createdAt` and the earliest scheduled interview.
3. **Time-to-Offer (TTO)**: Duration between `application.createdAt` and initial offer creation in `job_offers`.
4. **Time-to-Hire (TTH)**: Duration from initial application to final hiring confirmation (`FINAL_HIRING_CONFIRMED`).

## 2. Statistical Robustness: Means vs. Percentiles

Recruitment durations are heavily right-skewed by passive candidates, notice periods, or paused requisitions. Arithmetic averages alone give misleading estimates.

Module 35 computes comprehensive percentile distributions:
- **Mean**: Standard arithmetic mean.
- **Median (P50)**: Middle observation; immune to massive outlier delays.
- **75th Percentile (P75)**: Realistic SLA expectation for 3 out of 4 applicants.
- **90th Percentile (P90)**: Tail latency metric identifying systemic process friction.
- **Min / Max & Sample Size**: Contextual bounds for sample validity.

## 3. Empty Sample Resiliency

When no applications have completed a milestone in the selected time window, the percentile calculator returns `0.0` across metrics with `sampleSize = 0`, eliminating `NullPointerException` and division-by-zero errors.

