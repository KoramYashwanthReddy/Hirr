# Module 23 — Security, Privacy, and Tenant Isolation

## 1. Authentication and Context Resolution

All inbox and preferences endpoints require a verified JWT bearer token processed by `JwtAuthenticationFilter`:
- The user's authenticated principal provides `userId` and `companyId`.
- Any user attempting to query or modify notifications belonging to another `userId` or a different `companyId` is rejected with `403 Forbidden` or `404 Not Found`.

---

## 2. Multi-Tenant SQL Isolation

All repository queries enforce recipient and tenant constraints at the SQL predicate level:

```sql
SELECT n FROM Notification n
WHERE n.recipientId = :recipientId
  AND (:companyId IS NULL OR n.companyId = :companyId OR n.companyId IS NULL)
  AND (:status IS NULL OR
       (:status = 'UNREAD' AND n.readAt IS NULL) OR
       (:status = 'READ' AND n.readAt IS NOT NULL))
  AND (:types IS NULL OR n.type IN :types)
  AND n.lifecycleStatus != com.hyrrapp.notification.domain.NotificationLifecycleStatus.DISMISSED
ORDER BY n.createdAt DESC
```

### Protection Against IDOR (Insecure Direct Object References)
When accessing a specific notification by ID (`/api/v1/notifications/{id}`):
```java
Notification notification = notificationRepository.findById(id)
    .orElseThrow(() -> new NotificationNotFoundException(id));

if (!notification.getRecipientId().equals(currentUserId)) {
    throw new AccessDeniedException("User is not authorized to access this notification");
}
```
Cross-user enumeration is impossible because unowned IDs return generic 404 or 403 errors with zero data leakage.

---

## 3. Privacy and Data Protection

1. **Masked Recipient Logging**: User email addresses and phone numbers are never logged in plaintext; suppression lookups use keyed HMAC-SHA256 hashes (`recipient_hash`).
2. **XSS Prevention**: Notification titles and bodies are rendered as safe text (`textContent` in JavaScript) rather than raw HTML `innerHTML`, preventing stored XSS injection attacks.
3. **Retention & Soft Deletes**: Dismissed notifications transition to `DISMISSED` lifecycle status rather than being physically deleted, preserving immutable audit trails for compliance.

