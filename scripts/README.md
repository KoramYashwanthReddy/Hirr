# Repository scripts

Scripts are grouped by the task they perform. Run commands from the repository root unless the script says otherwise.

| Folder | Purpose |
| --- | --- |
| `audit/` | Secret and business-data scans, structure validation, and the PowerShell validation wrapper. |
| `backup/` | Full database backup entry points. |
| `database/` | Database inventory, live-stats, and migration maintenance utilities. Review the target files before running these scripts. |
| `iam-inventory/` | IAM discovery and inventory scripts. |
| `recovery/` | Database restore and integrity verification procedures. |
| `security/` | Production certificate management utilities. |
| `services/` | Microservice provisioning and template validation. |
| `testing/` | Deployment smoke-test runners, Node test summarization, and isolated PostgreSQL/Redis test wrappers. |
| `verification/` | Environment verification and production quality gate runners. |

The CI pipeline invokes `audit/scan_secrets.py` and `testing/smoke-test.mjs`. Backup and recovery commands can modify or replace database artifacts; use them only with the intended environment and paths.

