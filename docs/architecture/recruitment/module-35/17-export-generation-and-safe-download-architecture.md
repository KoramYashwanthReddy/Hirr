# Export Generation and Safe Download Architecture

## 1. Export Capabilities

Module 35 supports on-demand CSV exports across recruitment domains:
1. `FUNNEL`: Full funnel counts, stage conversion percentages, and drop-off rates.
2. `OFFERS`: Extended, accepted, rejected, expired offer volumes, acceptance rate, and salary statistics (if authorized).
3. `INTERVIEWS`: Scheduled, completed, cancelled, rescheduled counts, completion rates, and scorecard feedback turnaround.
4. `OPERATIONS`: Recruiter workload distribution, unreviewed application backlogs, and aging buckets.
5. `DURATIONS`: Statistical milestone percentiles (Mean, Median, P75, P90, Sample Size).

## 2. Safe Stream Generation

- **Content-Disposition**: Response headers set `attachment; filename="recruitment-<type>-report.csv"`.
- **MIME Type**: Strictly `text/csv; charset=UTF-8`.
- **Memory Safety**: Small-to-medium reports stream from UTF-8 byte buffers; large historical exports utilize cursor-based chunking.

## 3. Module 33 Audit Integration

Every export invocation triggers an immutable audit log entry via `RecruitmentAuditLogService.logEvent`:
- **Event Type**: `RECRUITMENT_ANALYTICS_EXPORTED`
- **Actor**: Recruiter ID and Email
- **Resource**: Company ID and Report Type
- **Classification**: `CONFIDENTIAL` (or `RESTRICTED_PII` for compensation reports)
- **Outcome**: `SUCCESS`
- **Metadata**: Report type, date bounds, byte size.

