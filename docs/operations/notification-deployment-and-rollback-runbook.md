# Notification Microservice Deployment & Rollback Runbook

## 1. Overview & Purpose
This runbook defines the standard operating procedures (SOP) for deploying, verifying, monitoring, and rolling back the **HirrApp Notification & Delivery Microservice** (`hyrrapp-notification-service`) in staging and production environments.

## 2. Pre-Deployment Prerequisites
1. **Target Infrastructure Verification**:
   - PostgreSQL 16 cluster accessible on port **5432**; verified network reachability.
   - Redis 7 cluster accessible on port **6379**.
   - Edge Gateway (`hyrrapp-gateway`) active and routing `/api/notifications/**` to port 8082.
2. **Secrets & Environment Variables Configured**:
   - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
   - `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`
   - `HYRRAPP_JWT_SECRET` (minimum 32 bytes)
   - `HYRRAPP_INTERNAL_SERVICE_KEY`
   - `EMAIL_PROVIDER_API_KEY` (production SendGrid/SES key)
3. **Artifact Availability**:
   - Pre-built container image: `hyrrapp/notification-service:<VERSION>` verified and signed in container registry.

## 3. Deployment Procedure (Rolling Update)

### Step 1: Drain In-Flight Notifications (Optional for maintenance windows)
If deploying during a scheduled maintenance window or major schema upgrade:
```bash
# Transition recovery mode to DRAINING via Admin API
curl -X POST "https://gateway.hyrrapp.com/api/admin/observability/recovery/mode?mode=DRAINING&actor=SRE_DEPLOYER&reason=Pre-deployment-drain" \
  -H "Authorization: Bearer $SUPERADMIN_TOKEN"
```

### Step 2: Apply Kubernetes Rolling Update
```bash
# Apply versioned image deployment
kubectl set image deployment/notification-service notification-service=hyrrapp/notification-service:${TARGET_VERSION} -n hyrrapp

# Monitor rollout status
kubectl rollout status deployment/notification-service -n hyrrapp --timeout=180s
```

### Step 3: Verify Pod Health & Probes
```bash
# Check pod readiness and logs
kubectl get pods -l app=notification-service -n hyrrapp
kubectl logs -l app=notification-service -n hyrrapp --tail=50 -f
```

### Step 4: Smoke Test & Sanity Validation
```bash
# Query health endpoint
curl -f https://gateway.hyrrapp.com/api/notifications/unread-count \
  -H "Authorization: Bearer $SMOKE_TEST_USER_TOKEN"

# Verify recovery status is NORMAL
curl -f https://gateway.hyrrapp.com/api/admin/observability/recovery/status \
  -H "Authorization: Bearer $SUPERADMIN_TOKEN"
```

## 4. Rollback Criteria & Procedure

### 4.1 Trigger Conditions for Immediate Rollback
* Deployment rollout fails to achieve readiness within 180 seconds.
* CrashLoopBackOff detected on notification service pods.
* Endpoint HTTP 5xx error rate exceeds 1.0% over a 2-minute rolling window.
* Database connection pool exhaustion alerts fire on PostgreSQL.
* Persistent latency spikes (p95 > 1,000 ms) observed in Prometheus metrics.

### 4.2 Rollback Steps
```bash
# Step 1: Immediately revert Kubernetes deployment to previous revision
kubectl rollout undo deployment/notification-service -n hyrrapp

# Step 2: Track rollback completion
kubectl rollout status deployment/notification-service -n hyrrapp --timeout=120s

# Step 3: Trigger safe cache sanitization if cache format changed
curl -X POST "https://gateway.hyrrapp.com/api/admin/observability/recovery/sanitize-cache" \
  -H "Authorization: Bearer $SUPERADMIN_TOKEN"

# Step 4: Post-rollback delivery reconciliation
curl -X POST "https://gateway.hyrrapp.com/api/admin/observability/recovery/reconcile-deliveries?batchSize=100&lookbackMinutes=30" \
  -H "Authorization: Bearer $SUPERADMIN_TOKEN"
```

## 5. Escalation Contacts
- **Primary SRE On-Call**: SRE Platform Team
- **Engineering Lead**: Notification Microservices Lead Architect
- **Incident Channel**: `#incident-notification-service`

