# Multi-Tenant Flag Rollout & Override Policy

## 1. Multi-Tenant Isolation Guarantee

HirrApp enforces strict tenant isolation across all notification runtime operations and feature flag controls:

1. **Scoped Overrides**:
   - An override configured for Tenant `A` has strictly zero effect on Tenant `B`.
   - Overrides are stored in `notification_tenant_flag_overrides` with composite uniqueness on `(flag_key, tenant_id)`.
2. **Context Propagation**:
   - The evaluating tenant ID is extracted from `InternalTenantContext.getTenantId()`, Spring Security context, or explicitly passed payload attributes.
   - If tenant context is missing for a tenant-targeted or percentage flag, evaluation safely falls back to global defaults.
3. **VIP / Beta Program Opt-Ins**:
   - Key enterprise tenants requesting early access (e.g., beta testing smart batching or markdown rendering) are assigned `enabled = true` overrides while the global flag remains in canary or draft status.
4. **Tenant-Specific Opt-Outs**:
   - If a tenant experiences issues with an experimental feature, an explicit `enabled = false` override can be registered, shielding them without halting rollouts for the remainder of the fleet.

---

## 2. Override Precedence & Emergency Interaction

```
┌────────────────────────────────────────────────────────┐
│              Tenant Override Configured?               │
└───────────────────────────┬────────────────────────────┘
                            │
               ┌────────────┴────────────┐
               │                         │
            [Yes]                       [No]
               │                         │
               ▼                         ▼
┌─────────────────────────────┐ ┌─────────────────────────────┐
│ Emergency Kill Switch ON?   │ │ Evaluate Cohort Percentage   │
└──────────────┬──────────────┘ └─────────────────────────────┘
               │
      ┌────────┴────────┐
      │                 │
    [Yes]              [No]
      │                 │
      ▼                 ▼
┌──────────────┐ ┌──────────────┐
│  SUPPRESS    │ │ Apply Tenant │
│  (Disabled)  │ │   Override   │
└──────────────┘ └──────────────┘
```

> [!IMPORTANT]
> The Emergency Kill Switch **strictly overrides** tenant-specific overrides. If a channel (e.g. Webhook) is emergency-disabled, even a VIP tenant with an explicit override cannot send notifications through that channel until the emergency state is formally cleared.

