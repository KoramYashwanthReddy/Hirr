# Module 56 — Analytics Retention and Privacy Governance

## 1. Data Retention Policy
To prevent unbounded table growth and minimize long-term privacy risk:
- **Default Retention Window**: 90 days.
- **Automated Pruning**: `SearchAnalyticsService.cleanupOldAnalytics(90)` executes batch deletes for records older than 90 days (`createdAt < NOW() - 90 DAYS`).
- **Justification**: 90 days provides sufficient data for quarterly search quality analysis and seasonality evaluation without retaining stale interaction telemetry.

---

## 2. Right-to-be-Forgotten & Tenant Deprovisioning
In compliance with GDPR Article 17 and enterprise multi-tenant lifecycle requirements:
1. **Tenant Purge (`purgeTenantAnalytics(Long tenantId)`)**:
   - When a company closes its subscription or requests tenant data deletion, all associated `search_analytics_events` and `search_feedback_records` matching `tenant_id` are permanently deleted.
2. **User Data Erasure**:
   - Because `search_analytics_events` does **not** store `user_id` or candidate personal identifiers, analytics events are inherently anonymized and exempt from individual user GDPR deletion cascades.
   - For `search_feedback_records` where `user_id` is recorded, user deletion requests purge user feedback records.

