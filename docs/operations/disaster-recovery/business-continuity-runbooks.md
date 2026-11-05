# HirrApp Business Continuity Runbooks & Disaster Scenario Matrix

## 1. Disaster Scenario Matrix

| Scenario | Detection Signals | Immediate Containment | Authoritative Recovery Action | Post-Recovery Validation | Responsible Operational Role |
|---|---|---|---|---|---|
| **Database Corruption** | PostgreSQL WAL replay error, panic logs, broken page checksums | Terminate incoming API writes; switch Kubernetes Ingress to maintenance mode | Restore latest verified snapshot to isolated sandbox; replay WAL; cutover | Relational integrity queries, outbox status reset, smoke test suite | Principal Reliability Engineer / DBA |
| **Accidental Data Deletion** | Audit log alerts, user support tickets, sudden DROP/DELETE spikes | Freeze automated backup pruning immediately | Execute Point-in-Time Recovery (PITR) targeting timestamp `T - 1 min` | Verify restored entity counts; reconcile table foreign keys | SRE Lead / Application Architect |
| **Document Store Outage** | 500 errors on `/api/v1/profile/documents`, PVC mount failures | Fallback to local temporary buffer; queue document uploads | Restore document storage volume from latest tar/zip archive; verify checksums | File existence check against `user_documents.storage_reference` | Platform / Storage Engineer |
| **Lost Configuration / Bad Deployment** | CrashLoopBackOff on pods, missing environment variables | Rollback deployment: `kubectl rollout undo deployment/hirrapp-backend` | Re-apply version-controlled ConfigMaps from Git repository | Actuator health probes `/actuator/health/readiness` return UP | DevOps / Release Engineer |
| **Redis Cache Failure** | Connection refused to `redis:6379`, latency degradation | Application automatically degrades to database reads | Restart Redis deployment; run cache warming worker | Rate limiting verification, Redis PING probe returns PONG | Infrastructure Engineer |
| **Kafka Broker Disruption** | Producer buffer full warnings, consumer lag spikes | Outbox Relay queues messages locally in PostgreSQL `transactional_outbox` | Recover Kafka cluster; verify consumer group offsets; resume outbox relay | Outbox message processing rate returns to baseline | Distributed Systems Engineer |
| **Search Index Corruption** | Elasticsearch HTTP 500, mismatch between DB and search results | Divert job/candidate search queries to PostgreSQL fallback | Trigger asynchronous background reindex via `/api/v1/jobs/search/reindex` | Compare document counts between database and index | Search & Indexing Engineer |
| **Regional Cloud Outage** | Cloud availability zone unresponsive, network unreachable | Activate secondary standby region via global DNS routing (Route53 / Cloudflare) | Restore latest off-site GFS backup to secondary region; boot backend pods | End-to-end integration smoke test suite | Principal Enterprise Architect |
| **Compromised Credentials** | Unauthorized administrative actions, anomaly detection alert | Revoke active JWT signing key; invalidate all active user sessions | Rotate database passwords, JWT secrets, and API keys via Vault / K8s Secrets | Verify unauthorized tokens rejected with 401 Unauthorized | Application Security Engineer |
| **Corrupted Backup Artifact** | SHA-256 checksum mismatch during pre-restore verification | Quarantine corrupted archive; alert on-call SRE | Select preceding valid daily snapshot (`T - 24h`) from GFS archive | Run `RestoreGuardrails.validateArtifactIntegrity()` | Backup Operator / SRE |

---

## 2. Standardized Actionable Runbooks

### Runbook 1: PostgreSQL Database Corruption or Loss

* **Symptoms**:
  - PostgreSQL container logs report `PANIC: could not locate a valid checkpoint record` or `invalid page in block`.
  - Spring Boot application reports `PSQLException: Connection refused` or `FATAL: database system is in recovery mode`.
* **Preconditions**:
  - Valid backup manifest available in `./data/backups/`.
  - Destination database confirmed on non-protected port (e.g., port 5433).
* **Execution Procedure**:
  1. Set Ingress maintenance page:
     ```bash
     kubectl scale deployment/hirrapp-backend --replicas=0 -n hirrapp
     ```
  2. Verify backup candidate integrity:
     ```powershell
     .\scripts\recovery\restore-database.ps1 -BackupDir "./data/backups/latest" -TargetHost "db.internal" -TargetPort 5433 -TargetDb "hyrrapp_restored" -IsolatedConfirmation
     ```
  3. Execute relational integrity queries:
     ```powershell
     .\scripts\recovery\verify-integrity.ps1 -TargetHost "db.internal" -TargetPort 5433 -TargetDb "hyrrapp_restored"
     ```
  4. Update Kubernetes ConfigMap `hirrapp-backend-config` to target `hyrrapp_restored`.
  5. Restart backend application pods and verify health:
     ```bash
     kubectl scale deployment/hirrapp-backend --replicas=2 -n hirrapp
     kubectl rollout status deployment/hirrapp-backend -n hirrapp
     ```
* **Rollback Criteria**: If post-restore integrity checks report > 0 orphaned foreign keys, abort cutover, quarantine database, and escalate to Principal DBA.

---

### Runbook 2: Accidental Data Deletion (PITR)

* **Symptoms**: Critical records deleted (e.g., recruiter accidentally deletes live job postings or applications).
* **Preconditions**: Base physical backup and continuous WAL archive files available.
* **Execution Procedure**:
  1. Determine exact timestamp of the destructive incident from audit logs (e.g. `2026-10-25 14:15:00 UTC`).
  2. Provision recovery target database on isolated port 5433.
  3. Configure `recovery_target_time = '2026-10-25 14:14:30 UTC'`.
  4. Execute point-in-time recovery to reconstruct state immediately preceding deletion.
  5. Export affected rows from the restored instance using logical dump.
  6. Re-insert missing records into primary database using transactional upsert scripts.
* **Validation**: Candidate applications and job records display in recruiter dashboard with intact application histories.

---

### Runbook 3: Document & Resume Storage Recovery

* **Symptoms**: File download requests return HTTP 404; resume previews fail in hiring manager portal.
* **Execution Procedure**:
  1. Inspect persistent volume mount:
     ```bash
     kubectl describe pvc hirrapp-storage-pvc -n hirrapp
     ```
  2. Retrieve latest synchronized document archive:
     ```bash
     tar -xzf ./data/backups/backup-latest/documents.tar.gz -C /app/data/storage
     ```
  3. Reconcile storage references:
     Run internal document validation script matching file system paths against `user_documents.storage_reference`.
* **Validation**: All user documents return HTTP 200 with matching SHA-256 checksums.

---

### Runbook 4: Security Incident & Credential Revocation

* **Symptoms**: JWT secret or database credential exposed in public logs or compromised repository.
* **Execution Procedure**:
  1. Generate new 512-bit JWT secret:
     ```bash
     openssl rand -hex 64
     ```
  2. Update Kubernetes secret `hirrapp-backend-secrets`:
     ```bash
     kubectl create secret generic hirrapp-backend-secrets \
       --from-literal=JWT_SECRET="<NEW_SECRET>" \
       --from-literal=DB_PASSWORD="<NEW_PASSWORD>" \
       --dry-run=client -o yaml | kubectl apply -n hirrapp -f -
     ```
  3. Trigger rolling restart of backend pods:
     ```bash
     kubectl rollout restart deployment/hirrapp-backend -n hirrapp
     ```
  4. Invalidate all existing refresh tokens in Redis / database to force re-authentication.
* **Validation**: Older tokens fail verification; new user logins issue tokens signed with rotated key.
