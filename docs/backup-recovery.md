# Backup & Disaster Recovery Guide

## PostgreSQL Backup
```bash
pg_dump -U postgres -h localhost -d hyrrapp -F c -b -v -f hyrrapp_backup_$(date +%Y%m%d_%H%M%S).dump
```

## PostgreSQL Restore
```bash
pg_restore -U postgres -h localhost -d hyrrapp -v hyrrapp_backup_20260902_120000.dump
```