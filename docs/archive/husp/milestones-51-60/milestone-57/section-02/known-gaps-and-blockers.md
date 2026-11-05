# Module 57 — Known Gaps, Blockers, and Residual Configuration Risks

## 1. Known Configuration Gaps

1. **Distributed Dynamic Configuration Propagation**:
   - In the current single-instance local and test environments, configuration updates are managed in JVM memory via `AtomicReference`.
   - In a multi-pod production Kubernetes deployment, mutating configuration on one pod requires a distributed broadcast mechanism (e.g. Redis Pub/Sub or Spring Cloud Bus / Consul) to propagate updates to peer pods simultaneously without pod restarts.
   - *Mitigation*: Pods bootstrapped from GitOps/Helm maintain identical baselines; hot reloads should be accompanied by rolling restarts or Redis Pub/Sub broadcast in production.
2. **Absence of UI-Based Visual Configuration Builder**:
   - Configuration is currently managed via REST APIs under `/api/v1/search/admin/configuration/**`. A visual slider-based web UI for tuning relevance weights and previewing search rank changes in real-time is deferred.
3. **Formal Approval Sign-Off Workflows**:
   - While the API requires platform `ADMIN` privileges, multi-person authorization (four-eyes principle requiring two distinct architects to approve a production relevance change) is not enforced at the database level.

---

## 2. Blockers and Environmental Constraints
- **Production GitOps Integration**: Live deployment synchronization via ArgoCD or Flux is an infrastructure-tier capability outside the local development sandbox.

