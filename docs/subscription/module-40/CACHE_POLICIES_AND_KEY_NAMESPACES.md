# Cache Policies & Key Namespaces Specification

| Category | Key Namespace Pattern | Default TTL | Stale-Write Protected | Tenant Scoped | Invalidation Trigger | Consistency Requirement |
|---|---|---|---|---|---|---|
| `PLAN_CATALOG` | `hirr:billing:plans:v1:published:{audience}` | 300s | Yes (Generation Token) | No | Plan publication, version update, retirement | Bounded staleness, instant invalidation |
| `PLAN_PRICING` | `hirr:billing:price:v1:{versionId}:{currency}` | 300s | Yes (Generation Token) | No | Price schedule change or publication | Display only; checkout is authoritative |
| `SUBSCRIPTION_SUMMARY` | `hirr:billing:sub:v1:{subscriptionId}` | 120s | Yes (Generation Token) | Yes (`accountId` guard) | Activation, renewal, cancellation, upgrade | Strict tenant ownership; short TTL |
| `ENTITLEMENTS` | `hirr:billing:entitlement:v1:{accountId}:{feature}` | 60s | Yes (Generation Token) | Yes (`accountId` guard) | Override creation/revocation, plan change | Immediate revocation; failover to canonical engine |
| `USAGE_SUMMARY` | `hirr:billing:usage:v1:{acc}:{period}:{metric}` | 60s | No | Yes | Usage consumption threshold reached | Disposable summary |
| `ORGANIZATION_BILLING` | `hirr:billing:org:v1:{organizationId}` | 180s | Yes (Generation Token) | Yes | Seat allocation changes, member add/remove | Strict tenant isolation |
| `SUPER_ADMIN_SETTINGS` | `hirr:billing:settings:v1:{version}` | 300s | Yes (Generation Token) | No | Administrative billing setting update | Bounded staleness |
