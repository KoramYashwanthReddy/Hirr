# MODULE 51 — DEPLOYMENT INVENTORY

## 1. Actual Deployable Units Inventory

| Field | Production Backend (`careertrack-backend`) | Candidate Microservices (`services/hyrrapp-*`) |
| :--- | :--- | :--- |
| **Name** | `hirrapp-backend` | `hyrrapp-jobs-service`, `hyrrapp-applications-service`, etc. |
| **Responsibility** | Full platform core: Jobs, Applications, Auth, Billing, Company, Notifications, Governance, Search, Profiles | Deconstructed bounded domain capabilities |
| **Build Command** | `mvn clean package -DskipTests` | `mvn -f services/pom.xml package -DskipTests` |
| **Artifact** | `target/hyrrapp.jar` (Docker image: `hyrrapp:0.0.1-SNAPSHOT`) | Submodule JARs under `services/*/target/` |
| **Entry Point** | `com.hyrrapp.HyrrAppApplication` | Dedicated `@SpringBootApplication` classes |
| **Configuration** | ConfigMap `hirrapp-backend-config`, Secret `hirrapp-backend-secrets` | Independent per-service environment variables |
| **Data Dependencies** | PostgreSQL schema (`hyrrapp`), Redis cache cluster | Shared PostgreSQL schema (logical schema isolation) |
| **Messaging Dependencies** | Transactional outbox / Spring application events | Kafka event bus (planned external offload) |
| **Health Checks** | `/actuator/health/liveness`, `/actuator/health/readiness` | Per-service Actuator health endpoints |
| **Resource Profile** | Requests: 500m CPU, 512Mi RAM; Limits: 2000m CPU, 1536Mi RAM | Estimated 250m CPU, 256Mi RAM per service |
| **Deployment Status** | **VERIFIED DEPLOYABLE (MONOLITH)** | **PARTIALLY VERIFIED** |
| **Missing Requirements**| None for monolithic Kubernetes deployment | Physical database per service, inter-service network routing |

---

## 2. Deployment Readiness Classification Summary
- **Primary Monolithic Backend**: **VERIFIED DEPLOYABLE** (Complete declarative Kubernetes manifests in `deploy/k8s/`).
- **Microservices Aggregator**: **PARTIALLY VERIFIED** (Submodules build cleanly, but physical data separation and independent deployment in production are not yet established).
