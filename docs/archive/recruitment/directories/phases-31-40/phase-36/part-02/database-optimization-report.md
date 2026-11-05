# Database Optimization Report

## 1. Query Analysis & Missing Indexes

During query execution audits on PostgreSQL 16, sequential scans were observed on date-range queries:

1. **`job_applications` Funnel Query**:
   - Query: `SELECT a FROM JobApplication a WHERE a.companyId = :id AND a.createdAt BETWEEN :start AND :end`
   - Problem: Existing index covered only `(company_id, status)` or `(created_at DESC)` individually. Filtering by company and date range required bitmap index intersections or heap scans.
   - Solution: Added `idx_job_applications_comp_created ON job_applications (company_id, created_at DESC)`.
2. **`interviews` Scheduled Lookups**:
   - Query: `SELECT i FROM Interview i WHERE i.companyId = :id AND i.scheduledAt BETWEEN :start AND :end`
   - Solution: Added `idx_interviews_comp_sched ON interviews (company_id, scheduled_at ASC)`.
3. **`job_offers` Pipeline Status & Velocity**:
   - Query: `SELECT o FROM JobOffer o WHERE o.companyId = :id AND o.status = :status`
   - Solution: Added `idx_job_offers_comp_status ON job_offers (company_id, status)` and `idx_job_offers_comp_created ON job_offers (company_id, created_at DESC)`.
4. **`interview_evaluations` Scorecard Lookups**:
   - Solution: Added `idx_interview_evaluations_submitted ON interview_evaluations (interview_id, submitted_at DESC)`.

## 2. Migration Artifacts
- **Manual Migration**: `src/main/resources/db/manual/V109_1__recruitment_caching_and_performance_optimization.sql`
- **Master Schema**: Appended Section 99 to `src/main/resources/schema.sql`.

