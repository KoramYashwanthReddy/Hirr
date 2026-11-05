# MODULE 51 — INFRASTRUCTURE AND DEPLOYMENT AUDIT

## 1. Initial Deployment Architecture & Verified Reality

Prior to Module 51, HirrApp was configured to run either directly on developer workstations via Spring Boot or through containerized runners.
- **Packaging Model**: Modular monolith packaged into a unified Spring Boot fat JAR (`target/hyrrapp.jar`).
- **Containerization**: Multi-stage [Dockerfile](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/Dockerfile) on Eclipse Temurin 21 JRE Alpine with unprivileged user `10001:10001`.
- **Infrastructure Reality**:
  - The repository contained Docker Compose definitions and egress network policies (`deploy/egress/`), but lacked comprehensive, declarative Kubernetes orchestration manifests (`deploy/k8s/`).
  - Candidate services defined under `services/pom.xml` remain partially coupled via shared database entities, in-memory Spring application contexts, and `hyrrapp-common`.
  - No physical Kubernetes cluster was provisioned in the repository; deployment verification must be executed through static validation, schema verification, and isolated in-memory test harnesses without accessing PostgreSQL port 5432.

---

## 2. Identified Infrastructure Gaps Prior to Module 51

| Area | Observed Gap | Remediation Implemented in Module 51 |
| :--- | :--- | :--- |
| **Kubernetes Workload** | No `Deployment` or `Service` manifests existed for the primary backend application. | Created `04-backend-deployment.yaml` and `05-backend-service.yaml` with RollingUpdate strategy (`maxSurge: 1`, `maxUnavailable: 0`). |
| **Service Discovery** | No cluster-internal DNS routing or standard Kubernetes service names defined. | Established `hirrapp-backend-svc:8080` ClusterIP and internal DNS resolution. |
| **Autoscaling** | No Horizontal Pod Autoscaler existed; manual replica sizing only. | Created `06-backend-hpa.yaml` (`autoscaling/v2`) targeting CPU (75%) and Memory (80%) with flap stabilization. |
| **High Availability** | Single-replica risk during maintenance or rolling updates. | Configured `replicas: 2` and `07-backend-pdb.yaml` with `minAvailable: 1`. |
| **Health Probes** | Conflation risks between liveness and slow startup / external database outages. | Implemented separate `startupProbe` (up to 150s), `livenessProbe` (isolated process state), and `readinessProbe`. |
| **Security & RBAC** | Default ServiceAccount with automatic token mounting posed potential credential leakage. | Created `01-serviceaccount-rbac.yaml` with `automountServiceAccountToken: false` and minimal Role/RoleBinding. |
| **Configuration & Secrets** | Potential exposure of database and JWT secrets. | Created `02-configmap.yaml` and sanitized `03-secret-template.yaml` using isolated database port 5433. |
| **Network Isolation** | Pods could potentially access unintended network segments. | Created `08-network-policy.yaml` restricting ingress to Ingress/Prometheus and egress to DNS/Redis/Proxy. |

---

## 3. Database Safety and Port 5432 Protection
- In strict adherence to Non-Negotiable Safety Rule 3.1: **Never connect to, inspect through SQL, modify, migrate, seed, or test against PostgreSQL port 5432**.
- All Kubernetes templates (`ConfigMap`, `Deployment`, `Job`, `NetworkPolicy`) specify or enforce isolated database port 5433 (`DB_PORT: "5433"`).
- Automated test `Module51KubernetesOrchestrationTest` verifies that no manifest in `deploy/k8s/` targets port 5432.
