# Architecture Exceptions and Technical Debt Register

## 1. Exception Governance Policy

Architecture exceptions (waivers) permit temporary, controlled deviations from canonical architecture rules under strict governance constraints:
1. **Explicit Justification**: Must document why compliance cannot be achieved immediately.
2. **Compensating Controls**: Must specify runtime safeguards that mitigate risk.
3. **Time-Bounded Expiry**: Waivers cannot exceed 90 days without explicit Architecture Board re-approval.
4. **Remediation Tracking**: Must link to an active Jira/GitHub issue with an identified engineering owner.
5. **No Regressions (Ratcheting)**: New code must comply; exceptions apply solely to legacy or transitional components.

---

## 2. Active Architectural Exceptions Register

| Waiver ID | Rule ID | Target Component | Approved Owner | Justification | Compensating Controls | Expiry Date | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **WVR-2026-001** | `ARCH-DATA-002` | `docker-compose.microservices.yml` | DevOps / Platform Engineering | Local developer compose maps host port 5433 to container 5432 to avoid binding collisions with existing local PostgreSQL instances. | The container internally binds to 5432; production Kubernetes strictly uses 5432. Zero database wipes or drops permitted. | 2026-12-31 | `ACTIVE` |

---

## 3. Exception Lifecycle & Expiry Enforcement

The fitness evaluation engine continuously inspects all registered waivers during test execution:
- If `LocalDate.now().isAfter(expiryDate)`, the waiver status transitions immediately to `EXPIRED`.
- Expired waivers are treated by the engine as active `HIGH` severity architectural violations, failing the build until renewed or remediated.
- This automated ratcheting ensures technical debt cannot linger invisibly in the codebase.

