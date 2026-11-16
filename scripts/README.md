# Repository scripts

Scripts are grouped by the task they perform. Run commands from the repository root unless the script says otherwise.

| Folder | Purpose |
| --- | --- |
| `audit/` | Secret and business-data scans, structure validation, and the PowerShell validation wrapper. |
| `backup/` | Full database backup entry points. |
| `database/` | Database and migration maintenance utilities. Review the target files before running these scripts. |
| `recovery/` | Database restore and integrity verification procedures. |
| `services/` | Microservice provisioning and template validation. |
| `testing/` | Deployment smoke-test runners. |

The CI pipeline invokes `audit/scan_secrets.py` and `testing/smoke-test.mjs`. Backup and recovery commands can modify or replace database artifacts; use them only with the intended environment and paths.

