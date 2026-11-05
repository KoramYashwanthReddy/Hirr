# HirrApp Notification Service — Autoscaling Policy & Downstream Safeguards

## 1. Supported Platform & Scalable Workloads
The autoscaling architecture is built for Kubernetes deployment (HPA v2 and KEDA v2) supporting the standalone `hyrrapp-notification-service`:
- **Workload Name**: `hyrrapp-notification-service`
- **Minimum Replicas**: 2 (ensures High Availability across multiple Availability Zones)
- **Maximum Replicas**: 8 (strictly capped to protect downstream PostgreSQL connection budget)
- **Deployment Manifests**:
  - [`01-notification-deployment.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/deploy/k8s/services/notification/01-notification-deployment.yaml)
  - [`02-notification-hpa.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/deploy/k8s/services/notification/02-notification-hpa.yaml)
  - [`03-notification-keda-scaledobject.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/deploy/k8s/services/notification/03-notification-keda-scaledobject.yaml)

---

## 2. Scaling Signals & Thresholds

| Metric Type | Scaling Trigger | Target Value | Stabilization / Cooldown | Scaling Action |
| :--- | :--- | :--- | :--- | :--- |
| **CPU Utilization** | Resource (HPA) | Average 75% | 15s scale-up / 300s scale-down | Scale out by 100% or 2 pods |
| **Memory Utilization** | Resource (HPA) | Average 80% | 15s scale-up / 300s scale-down | Scale out |
| **PostgreSQL Queue Depth**| Custom ScaledObject (KEDA) | > 100 items per pod | 15s polling / 180s cooldown | Scale out consumers |
| **Redis Queue Length** | Custom ScaledObject (KEDA) | > 50 items | 15s polling / 180s cooldown | Scale out worker threads |

---

## 3. Downstream Dependency Safeguards & Clamping
Autoscaling stateless application pods increases aggregate load on shared datastores. To prevent cascading database failure:

### Downstream Connection Budget Clamping
$$\text{Max Safe Replicas} = \left\lfloor\frac{\text{PostgreSQL Max Connections} - \text{Administrative Reserve}}{\text{Hikari Pool Size Per Pod}}\right\rfloor$$

$$\text{Max Safe Replicas} = \left\lfloor\frac{100 - 10}{10}\right\rfloor = 9\text{ pods}$$

- If an extreme traffic burst triggers an HPA/KEDA demand for 15 pods, the **Autoscaling Policy Coordinator** enforces a hard clamp at **8–9 pods**.
- The scaling recommendation transitions to `CRITICAL_SATURATION` and triggers load shedding for low-priority notifications rather than overwhelming PostgreSQL port 5432.

---

## 4. Graceful Scale-In & Termination
- **Termination Grace Period**: 45 seconds (`terminationGracePeriodSeconds: 45`).
- **Scale-In Draining**:
  - The container unregisters from readiness probes.
  - Active worker threads finish in-flight delivery transactions.
  - No new tasks are dequeued from the transactional outbox during the shutdown window.
  - Prevents abandoned `SENDING` delivery records and duplicate deliveries.

