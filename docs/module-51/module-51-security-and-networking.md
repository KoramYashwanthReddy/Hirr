# MODULE 51 — SECURITY, RBAC AND NETWORKING

## 1. Kubernetes RBAC & ServiceAccount Hardening
- **ServiceAccount**: `hirrapp-backend-sa` declared in `deploy/k8s/01-serviceaccount-rbac.yaml`.
- **API Token Isolation**: `automountServiceAccountToken: false` strictly disables default token projection, preventing malicious code or compromised dependencies from querying the Kubernetes control plane API.
- **Role & RoleBinding**: Minimal scoped Role with empty rules list `[]`; zero cluster-admin privileges.

---

## 2. Pod Security Standards (PSS) & Container Hardening
The `hirrapp` namespace enforces Kubernetes Pod Security Standards at the `baseline` level with warnings at `restricted`:
- `runAsNonRoot: true`: Disallows root container execution.
- `runAsUser: 10001` / `runAsGroup: 10001`: Explicit unprivileged UID/GID.
- `allowPrivilegeEscalation: false`: Blocks setuid privilege escalation.
- `capabilities.drop: ["ALL"]`: Drops all default Linux capabilities.
- `seccompProfile.type: RuntimeDefault`: Enforces default container runtime seccomp system-call filter.

---

## 3. NetworkPolicy Isolation & Egress Filtering

The NetworkPolicy declared in `deploy/k8s/08-network-policy.yaml` establishes strict zero-trust network perimeter boundaries:

### Ingress Rules
1. Ingress Controller: Allows incoming HTTP requests on port 8080 from pods labeled `app.kubernetes.io/component: ingress-controller`.
2. Prometheus Monitoring: Allows metrics scraping on port 8080 from pods labeled `app.kubernetes.io/name: prometheus`.
3. All other ingress traffic is dropped by default.

### Egress Rules
1. CoreDNS: Allows UDP/TCP port 53 to `kube-dns`.
2. Isolated PostgreSQL: Allows TCP port 5433 to `hyrrapp-postgres`. (Host port 5432 is strictly prohibited and blocked).
3. Redis Cache: Allows TCP port 6379 to `hyrrapp-redis`.
4. Egress Forward Proxy: Allows TCP port 4750 to `hyrrapp-egress-proxy`.
5. Direct outbound egress to public internet IP addresses on ports 80/443 is blocked; outbound integrations must route through the forward proxy.
