# MODULE 51 — KUBERNETES DEPLOYMENT RUNBOOK

## 1. Pre-Deployment Validation

Before applying manifests or releasing new versions to a cluster:
1. Verify manifest validity via dry-run:
   ```bash
   kubectl apply -k deploy/k8s --dry-run=client
   ```
2. Run automated manifest and security verification tests:
   ```powershell
   .\mvnw.cmd test "-Dtest=Module51KubernetesOrchestrationTest"
   ```
3. Confirm that no manifest connects to or targets host port 5432.

---

## 2. Release Rollout Procedure

### Step 1: Pre-Deployment Schema Verification
Deploy and execute the pre-deployment migration Job:
```bash
kubectl apply -f deploy/k8s/10-migration-job.yaml
kubectl wait --for=condition=complete job/hirrapp-schema-migration -n hirrapp --timeout=120s
```

### Step 2: Apply Kustomize Bundle
```bash
kubectl apply -k deploy/k8s
```

### Step 3: Monitor Rolling Update Status
```bash
kubectl rollout status deployment/hirrapp-backend -n hirrapp --timeout=180s
```

### Step 4: Verify Health and Readiness
Verify that all replicas report `Running` and both probes pass:
```bash
kubectl get pods -n hirrapp -l app.kubernetes.io/name=hirrapp-backend
kubectl get endpoints hirrapp-backend-svc -n hirrapp
```

### Step 5: Execute Post-Deployment Smoke Tests
Execute the smoke test runner through port-forward or ingress:
```bash
node scripts/smoke-test.mjs --target=http://hirrapp.example.com --timeout=10000 --retries=3
```

---

## 3. Failure Detection & Emergency Recovery

### Symptom: `CrashLoopBackOff` or Startup Probe Failures
- Inspect pod logs:
  ```bash
  kubectl logs -n hirrapp -l app.kubernetes.io/name=hirrapp-backend --tail=100 -f
  ```
- If database connectivity fails, check PostgreSQL service reachability on port 5433.

### Rollback Command
If the rollout fails or error rates increase:
```bash
kubectl rollout undo deployment/hirrapp-backend -n hirrapp
kubectl rollout status deployment/hirrapp-backend -n hirrapp
```
The PodDisruptionBudget (`hirrapp-backend-pdb`) guarantees that at least 1 healthy replica remains available during rollout and rollback transitions.
