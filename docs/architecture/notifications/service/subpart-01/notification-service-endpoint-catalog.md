# HirrApp Notification & Email Microservices — Service Endpoint Catalog

**Document Reference:** `docs/architecture/notification-service-endpoint-catalog.md`  
**Module:** Module 08 — Service Discovery, Inter-Service Connectivity & Health Management  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Integration Engineers, API Designers, DevOps Engineers  

---

## 1. Executive Summary

This catalog documents the definitive internal and public endpoints exposed by `hyrrapp-notification-service` (Port 8082) and dispatched through `hyrrapp-gateway` (Port 8080).

---

## 2. Notification Service Endpoint Catalog

| Endpoint URI | HTTP Method | Accessibility | Auth Requirements | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `/actuator/health` | GET | Public | None | High-level liveness & readiness status (`UP` / `DOWN`). |
| `/actuator/health/liveness` | GET | Container Probe | None | Kubernetes liveness probe (process vitality). |
| `/actuator/health/readiness` | GET | Container Probe | None | Kubernetes readiness probe (database connectivity). |
| `/actuator/info` | GET | Ops / DevSecOps | None / Authorized | Service version, git commit metadata, and build timestamp. |
| `/actuator/metrics` | GET | Ops / Prometheus | Authorized | JVM, HikariCP, and HTTP request metrics. |
| `/api/v1/notifications` | GET | Gateway / Ingress | Bearer JWT | Retrieves paginated notification list for authenticated user. |
| `/api/v1/notifications/{id}/read` | PUT | Gateway / Ingress | Bearer JWT | Marks specific notification read (scoped to caller user). |
| `/api/v1/notifications/{id}/unread`| PUT | Gateway / Ingress | Bearer JWT | Marks specific notification unread (scoped to caller user). |
| `/api/v1/notifications/read-all` | POST | Gateway / Ingress | Bearer JWT | Acknowledges all unread notifications for caller user. |
| `/api/v1/notifications/unread-count`| GET | Gateway / Ingress | Bearer JWT | Returns unread badge count for caller user. |
| `/api/notifications/stream-ticket` | POST | Gateway / Ingress | Bearer JWT | Generates single-use 60s ticket for SSE connection. |
| `/api/notifications/stream` | GET | Gateway / Ingress | Single-use UUID ticket | Opens Server-Sent Events stream for real-time alerts. |
| `/api/notifications/push/vapid-public-key`| GET | Gateway / Ingress | None (Permit All) | Retrieves Web Push VAPID public key. |
| `/api/notifications/push/subscribe`| POST | Gateway / Ingress | Bearer JWT | Registers browser Web Push subscription. |
| `/api/notification-preferences` | GET, PUT | Gateway / Ingress | Bearer JWT | Manages user communication channels and quiet hours. |
| `/api/admin/notification-policies/**` | ALL | Gateway / Admin | `ROLE_ADMIN` / S2S | Global SLA and notification priority policy configuration. |
| `/api/admin/email-template-studio/**` | ALL | Gateway / Admin | `ROLE_ADMIN` / S2S | Visual template studio, version draft, preview, publish. |
| `/internal/notifications/send` | POST | Internal Mesh Only | `X-Internal-Service-Key` + `X-Caller-Service` | Synchronous notification dispatch from other microservices. |
| `/internal/notifications/batch` | POST | Internal Mesh Only | `X-Internal-Service-Key` + `X-Caller-Service` | Bulk notification submission for batch campaigns. |
| `/internal/notifications/events/**` | POST | Internal Mesh Only | `X-Internal-Service-Key` + `X-Caller-Service` | Ingests domain events from monolith or message bus. |
| `/internal/email/send` | POST | Internal Mesh Only | `X-Internal-Service-Key` + `X-Caller-Service` | Direct transactional email submission. |

---

## 3. Gateway Route Mapping to Notification Service

```
Client Request
      │
      ▼
hyrrapp-gateway (Port 8080)
      ├── /api/notifications/**        ──────> hyrrapp-notification-service:8082/api/notifications/**
      ├── /api/v1/notifications/**     ──────> hyrrapp-notification-service:8082/api/v1/notifications/**
      ├── /api/notification-preferences/** ──> hyrrapp-notification-service:8082/api/notification-preferences/**
      └── /api/admin/notification-policies/** ─> hyrrapp-notification-service:8082/api/admin/notification-policies/**
```

