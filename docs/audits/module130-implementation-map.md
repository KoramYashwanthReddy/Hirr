# Module 130 business continuity implementation map

This is a static source map for the Modular Monolith. It is not evidence of a successful restore.

| Concern | Repository evidence | Verification limit |
| --- | --- | --- |
| PostgreSQL continuity records | `common.continuity` entities, repositories, service, and `src/main/resources/db/manual/V295_44__business_continuity_recovery_objectives_disaster_recovery_validation.sql` | The manual SQL is historical; the core Flyway baseline and live schema must be checked separately. |
| Tier 0 database outage, Scenario A | Continuity scenario catalog and `BusinessContinuityController` | No isolated restore was executed in this review. |
| Local document storage | `data/documents` is a local file path that requires a separate backup and restore plan. | A database restore alone cannot recover documents or detect orphan file references. Orphan detection and reconciliation are open work. |
| Backup inventory | `ContinuityBackupInventoryRepository` and `BusinessContinuityServiceImpl` | Inventory rows do not prove that an artifact exists or can be restored. |
| Recovery drills | `BusinessContinuityController` and `BusinessContinuityServiceImpl` | The execution endpoint returns unavailable until a real isolated restore executor is connected. |

The older source recorded successful drills from supplied measurements without performing a restore. That behavior has been disabled during Module 65 work. Historical success rows require independent verification.
