# MANAGEMENT AND ACTUATOR ENDPOINT SECURITY
## Observability Exposure Policy, Health Probes, and Privilege Controls

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 26 of 50  
**Status:** PASS  

---

## 1. Actuator Exposure Policy

In `application.yaml`:
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
      roles: "ADMIN,SUPER_ADMIN"
      probes:
        enabled: true
```

- **Publicly Accessible:** `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info`.
- **Restricted (`ADMIN` or `SUPER_ADMIN`):** `/actuator/metrics`, `/actuator/**`.
- **Strictly Disabled:** `env`, `beans`, `mappings`, `configprops`, `heapdump`, `threaddump` are excluded from web exposure to prevent configuration and memory disclosure.
