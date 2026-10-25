# Module 14 Remediation & Architecture Backlog

This document tracks identified architectural enhancements, future module dependencies, and post-certification recommendations discovered during Module 14 — Gateway Security & Compatibility Certification.

| Backlog ID | Area | Severity | Description | Recommended Module Owner | Verification Plan |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **REM-14-01** | Mutual TLS (mTLS) | Low | Introduce mutual TLS with x509 client certificate verification between API Gateway and downstream container pods when deployed in Kubernetes. | **Module 48** (Kubernetes, Helm & Network Security) | Integration test validating TLS handshake failure when client cert is missing. |
| **REM-14-02** | Asymmetric JWT Validation (RS256 / JWKS) | Low | Transition gateway from shared symmetric HMAC secrets to asymmetric RSA/EC signatures using a JWKS endpoint hosted by the Centralized IAM service. | **Module 35** (Centralized IAM & Role Security) | Test verifying signature validation against mocked JWKS endpoint with key rotation. |
| **REM-14-03** | Distributed Tracing & W3C TraceContext | Informational | Enhance gateway to downstream trace propagation with full OpenTelemetry spans and trace sampling controls. | **Module 23** (Distributed Tracing & Correlation) | Verify end-to-end span export to Jaeger / Zipkin test collector. |
| **REM-14-04** | Advanced Circuit Breaking with Metrics Export | Informational | Connect gateway circuit breaker state transitions (OPEN, HALF_OPEN, CLOSED) to Prometheus scrape metrics. | **Module 24** / **Module 25** (SLO Instrumentation & Resilience4j) | Verify `/actuator/prometheus` exports `resilience4j_circuitbreaker_state`. |
| **REM-14-05** | Reverse-Proxy Ingress Limit Coordination | Low | Align embedded NGINX / Cloudflare ingress controller request header and body limits with Gateway application limits. | **Module 46** / **Module 48** (Containerization & Ingress) | Ingress test validating 413/414 rejection at edge load balancer before reaching gateway pod. |

---

## Conclusion

No critical, high, or blocking security defects remain in Module 14. All items in this backlog are scoped to future modules and do not prevent proceeding to **Module 15 — Cross-Domain JPA Coupling Inventory**.
