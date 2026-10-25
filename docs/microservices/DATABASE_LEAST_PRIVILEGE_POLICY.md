# Database Least Privilege Policy

## Role-Based Access Control, Credential Isolation & Service Data Boundaries

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  

---

### 1. Role Definitions & Permissions Matrix

| Role | Target Database | Allowed Permissions | Prohibited Operations | Usage Scope |
|---|---|---|---|---|
| `hyrrapp_notif_user` | `hyrrapp_notification` | `SELECT, INSERT, UPDATE, DELETE` on owned tables; `USAGE` on sequences | `CREATE, DROP, ALTER`, cross-database access | Notification Service runtime |
| `hyrrapp_bill_user` | `hyrrapp_billing` | `SELECT, INSERT, UPDATE, DELETE` on owned tables; `USAGE` on sequences | `CREATE, DROP, ALTER`, cross-database access | Billing Service runtime |
| `hyrrapp_migration_user` | Target database | `CREATE, ALTER, INDEX, SELECT, INSERT, UPDATE` | Superuser privileges, `DROP DATABASE` | CI/CD pipeline migration execution |
| `hyrrapp_readonly_user` | Target database | `SELECT` only on analytics views | `INSERT, UPDATE, DELETE, DDL` | BI reporting and read replicas |
