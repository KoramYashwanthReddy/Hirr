# API surface inventory

Backend controllers are under `src/main/java/com/hyrrapp/modules/`; central security and framework controllers may live elsewhere. A repository-wide `rg -n` scan returned 5,892 matching source lines for Spring mapping annotations in controller files. This line count includes class-level mappings and is not a normalized unique HTTP operation count.

## Contract status

| Contract element | Status | Evidence / limitation |
|---|---|---|
| HTTP methods and mapping annotations | IMPLEMENTED_UNVERIFIED | Controller source annotations exist; mappings were not normalized or tested. |
| Request/response schema | IMPLEMENTED_UNVERIFIED | DTOs are present; endpoint-to-DTO contracts not exhaustively traced. |
| Authentication | IMPLEMENTED_UNVERIFIED | Central `SecurityConfig` plus method-level annotations/custom filters. |
| Error model/status mapping | UNVERIFIED | Global exception handlers exist, but endpoint-specific behavior not verified. |
| API version/deprecation | UNVERIFIED | Some versioning infrastructure exists; effective public API inventory not established. |
| OpenAPI specification | UNKNOWN | No single generated/maintained contract was established during this pass. |

## How to verify

Build a normalized route table by combining class and method mappings, then verify each route with controller tests and security tests. Do not use the annotation-occurrence count as the number of API endpoints.
