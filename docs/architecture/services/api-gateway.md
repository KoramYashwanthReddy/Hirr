# Edge API Gateway Service (`hyrrapp-gateway`)

## 1. Overview

The **Edge API Gateway** (`hyrrapp-gateway`) operates on port **8080** as the single public entry point for all external traffic.

It implements:
* Dynamic reverse-proxy dispatching (`/api/**`)
* Automatic route resolution via `GatewayRouteRegistry`
* Inbound security sanitization (stripping spoofed `X-Tenant-Id` and `X-Internal-*` headers)
* Perimeter defense blocking direct `/internal/**` calls (HTTP `403 Forbidden`)
* Self-loopback prevention (HTTP `502 Bad Gateway`)
* Structured failure responses (`GATEWAY_ROUTING_FAILURE`) when downstream services are unreachable

---

## 2. Configuration & Route Map

```yaml
server:
  port: 8080

gateway:
  routes:
    billing:
      path-pattern: "/api/v1/billing/**"
      target-uri: "http://localhost:8083"
    notification:
      path-pattern: "/api/v1/notifications/**"
      target-uri: "http://localhost:8082"
    core:
      path-pattern: "/api/**"
      target-uri: "http://localhost:8081"
```

---

## 3. Testing & Verification

Integration tests in `GatewayServiceIntegrationTest.java` (6 tests) assert:
1. Dynamic proxy forwarding to downstream services
2. Direct external blocking of `/internal/**` routes
3. Self-loopback protection
4. Preservation of response bodies, status codes, and custom response headers
5. Stripping of hop-by-hop headers
6. Ingress header sanitization
