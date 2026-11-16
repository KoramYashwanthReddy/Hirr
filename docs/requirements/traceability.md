# Evidence traceability

| Requirement | Capability / module | Implementation evidence | Test evidence | Audit / acceptance |
|---|---|---|---|---|
| REQ-0001 Authenticated REST requests follow filter-chain policy | Cross-cutting security | `src/main/java/com/hyrrapp/config/SecurityConfig.java` | Security test inventory exists; current run NOT_RUN | AUDIT-0005; verify route allow/deny matrix |
| REQ-0002 Persistence uses configured PostgreSQL/JPA path | Persistence and all entity-backed modules | `pom.xml`, `src/main/resources/application.yaml`, `src/main/resources/db/schema.sql` | Current DB tests NOT_RUN | AUDIT-0001/0003; verify startup and migration sequence |
| REQ-0003 Backend capabilities expose controller entry points | 43 package boundaries; 43 controller-backed capability records | `src/main/java/com/hyrrapp/modules/**` | Controller tests exist; current run NOT_RUN | AUDIT-0002; link every endpoint to service and test |
| REQ-0004 Frontend exposes public and authentication pages | Landing and auth pages | `frontend/src/app/routes.tsx`, `frontend/auth/**` | Frontend tests exist; current run NOT_RUN | AUDIT-0005; verify route and state coverage |
| REQ-0005 Runtime properties support environment overrides | Backend operations | `src/main/resources/application.yaml` | Deployment validation tests may exist; current run NOT_RUN | Verify staging/production effective values without exposing secrets |

## Traceability gaps

The complete requirement → feature → module → role → API → implementation → test chain is not established. Current entries link only relationships directly supported by repository structure. Unknown role bindings and missing endpoint-normalized API inventory are recorded as audit work, not inferred.
