# Rollback, Disaster Recovery, and Operational Procedures

## 1. Zero-Downtime Rollback Procedure

If caching or index changes need to be reverted:

1. **Disable Redis Caching Instantly**:
   Set environment variable `REDIS_ENABLED=false` or `app.redis.enabled=false`.
   - The application automatically activates `NoOpCacheService` without restart or crashes.
   - All requests seamlessly route directly to PostgreSQL.
2. **Database Migration Reversion (Optional)**:
   The composite indexes added in `V109_1` are strictly non-blocking and additive (`CREATE INDEX IF NOT EXISTS`). They can be dropped online without schema locks:
   ```sql
   DROP INDEX CONCURRENTLY IF EXISTS idx_job_applications_comp_created;
   DROP INDEX CONCURRENTLY IF EXISTS idx_interviews_comp_sched;
   DROP INDEX CONCURRENTLY IF EXISTS idx_job_offers_comp_status;
   DROP INDEX CONCURRENTLY IF EXISTS idx_job_offers_comp_created;
   DROP INDEX CONCURRENTLY IF EXISTS idx_interview_evaluations_submitted;
   ```

## 2. Emergency Cache Flushing

If a bad cache state is detected across tenants:
- Execute non-blocking flush via Redis CLI:
  `redis-cli --scan --pattern "hirr:recruitment:v1:*" | xargs -L 100 redis-cli unlink`
- Or trigger manual tenant reconciliation via the API:
  `POST /api/v1/recruitment/analytics/reconcile?companyId={companyId}`

