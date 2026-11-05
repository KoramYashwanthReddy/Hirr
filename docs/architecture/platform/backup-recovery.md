# Backup & Disaster Recovery Guide

## PostgreSQL Backup Procedures

### Full Database Backup (Binary Format)
Execute a consistent snapshot backup of the `hyrrapp` PostgreSQL database:
```bash
pg_dump -U postgres -h localhost -d hyrrapp -F c -b -v -f hyrrapp_backup_$(date +%Y%m%d_%H%M%S).dump
```

### Table-Specific Archival (Calendar & Recruitment)
To archive calendar and interview subsystems prior to major operational maintenance:
```bash
pg_dump -U postgres -h localhost -d hyrrapp \
  -t calendars -t calendar_events -t calendar_participants \
  -t calendar_permissions -t calendar_reminders -t calendar_connections \
  -t external_calendar_events -t calendar_sync_history \
  -t interviews -t job_applications \
  -F c -b -v -f hyrrapp_calendar_backup_$(date +%Y%m%d_%H%M%S).dump
```

## Restoration & Recovery Procedures

### Full Database Restoration
```bash
pg_restore -U postgres -h localhost -d hyrrapp -v --clean --if-exists hyrrapp_backup_20261016_120000.dump
```

### Transactional & Cross-Module Consistency Verification
Following database restoration, verify relational integrity across recruitment and calendar records:
1. Verify foreign key consistency between `interviews.calendar_event_id` and `calendar_events.id`:
   ```sql
   SELECT i.id AS interview_id, i.calendar_event_id 
   FROM interviews i 
   LEFT JOIN calendar_events e ON i.calendar_event_id = e.id 
   WHERE i.calendar_event_id IS NOT NULL AND e.id IS NULL;
   ```
   *(Expected result: 0 rows)*

2. Verify pending reminder sanity:
   ```sql
   SELECT status, COUNT(*) FROM calendar_reminders GROUP BY status;
   ```
   Reset any stale `PROCESSING` rows left over from the snapshot to `RETRY_PENDING`:
   ```sql
   UPDATE calendar_reminders 
   SET status = 'RETRY_PENDING', next_retry_at = CURRENT_TIMESTAMP 
   WHERE status = 'PROCESSING';
   ```

## Schema Migration Rollback Policy
- Migrations `V29_1` through `V37_1` are strictly backward-compatible and additive (using `ADD COLUMN IF NOT EXISTS`, `CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`).
- Do not run destructive `DROP TABLE` operations on production.
- If a release rollback is required, rollback the application container image to the previous release. The additive schema remains compatible with earlier application builds without requiring database schema reversal.