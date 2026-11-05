# Notification REST API Compatibility Policy

## 1. Scope & Compatibility Objectives

This policy defines the compatibility criteria governing all REST API endpoints provided by the `hyrrapp-notification-service` and consumed by frontend SPAs, mobile applications, the `hyrrapp-gateway`, and internal microservice callers.

The primary objective is **Zero Unexpected Breaking Changes (ZUBC)** for all integrated tenants and API clients.

---

## 2. Permitted (Backward-Compatible) Changes

The following modifications may be introduced within an active major version (e.g. `v1`) without requiring a major API version bump:

1. **Adding New Optional Request Attributes**:
   - New properties in JSON request bodies MUST be optional (no validation annotations like `@NotNull` or `@NotBlank` without defaults).
   - If omitted by older clients, the service must apply a safe sensible default (e.g., `NotificationChannel.IN_APP`).
2. **Adding New Response Attributes**:
   - Consumers must configure their JSON parsers to ignore unrecognized properties.
   - Adding new fields to response payloads (`ApiResponse<T>`) is considered backward compatible.
3. **Adding New Query Parameters**:
   - New query parameters must provide reasonable default values (e.g., `page=0`, `size=20`, `sortDirection=desc`).
4. **Adding New Endpoints**:
   - Introducing brand new URI paths does not affect existing route consumers.
5. **Relaxing Request Constraints**:
   - Broadening acceptable parameter formats or increasing string length caps.

---

## 3. Prohibited (Breaking) Changes

The following changes are strictly prohibited on `ACTIVE` endpoints without creating a new major version:

| Prohibited Action | Severity | Architectural Impact | Migration Requirement |
|:---|:---|:---|:---|
| Removing or renaming an existing JSON response field | Fatal | Breaks client-side property deserialization and UI rendering | Must create `v2` endpoint; retain `v1` |
| Changing field type (e.g., Integer to String, Object to Array) | Fatal | Causes `JsonParseException` or class cast exceptions | Must create `v2` endpoint |
| Adding mandatory (`@NotNull`) request parameters or fields | Fatal | Causes HTTP 400 Bad Request on existing clients | Must default to sensible fallback or use `v2` |
| Changing HTTP status code semantics (e.g., 200 OK to 204 No Content) | Major | Breaks client HTTP response body parsing logic | Maintain consistent status code envelopes |
| Altering URL path structures without redirect / alias | Fatal | Causes HTTP 404 Not Found | Must maintain legacy alias with RFC 8594 headers |

---

## 4. Dual-Path Mutation & Routing Strategy

During transitions between architectural standards (e.g. legacy REST aliases vs canonical RESTful verbs), the notification platform maintains dual-path routing:

1. **Read Mutation Compatibility**:
   - Canonical route: `PATCH /api/v1/notifications/{id}/read`
   - Canonical unmark route: `PATCH /api/v1/notifications/{id}/unread`
   - Legacy alias: `PUT /api/notifications/{id}/read` (handles both read mutations and emits RFC 8594 deprecation headers)
2. **Bulk Mutation Compatibility**:
   - Canonical route: `PATCH /api/v1/notifications/read-all`
   - Legacy alias: `PUT /api/notifications/read-all`
3. **Query Route Compatibility**:
   - Canonical route: `GET /api/v1/notifications/unread-count`
   - Legacy alias: `GET /api/notifications/unread-count` (returns identical `UnreadNotificationCountResponse` payload)

