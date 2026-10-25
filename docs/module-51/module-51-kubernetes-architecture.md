# MODULE 51 — KUBERNETES RESOURCE ARCHITECTURE

## 1. Resource Architecture Overview

HirrApp defines a declarative, production-grade Kubernetes resource architecture under `deploy/k8s/` managed via Kustomize:

```mermaid
graph TD
    Ingress[Ingress: hirrapp-ingress] --> Svc[Service: hirrapp-backend-svc:8080]
    Svc --> Pod1[Pod 1: hirrapp-backend]
    Svc --> Pod2[Pod 2: hirrapp-backend]
    HPA[HPA: hirrapp-backend-hpa] -.->|Autoscales 2-10 Replicas| Deploy[Deployment: hirrapp-backend]
    PDB[PDB: hirrapp-backend-pdb] -.->|Guarantees minAvailable: 1| Deploy
    Deploy --> Pod1
    Deploy --> Pod2
    CM[ConfigMap: hirrapp-backend-config] --> Pod1
    Sec[Secret: hirrapp-backend-secrets] --> Pod1
    NetPol[NetworkPolicy: hirrapp-backend-network-policy] -.->|Enforces Egress/Ingress Isolation| Pod1
```

---

## 2. Workload & Service Specification

### Workload: `hirrapp-backend` (`apps/v1` `Deployment`)
- **Namespace**: `hirrapp`
- **Replicas**: 2 (minimum baseline for high availability)
- **Deployment Strategy**:
  ```yaml
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
  ```
- **Security Context**:
  - `runAsNonRoot: true`
  - `runAsUser: 10001`, `runAsGroup: 10001`, `fsGroup: 10001`
  - `allowPrivilegeEscalation: false`
  - `capabilities: { drop: ["ALL"] }`
  - `seccompProfile: { type: RuntimeDefault }`
- **Resource Envelope**:
  - Requests: CPU `500m`, Memory `512Mi`
  - Limits: CPU `2000m`, Memory `1536Mi`

### Service: `hirrapp-backend-svc` (`v1` `Service`)
- **Type**: `ClusterIP`
- **Selector**: `app.kubernetes.io/name: hirrapp-backend`
- **Ports**: Port `8080`, targetPort `http` (8080)

### Pre-Deployment Migration Job: `hirrapp-schema-migration` (`batch/v1` `Job`)
- Runs Flyway / Hibernate schema validation in an isolated ephemeral pod prior to traffic routing.
- Guaranteed zero targeting of PostgreSQL port 5432 (configured for isolated port 5433).
