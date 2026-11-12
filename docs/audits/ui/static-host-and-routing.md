# Static frontend host and routing audit

**Source scope:** `frontend/Dockerfile`, `frontend/nginx.conf`, frontend build output, `docker-compose.yml`, and frontend-related Kubernetes manifests.  
**Current flow:** Nginx serves static assets, proxies API and WebSocket paths, and handles clean routes. Static configuration exists; the audit has not verified the rendered release image or production ingress end to end.

```mermaid
flowchart LR
    Browser[Browser] --> Nginx[Nginx static server]
    Nginx --> Assets[Built HTML / JS / CSS]
    Nginx --> APIProxy[/api/ proxy]
    Nginx --> WSProxy[/ws/ proxy]
    APIProxy --> Gateway[Configured gateway/backend]
    WSProxy --> Gateway
```

## Improved target flow

```mermaid
flowchart LR
    Browser[HTTPS browser] --> Edge[TLS ingress / WAF / rate controls]
    Edge --> Nginx[Hardened immutable frontend image]
    Nginx --> SPA[Explicit route and cache policy]
    Nginx --> API[Same-origin authenticated API proxy]
    Nginx --> WS[Origin-checked WebSocket proxy]
    SPA --> Telemetry[Privacy-safe web performance/error telemetry]
    API --> Backend[Selected production topology]
    WS --> Backend
```

## Audit and implementation checklist

- Add/verify CSP and security headers compatible with the UI; avoid broad script sources and unsafe execution allowances.
- Remove or mask query strings/tokens from access logs; set correct cache controls for immutable hashed assets versus HTML/authenticated content.
- Verify deep link, static 404, API 4xx/5xx, WebSocket upgrade, forwarded headers, body size, timeouts and production TLS in deployed images.
- Use non-root/read-only runtime where supported, immutable tags/digests, resource limits and health checks.
- Reconcile proxy routes with gateway and Kubernetes ingress; test service outage behavior and clear browser errors.
