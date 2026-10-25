# MODULE 51 — AUTOSCALING AND CAPACITY PLANNING

## 1. Horizontal Pod Autoscaler (HPA v2) Specification

The HorizontalPodAutoscaler is declared in `deploy/k8s/06-backend-hpa.yaml`:
- **API Version**: `autoscaling/v2`
- **Target**: `Deployment/hirrapp-backend`
- **Replicas Bounds**:
  - `minReplicas`: 2 (ensures high availability across nodes)
  - `maxReplicas`: 10 (caps maximum concurrency to prevent downstream database saturation)
- **Multi-Metric Scaling**:
  - **CPU Utilization**: 75% average across pods
  - **Memory Utilization**: 80% average across pods
- **Flapping Prevention & Stabilization Windows**:
  - `scaleDown.stabilizationWindowSeconds: 300` (5 minutes stabilization to prevent flapping during momentary traffic dips)
  - `scaleDown.policies`: Maximum 20% replica reduction per 60 seconds
  - `scaleUp.policies`: Immediate scale-up by up to 100% or 4 pods per 15 seconds

---

## 2. Multi-Replica Concurrency & Shared State Audit

Before enabling horizontal scaling, HirrApp was audited for multi-replica concurrency safety:
1. **HTTP Sessions**: Stateless JWT Bearer authentication; zero in-memory session pinning.
2. **Distributed Caching**: Redis-backed shared cache; in-memory Caffeine caches use short TTLs with Redis invalidation broadcasts.
3. **Distributed Locking**: Redis Redlock algorithms implemented for billing account operations and outbox relays.
4. **Scheduled Tasks**: Clustered execution using ShedLock / database locks preventing duplicate executions across pods.
5. **Idempotency**: Message deduplication and idempotency keys enforced on payment and submission processing.

---

## 3. Capacity & Resource Boundaries

| Metric | Single Pod Baseline | Peak Autoscaled Cluster (10 Pods) |
| :--- | :---: | :---: |
| **CPU Requests** | 500m | 5,000m (5 vCPUs) |
| **CPU Limits** | 2000m | 20,000m (20 vCPUs) |
| **Memory Requests** | 512Mi | 5,120Mi (5.12 GiB) |
| **Memory Limits** | 1536Mi | 15,360Mi (15.36 GiB) |
| **Database Pool Connections** | 20 (Hikari max) | Up to 200 concurrent connections |
| **Throughput Estimate** | ~4,000 ops/s | ~30,000 - 40,000 ops/s |
