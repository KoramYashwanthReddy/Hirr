# MODULE 51 — SERVICE DISCOVERY AND TRAFFIC ROUTING

## 1. Kubernetes-Native Service Discovery

HirrApp leverages **Kubernetes-native CoreDNS service discovery**, avoiding third-party discovery agents like Eureka or Consul:
- **Internal Cluster DNS**: `hirrapp-backend-svc.hirrapp.svc.cluster.local:8080`
- **Short Name Resolution**: Pods in the `hirrapp` namespace resolve `hirrapp-backend-svc:8080`.
- **Database & Cache Service Names**:
  - PostgreSQL: `hyrrapp-postgres.hirrapp.svc.cluster.local:5433`
  - Redis: `hyrrapp-redis.hirrapp.svc.cluster.local:6379`
  - Egress Proxy: `hyrrapp-egress-proxy.hirrapp.svc.cluster.local:4750`

---

## 2. Ingress & External Traffic Routing

The external edge is routed through `hirrapp-ingress` using `ingressClassName: nginx`:
- **Host**: `hirrapp.example.com`
- **TLS Termination**: Configured with Kubernetes Secret reference `hirrapp-tls-cert`.
- **Backend Service Target**: `hirrapp-backend-svc:8080`.
- **Proxy Annotations**:
  - `nginx.ingress.kubernetes.io/proxy-body-size: "25m"` (supports resume and branding uploads).
  - `nginx.ingress.kubernetes.io/proxy-connect-timeout: "15"`.
  - `nginx.ingress.kubernetes.io/proxy-read-timeout: "60"`.
  - `nginx.ingress.kubernetes.io/proxy-send-timeout: "60"`.
  - `nginx.ingress.kubernetes.io/ssl-redirect: "true"`.

---

## 3. Spring Boot Configuration Integration
All inter-service and infrastructure URLs are externalized through environment variables mapped via ConfigMap and Secrets:
- `SPRING_DATASOURCE_URL: jdbc:postgresql://$(DB_HOST):$(DB_PORT)/$(DB_NAME)`
- `REDIS_HOST: $(REDIS_HOST)`
- `REDIS_PORT: $(REDIS_PORT)`
Hardcoded localhost addresses are strictly prohibited in containerized environments.
