# Module 2 — Workflow Versioning & Immutability Strategy

## 1. Overview
In enterprise verification environments, regulatory requirements and corporate policies evolve over time. However, in-flight company applications cannot have their rules and requirements silently rewritten beneath them.

The HirrApp verification system implements a strict **Immutable Versioning Strategy**.

## 2. Version Lifecycle State Machine

```
              ┌─────────────┐
              │    DRAFT    │ <── Editable by Super Admin
              └──────┬──────┘
                     │  Publish (Validates DAG, Seals Version)
                     ▼
              ┌─────────────┐
              │  PUBLISHED  │ <── Strictly Immutable, Active in Production
              └──────┬──────┘
                     │  Superseded by newer published version
                     ▼
              ┌─────────────┐
              │ DEPRECATED  │ <── Governs legacy cases only, no new cases assigned
              └─────────────┘
```

## 3. Core Versioning Invariants
1. **Case-to-Version Binding**:
   - When a company verification case is initialized, it is permanently linked to the current active `workflow_version_id` ([CompanyVerificationCase.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyVerificationCase.java)).
   - Even when a newer version `v2` is published, existing in-progress cases continue to be governed and validated against `v1`.

2. **Published Version Immutability**:
   - Any attempt to update stage definitions, ordering, or prerequisites of a `PUBLISHED` version via `PUT /api/admin/verification-workflows/versions/{versionId}/stages` throws:
     `IllegalStateException("Cannot modify published workflow version vX. Create a new draft version instead.")`
   - Only versions in `DRAFT` status accept modifications.

3. **Draft Forking (`createNewVersionDraft`)**:
   - To update a published workflow, the administrator invokes `POST /api/admin/verification-workflows/{id}/versions`.
   - The engine clones all stage definitions from the current version into a new version with `versionNumber = maxVersion + 1` and `status = DRAFT`.
   - The administrator tests and adjusts the draft without affecting production.

4. **Atomic Publication (`publishWorkflowVersion`)**:
   - Before publication, the entire stage graph is validated for acyclicity and prerequisite integrity.
   - Upon successful publication:
     - The previous active version has `is_current_active = false` and status set to `DEPRECATED`.
     - The new version receives `is_current_active = true`, `status = PUBLISHED`, `published_at = NOW()`, and `published_by = actor`.
     - All new company cases created thereafter automatically attach to the newly published version.
