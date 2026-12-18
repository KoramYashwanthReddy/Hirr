# Kubernetes & Zero-Trust Egress Topology

## Kustomize Manifests (`deploy/k8s/`)

`deploy/k8s/kustomization.yaml` manages `14` declarative manifests under namespace `hirrapp`:

| Order | Manifest | Responsibility |
| --- | --- | --- |
| `00`–`01` | `00-namespace.yaml`, `01-serviceaccount-rbac.yaml` | `hirrapp` namespace and least-privilege RBAC |
| `02`–`03` | `02-configmap.yaml`, `03-secret-template.yaml` | Non-secret config and secret template (never commit real secrets) |
| `04`–`05` | `04-backend-deployment.yaml`, `04-frontend-deployment.yaml`, `05-*-service.yaml` | Workloads and ClusterIP services |
| `06`–`09` | `06-backend-hpa.yaml`, `07-backend-pdb.yaml`, `08-network-policy.yaml`, `09-ingress.yaml` | Autoscaling, disruption budget, pod network isolation, Ingress |
| `10`–`11` | `10-migration-job.yaml`, `11-backup-cronjob.yaml` | Database migration Job and scheduled backup CronJob |

Additional service-specific manifests exist under `deploy/k8s/services/notification/`.

## Egress Proxy & Firewall (`deploy/egress/`)

- `envoy.yaml` and `smokescreen.config.yaml` enforce outbound HTTP/HTTPS proxy inspection.
- `k8s-network-policy.yaml` and `network-firewall-rules.sh` restrict pod egress from reaching RFC 1918 or cloud metadata endpoints.
- See [Kubernetes & Egress Topology Diagram](../architecture/diagrams/k8s-network-topology.puml).
