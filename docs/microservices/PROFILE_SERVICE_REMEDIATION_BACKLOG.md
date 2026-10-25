# MODULE 28 — REMEDIATION BACKLOG

**Module:** 28 of 50
**Status:** Clean — Zero Critical Residual Blockers

---

## 1. Technical Debt & Cutover Items

| Item ID | Priority | Description | Target Module | Mitigation |
|:---|:---|:---|:---|:---|
| REM-28-01 | Low | Repoint Gateway public `/api/profile/**` from core to `profile` | Module 29 | Stage C Gateway Cutover |
| REM-28-02 | Low | Implement Kafka transactional outbox publisher for `profile.events.v1` | Module 29 | Outbox relay integration |
| REM-28-03 | Low | Migrate historical document binary upload to dedicated storage adapter | Module 33 | Document Service extraction |\n