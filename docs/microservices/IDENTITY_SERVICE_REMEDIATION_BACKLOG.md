# MODULE 27 — REMEDIATION BACKLOG

**Module:** 27 — Identity Service Extraction
**Status:** All Critical Path Items Resolved (PASS)

---

## 1. Identified Follow-up Items for Downstream Modules

| Item ID | Category | Description | Severity | Target Module |
|:---|:---|:---|:---:|:---:|
| REM-27-01 | Profile Extraction | Extract candidate headlines, bios, skills, and resumes from monolithic `users` into `hyrrapp-profile-service`. | High | Module 28 |
| REM-27-02 | Traffic Cutover | Switch gateway default `/api/auth/**` route target from `core` to `identity` once Profile Service is ready. | High | Module 29 |
| REM-27-03 | Database Migration | Execute Flyway/Liquibase schema migrations against isolated staging PostgreSQL database to populate `users` table. | Medium | Module 29 |
| REM-27-04 | Distributed Outbox | Wire Kafka transactional outbox for identity domain events once Kafka cluster extraction is completed. | Low | Module 30 |\n