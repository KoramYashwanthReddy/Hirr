# Module 19 — Template Versioning & Publishing

## 1. Data Model & Schema (`V4__module19_email_template_studio.sql`)

Module 19 adds three service-owned tables to `hyrrapp-notification-service` via [`V4__module19_email_template_studio.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/db/migration/V4__module19_email_template_studio.sql):

1. **`email_studio_templates`** ([`EmailStudioTemplate.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/EmailStudioTemplate.java)):
   - Unique key: `(template_key, locale)`.
   - Tracks `active_version_number`, `latest_version_number`, `draft_version_number`, active template copy, variable contracts (`required_variables_csv`, `optional_variables_csv`), actor metadata, and `@Version lock_version`.
2. **`email_studio_template_versions`** ([`EmailStudioTemplateVersion.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/EmailStudioTemplateVersion.java)):
   - Unique key: `(template_id, version_number)`.
   - Stores immutable snapshots of template fields, `rendered_html_snapshot`, `rendered_plain_text_snapshot`, `content_sha256`, `validation_passed`, `validation_summary_json`, `change_reason`, and `restored_from_version`.
3. **`email_studio_audit_events`** ([`EmailStudioAuditEvent.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/EmailStudioAuditEvent.java)):
   - Append-only audit log recording `operation`, `outcome`, `version_number`, `previous_active_version`, `new_active_version`, `actor_id`, `actor_role`, `masked_recipient`, `change_reason`, and `correlation_id`.

---

## 2. Lifecycle State Machine (`EmailTemplateStudioStatus`)

- `DRAFT` / `VALIDATED`: Saved candidate version that has passed Module 18 validation but is not yet active.
- `VALIDATION_FAILED`: Saved candidate version with validation errors; blocked from publication and test sending.
- `PUBLISHED`: Currently active immutable version for `(template_key, locale)`.
- `ARCHIVED`: Previously published version superseded by a newer publication or rollback activation.

---

## 3. Rollback Model (Non-Destructive Monotonic Activation)

When a Super Admin rolls back `(template_key, locale)` to historical version `vK`:
1. Backend verifies `vK` belongs to `(template_key, locale)` and re-validates its content against `EmailTemplateRenderingEngine`.
2. Previous active version `vActive` is transitioned to `ARCHIVED` (never deleted or overwritten).
3. A new immutable version `vNew = latest_version_number + 1` is created with `restored_from_version = K` and `status = PUBLISHED`.
4. `active_version_number` is updated atomically to `vNew`, and a `VERSION_ROLLBACK_ACTIVATED` audit event is persisted.

