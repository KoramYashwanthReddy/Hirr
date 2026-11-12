# Core configuration and security audit

**Source scope:** `src/main/java/com/hyrrapp/config/` (**36 Java files**); local tests under `src/test/java/com/hyrrapp/config/` (**7 Java files**). Also review `src/main/resources/application*.yaml`, SecurityConfig and deployment-supplied settings.

## Current flow

```mermaid
flowchart LR
    Environment[Environment / profile config] --> Spring[Spring configuration binding]
    Spring --> Security[Security, CORS, CSP, JWT, method rules]
    Spring --> Clients[Database, Redis, mail and provider clients]
    Security --> API[Core HTTP and websocket routes]
```

## Improved target flow

```mermaid
flowchart LR
    Deploy[Approved environment profile] --> Schema[Typed validated configuration]
    Schema --> Secret[External secret provider / rotation]
    Schema --> Origins[Explicit origins, CSP and proxy trust]
    Secret --> Security[Fail-closed authentication and authorization]
    Origins --> Security
    Security --> Checks[Automated config/security regression]
    Checks --> Audit[Redacted config fingerprint and operator evidence]
```

## Audit tasks

- Remove personal/developer defaults from production-capable config; require values when integrations are enabled.
- Restrict CORS/CSP, forwarded-header trust and public actuator routes to reviewed deployment needs.
- Test URL/origin allowlists, JWT issuer/audience/algorithm/key rotation, method security and default-deny fallbacks.
- Ensure startup errors identify missing setting names without printing secret contents.
- Verify secrets are rotated and consistent across core/services; secrets are never in browser config, logs or health output.
