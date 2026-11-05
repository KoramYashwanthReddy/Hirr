# Module 12 — Data Access & Distributed Tenant Isolation

## 1. Tenant Isolation Rules for Notification Persistence

In HirrApp's multi-tenant recruitment platform, notifications fall into two scope categories:
1. **Company/Tenant-Scoped Notifications** (`tenant_id != null`): Created for company-specific events (e.g., `COMPANY_APPROVED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_CREATED`). Must only be visible or modifiable when the caller has no tenant restriction or is operating within that specific `tenant_id`.
2. **Platform-Global User Notifications** (`tenant_id == null`): Created for account-wide events (e.g., `GENERAL`, `EMAIL_VERIFICATION_COMPLETED`). Visible to the owning `user_id` regardless of active company context.

---

## 2. Repository-Level Tenant-Safe Query Enforcement

[`NotificationRepository`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/repository/NotificationRepository.java) enforces both `userId` ownership and `tenantId` isolation in its JPQL queries:

- **`findTenantSafeByUserId(userId, tenantId, pageable)`**:
  ```sql
  SELECT n FROM Notification n
  WHERE n.userId = :userId
    AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)
  ```
- **`findTenantSafeByUserIdAndStatus(userId, status, tenantId, pageable)`**:
  Filters unread/read notifications by `userId`, `status`, and compatible `tenantId`.
- **`countTenantSafeByUserIdAndStatus(userId, status, tenantId)`**:
  Computes unread badge counts strictly within the active tenant boundary.
- **`findTenantSafeByIdAndUserId(id, userId, tenantId)`**:
  Prevents ID-guessing (`IDOR`) across both users and tenants for `getNotificationById`, `markAsRead`, and `deleteNotification`.
- **`markAllAsReadTenantSafe(userId, tenantId, now)`**:
  Bulk-updates only unread notifications belonging to the user within the active tenant scope.

---

## 3. Service-Layer Enforcement

[`NotificationServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/impl/NotificationServiceImpl.java) resolves the caller's tenant scope from [`InternalTenantContext.getCompanyId()`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalTenantContext.java) (populated by `InternalServiceSecurityFilter` / JWT claims) on every read and write operation:
- If a user authenticated under Tenant `10` attempts to read, mark as read, or delete a notification belonging to Tenant `20` (even if `userId` matches), `findTenantSafeByIdAndUserId` returns `Optional.empty()` and throws `ResourceNotFoundException` (HTTP 404), preventing cross-tenant information disclosure.

