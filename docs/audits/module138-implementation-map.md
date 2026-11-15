# Module 138 — Omnichannel Support Communication & Conversation Continuity: Phase One Audit & Implementation Map

## 1. Repository Audit Summary

### 1.1 Existing Support, Conversation & Channel Infrastructure Inspected
- **Tickets & Lifecycle**: `SupportTicketService` (`com.hyrrapp.modules.support.ticket.service`), `TicketHistoryService`, `TicketLifecycleMutationService`.
- **Canonical Conversations & Public Messages**: `SupportConversationService` & `SupportConversationServiceImpl` (`com.hyrrapp.modules.support.conversation.service.impl`) managing `SupportConversationDto` and `SupportMessageDto` keyed by `ticketReference`.
- **Internal Notes**: `SupportNoteService` (`com.hyrrapp.modules.support.notes.service`) managing internal agent notes (`INTERNAL` visibility, strictly isolated from customer responses).
- **Email Channel**: `SupportEmailChannelService` & `SupportEmailChannelServiceImpl` (`com.hyrrapp.modules.support.email.service.impl`) handling `InboundEmailRequest`, `EmailDeliveryRecordDto`, and RFC-5322 thread correlation (`support+<ref>@`, `In-Reply-To`, subject `[HIRR-...]`).
- **Live Chat Channel**: `SupportChatService` & `SupportChatServiceImpl` (`com.hyrrapp.modules.support.chat.service.impl`) handling `ChatSessionDto`, `ChatMessageDto`, and `convertChatToTicket`.
- **Delivery & Retry Governance**: `CommunicationDeliveryService` and `ReliableDeliveryService` (`com.hyrrapp.modules.support.delivery.service`) defining `DeliveryState` and `FailureClassification`.
- **Cross-Channel Identity Resolution**: `CrossChannelIdentityResolutionService` & `CrossChannelIdentityResolutionServiceImpl` (`com.hyrrapp.modules.support.identityresolution.service.impl`) managing `ChannelIdentityDto` (`IN_APP`, `EMAIL`, `LIVE_CHAT`) and `ChannelIdentityVerificationStatus`.
- **Attachment Validation & Security**: `SupportAttachmentService`, `AttachmentValidationPipelineImpl`, and `RuleBasedAttachmentScanner` (`com.hyrrapp.modules.support.attachment`).
- **Cross-Module Integrations Reused**:
  - **Module 129**: Idempotent event/message deduplication patterns.
  - **Module 132**: Operational reliability & delivery failure telemetry.
  - **Module 134**: Tamper-evident audit event recording (`EnterpriseAuditIntegrityService`).
  - **Module 136**: AI Case Copilot (`SupportCaseCopilotService`) for optional context-aware conversation continuity without bypassing visibility rules.
  - **Module 137**: Customer Self-Service Portal (`CustomerSelfServicePortalService`) escalations flowing into unified support conversations.

---

## 2. Gap Analysis & Required Enhancements for Module 138

1. **Durable JPA Persistence for Omnichannel Continuity (`V295_52`)**:
   - Existing `SupportConversationServiceImpl`, `SupportEmailChannelServiceImpl`, `SupportChatServiceImpl`, and `CrossChannelIdentityResolutionServiceImpl` store records in in-memory maps.
   - Module 138 introduces durable PostgreSQL tables (`app_omnichannel_channel_configs`, `app_omnichannel_verified_identities`, `app_omnichannel_preferences`, `app_omnichannel_messages`, `app_omnichannel_handoffs`, and `app_omnichannel_webhook_events`) while synchronizing seamlessly with `SupportConversationService` and `SupportTicketService`.
2. **Honest Channel Capability & Availability Registry (`INV-OMN-01`)**:
   - Explicitly tracks which channels are operational (`IN_APP`, `EMAIL`, `LIVE_CHAT`) vs. unconfigured external gateways (`SMS_GATEWAY`, `WHATSAPP_BUSINESS` marked `UNCONFIGURED` / `operational = false`).
   - Enforces channel-specific status capabilities: `EMAIL` supports `ACCEPTED`, `QUEUED`, `SENDING`, `SENT`, `DELIVERED`, `FAILED`, `RETRY_PENDING`, `CANCELLED`, but **never** fabricates `READ` status (`supportsReadReceipts = false`).
   - Never conflates `SENT` (accepted by provider) with `DELIVERED` (confirmed by delivery receipt webhook).
3. **Verified Identity Mapping & Anti-Impersonation Continuity (`INV-OMN-02`, `INV-OMN-03`)**:
   - Inbound and cross-channel messages are matched to an existing conversation only when backed by a `VERIFIED` endpoint identity for the same customer and tenant (`companyId`) plus a valid correlation reference (`ticketReference`, `conversationId`, or verified `In-Reply-To` token).
   - Never merges conversations based on similar subject/body text or unverified email similarity.
4. **Authenticated Inbound Webhooks, Replay Defense & Idempotency (`INV-OMN-04`)**:
   - Verifies HMAC-SHA256 webhook signatures, enforces a 300-second timestamp replay window, validates payload size bounds, and deduplicates by `(provider_name, provider_event_id)` and `(channel_id, external_message_id)`.
   - Never automatically executes account/billing/security mutations requested inside inbound message text.
5. **Consent-Aware Outbound Delivery, Failure Classification & Ambiguous Timeout Reconciliation (`INV-OMN-05`, `INV-OMN-06`)**:
   - Verifies recipient identity, tenant match, channel availability, attachment rules, and customer communication preferences/consent before sending.
   - Distinguishes transient failures (`TEMPORARY_PROVIDER_OUTAGE`, `RATE_LIMIT`, `RECIPIENT_UNAVAILABLE`) eligible for bounded backoff retries (`maxRetries = 3`) from permanent failures (`INVALID_DESTINATION`, `PERMANENT_REJECTION`, `INVALID_MESSAGE_CONTENT`) and `AMBIGUOUS_TIMEOUT` (which requires provider state reconciliation before any re-submission to prevent duplicate sends).
6. **Controlled Agent Channel Handoff & Internal Note Isolation (`INV-OMN-07`, `INV-OMN-08`)**:
   - Allows authorized support agents to switch a conversation's active channel while preserving `conversationId`, `ticketReference`, SLA state, and history, verifying target channel ownership and consent, and strictly stripping `INTERNAL` notes from all customer-facing timelines and outbound dispatches.

