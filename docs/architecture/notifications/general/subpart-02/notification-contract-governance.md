# Notification Contract Governance Architecture & Lifecycle Policy

## 1. Governance Principles & Philosophy

The HirrApp Notification Architecture operates under the **Postel's Law (Robustness Principle)**:
> *"Be conservative in what you send, be liberal in what you accept."*

To protect multi-tenant enterprise availability, contract changes must never break existing consumers without formal advance notice, automated transition pathways, and runtime compatibility wrappers.

### Core Governance Tenets
1. **Semantic Versioning for Schemas & APIs**:
   - Major (`v1` -> `v2`): Incompatible breaking changes (removing fields, altering semantics, type narrowing).
   - Minor (`1.1` -> `1.2`): Backward-compatible additions (adding optional fields, new enum constants with fallback).
   - Patch (`1.1.1`): Clarifications and documentation updates.
2. **Explicit Lifecycle States**:
   Every contract must exist in exactly one of four well-defined lifecycle states:
   - `ACTIVE`: Fully supported canonical version. Zero deprecation warnings.
   - `DEPRECATED`: Still operational and fully backward compatible, but superseded. Emits RFC 8594 deprecation telemetry.
   - `SUNSET_SCHEDULED`: Deprecation grace period has concluded; official shutdown date announced with telemetry alerting on remaining traffic.
   - `RETIRED`: Endpoint or schema version removed from active request routing.
3. **Mandatory 12-Month Deprecation Window**:
   No enterprise contract may transition from `DEPRECATED` to `RETIRED` in less than 12 calendar months.

---

## 2. Contract Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: Schema / API Published
    ACTIVE --> DEPRECATED: Successor Published (RFC 8594 Headers Injected)
    DEPRECATED --> SUNSET_SCHEDULED: Sunset Date Reached (<1% Client Traffic)
    SUNSET_SCHEDULED --> RETIRED: Migration Complete (HTTP 410 Gone / Rejected)
    RETIRED --> [*]
```

---

## 3. RFC 8594 Standard Deprecation Headers

Whenever an incoming client calls a legacy unversioned route or deprecated endpoint, `ApiContractDeprecationFilter` dynamically injects the standardized RFC 8594 HTTP response headers:

1. **`Deprecation: true`** (or `@<timestamp>`):
   Informs client network stacks, API gateways, and developer SDKs that the requested resource is deprecated.
2. **`Sunset: Wed, 31 Dec 2026 23:59:59 GMT`**:
   RFC 1123 formatted timestamp signaling the definitive date when responsiveness on this path will cease.
3. **`Link: </api/v1/...>; rel="successor-version"`**:
   Direct URI reference to the modern canonical replacement route, allowing automated client migration tooling to discover the upgrade path.

---

## 4. Administrative Governance Inspection Endpoint

Enterprise operators, SREs, and tenant migration leads can inspect live contract health and active deprecations via the RBAC-protected endpoint:
- **`GET /api/admin/observability/contracts`**: Complete inventory of all registered REST endpoints and Event Schemas.
- **`GET /api/admin/observability/contracts/deprecated`**: Filtered inventory showing all contracts currently emitting deprecation headers, their sunset dates, and migration targets.
- **`GET /api/admin/observability/contracts/{contractId}`**: Granular metadata inspection for individual contracts.

Security constraint: Secured by Spring Security `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")` ensuring non-privileged users cannot access internal schema inventories.

