# MODULE 35 — PRE-MIGRATION AUDIT: MESSAGING, INMAIL & REAL-TIME CHAT SERVICE

**Module Number:** 35  
**Module Name:** Messaging, InMail & Real-Time Chat Service Migration  
**Target Service:** `services/hyrrapp-messaging-service` (Port: 8091)  
**Date:** 2026-10-25  
**Status:** AUDIT COMPLETED  

---

## 1. Executive Summary

This audit assesses the state of messaging, InMail, conversation management, and real-time WebSocket communication in the HirrApp repository prior to microservice extraction for Module 35.

HirrApp currently contains several disparate messaging and communications implementations across modules:
1. **WebSocket & STOMP Broker Infrastructure (`com.hyrrapp.modules.websocket`):** A functional Spring WebSocket configuration (`WebSocketConfig`), properties (`WebSocketProperties`), JWT authentication interceptor (`WebSocketAuthInterceptor`), session handler (`WebSocketSessionHandler`), and in-memory session registry (`WebSocketSessionRegistry`).
2. **Company Verification Messaging (`com.hyrrapp.modules.company`):** Structured case-based conversation entities (`VerificationConversation`, `VerificationMessage`, `VerificationMessageReadState`) with repository, controller, and DTO contracts.
3. **Admin Communications & Announcements (`com.hyrrapp.modules.communications`):** System announcements and notification logs (`CommunicationMessage`, `AdminCommunicationsController`).
4. **Candidate Messaging Workspace UI (`static/app/user/messaging/messaging.html`):** A comprehensive 2-column direct talent messaging workspace with conversation list, message bubble history, quick replies, composer, attachments, and unread counts.
5. **InMail Entitlement Matrix (`com.hyrrapp.modules.billing.matrix`):** Entitlement rules (`UNLIMITED_RECRUITER_MESSAGING`, `BULK_MESSAGING`) specifying recruiter and candidate tier access.

---

## 2. Inventory of Existing Components

### 2.1 Backend Monolith Components

| Component / File | Location | Current Role / Architecture | Extraction / Reuse Strategy |
|---|---|---|---|
| `WebSocketConfig.java` | `com.hyrrapp.modules.websocket.config` | Enables STOMP broker on `/ws` with `/topic` and `/queue` destinations | Reused and adapted in `hyrrapp-messaging-service` with topic authorization. |
| `WebSocketProperties.java` | `com.hyrrapp.modules.websocket.config` | Heartbeat intervals, payload size limits | Reused in `hyrrapp-messaging-service` configuration. |
| `WebSocketAuthInterceptor.java` | `com.hyrrapp.modules.websocket.security` | Extracts Bearer token from STOMP headers on CONNECT | Reused and enhanced to validate conversation subscriptions. |
| `WebSocketSessionRegistry.java` | `com.hyrrapp.modules.websocket.session` | Tracks user sessions concurrently | Reused as base session tracking adapter. |
| `RealtimeMessage.java` | `com.hyrrapp.modules.websocket.dto` | Generic real-time event envelope | Reused for real-time STOMP payloads. |
| `VerificationConversation.java` | `com.hyrrapp.modules.company.entity` | Company case-based conversation model | Standardized into generic canonical `Conversation` model with scalar IDs. |
| `VerificationMessage.java` | `com.hyrrapp.modules.company.entity` | Message body, attachments, status | Standardized into generic canonical `Message` model with scalar IDs. |
| `VerificationMessageReadState.java` | `com.hyrrapp.modules.company.entity` | Participant read tracking | Reused as `MessageReadReceipt` and `ConversationParticipant`. |
| `FeatureEntitlementMatrixServiceImpl.java` | `com.hyrrapp.modules.billing.matrix` | Enforces `UNLIMITED_RECRUITER_MESSAGING` | InMail service inspects role/subscription claims without monolithic binding. |
| `SocialInternalController.java` | `hyrrapp-social-service` (:8090) | Checks `/internal/v1/social/is-blocked` | S2S HTTP client query to block check before message dispatch. |

### 2.2 Frontend UI Components

| File | Location | State | Migration Strategy |
|---|---|---|---|
| `messaging.html` | `static/app/user/messaging/messaging.html` | Static HTML layout with mock data, currently loads placeholder `interviews.js` | Update script imports to `messaging.js` and add dynamic DOM hooks. |
| `messaging.js` | `static/app/user/messaging/messaging.js` | Missing / Not implemented | Implement modular chat controller handling STOMP WebSocket connection, conversation switching, and real-time updates. |
| `messaging.api.js` | `static/app/user/messaging/messaging.api.js` | Missing / Not implemented | Implement REST and WebSocket API client connecting to `/api/v1/conversations/**`, `/api/v1/inmail/**`, and `/ws`. |

---

## 3. Gap Analysis

1. **Service Independence:** Messaging currently lacks an independent Spring Boot microservice runtime and reactor project.
2. **Canonical Universal Data Model:** Conversations are currently fragmented between company verification support tickets and admin communications. A unified `Conversation`, `ConversationParticipant`, `Message`, and `InMailMessage` schema is needed with scalar cross-service IDs (`userId`, `companyId`).
3. **STOMP Subscription Authorization:** The existing monolith `WebSocketAuthInterceptor` validates tokens on CONNECT, but does not intercept SUBSCRIBE to prevent unauthorized access to foreign `/topic/conversations/{id}` channels.
4. **Relationship Integrity Check:** Message dispatch must query `hyrrapp-social-service` to reject messages between blocked participants.
5. **Transactional Outbox:** Real-time messages must be durably stored in PostgreSQL (or H2 in test) and emit transactional outbox events (`MESSAGE_SENT`, `INMAIL_RECEIVED`) for downstream notification relay.
6. **Gateway Routing:** API Gateway must route `/api/v1/conversations/**`, `/api/v1/messages/**`, `/api/v1/inmail/**`, `/internal/v1/messaging/**`, and WebSocket `/ws/**` to port 8091.

---

## 4. Planned Microservice Architecture (`hyrrapp-messaging-service`)

- **Port:** 8091
- **Aggregator Reactor:** Register in `services/pom.xml` as 10th child module.
- **Persistence Boundary:**
  - `conversations`
  - `conversation_participants`
  - `messages`
  - `message_attachments`
  - `message_read_receipts`
  - `inmail_messages`
  - `messaging_outbox_events`
- **Zero Port 5432 Rule:** All tests and runtime configurations will use isolated in-memory test databases (`jdbc:h2:mem:messaging_db;MODE=PostgreSQL`).
- **Gateway Cutover:** `cutoverMessaging` toggle in `hyrrapp-gateway`.
