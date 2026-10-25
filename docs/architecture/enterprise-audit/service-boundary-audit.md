# Service Boundary Audit

**Result:** No independently deployable business services verified. Internal HTTP communication, platform-DNS endpoint resolution, in-process async event dispatch, durable database outbox/inbox and persisted saga orchestration exist as scaffolding. The default gateway routes still target `local`, and these mechanisms have not been verified between independent service deployments. See the [component inventory](component-inventory.md), [architecture decision](current-vs-target-architecture.md), and [40-module verification matrix](platform-verification-matrix.md).

| Candidate boundary | Current evidence | Finding / next action |
|---|---|---|
| Identity and access | `modules/auth`, `identity`, shared `SecurityConfig`, shared user persistence | Keep together initially; map authorization and user/session writes before extraction. |
| Company and tenant | `modules/company`, shared tenant filters and `CompanyMember` | Cross-cutting policy; establish tenant ownership and object-level security tests. |
| Jobs and forms | `modules/jobs`, search and job form packages | Shared runtime and persistence; map quota, visibility and form-version dependencies. |
| Applications and pipeline | `modules/application` plus interview/recruitment packages | Preserve transactional status/history behavior; do not split before transaction map. |
| Interview and calendar | `modules/interview`, `modules/calendar` | Provider synchronization is a candidate isolation seam; verify idempotency and reconciliation first. |
| Billing and entitlements | `modules/billing`, `modules/subscription` | Keep payment, subscription and entitlement decisions under one owner pending consistency evidence. |
| Notification/webhook delivery | `modules/email`, `notification`, `webhook`; event bus and outbox/inbox available | Potential extraction candidate only after broker/transport decision, durable event ownership, delivery state and rollback are demonstrated. |
| Recommendations/analytics | `modules/recommendation`, `analytics`, `metering` | Potential compute/read-model candidate; no workload measurements justify extraction yet. |

All rows are business packages in one Spring process, not independent services. `InternalRestClientFactory` and `GatewayForwardingService` provide a configurable HTTP path for remote targets, but current default route targets are local and only the gateway calls the client factory in the application source. Shared persistence, direct Java calls, common security context and one release artifact remain coupling. Full dependency graph and per-domain write ownership remain unverified; do not infer independence from the package names.
