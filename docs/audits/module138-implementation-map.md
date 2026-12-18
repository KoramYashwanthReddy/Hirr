# Module 138 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/omnichannel-support-continuity-catalog.json`
```json
{
  "system": "HirrApp Ultimate Enterprise Support Platform",
  "phase": 138,
  "module": {
    "id": 138,
    "moduleNumber": 138,
    "code": "MODULE-138",
    "title": "Omnichannel Support Communication & Conversation Continuity",
    "status": "ACTIVE",
    "version": "1.0.0",
    "mission": "Enable HirrApp users and authorized support agents to begin and continue support conversations seamlessly across verified channels (IN_APP, EMAIL, LIVE_CHAT) while preserving message history, delivery evidence, tenant isolation, communication consent, and idempotency."
  },
  "governance": {
    "invariants": [
      {
        "id": "INV-OMN-01",
        "code": "INV-OMN-01",
        "title": "Honest Channel Availability & Evidence-Based Delivery Status Semantics",
        "description": "Unconfigured external providers (e.g., SMS_GATEWAY, WHATSAPP_BUSINESS) must be reported as UNCONFIGURED/unavailable rather than simulated as operational. SENT (provider accepted request) must never be conflated with DELIVERED (delivery receipt confirmed), and channels without read receipts (such as EMAIL) must never fabricate a READ status."
      },
      {
        "id": "INV-OMN-02",
        "code": "INV-OMN-02",
        "title": "Verified Identity Mapping, Anti-Impersonation & Strict Tenant Isolation",
        "description": "External or cross-channel messages may attach to an existing private support conversation only when the sender endpoint is VERIFIED for that HirrApp user and matches the conversation's companyId. Unverified endpoints are isolated into verification-pending intake and never disclose whether another user holds a private case."
      },
      {
        "id": "INV-OMN-03",
        "code": "INV-OMN-03",
        "title": "Deterministic Conversation Continuity Without Heuristic Text Merging",
        "description": "Cross-channel continuation requires an explicit verified correlation signal (authenticated session, conversationId, ticketReference, or RFC-5322 In-Reply-To message token). Conversations are never merged based on similar subject lines, body text, or unverified email similarity."
      },
      {
        "id": "INV-OMN-04",
        "code": "INV-OMN-04",
        "title": "Authenticated Inbound Webhook Validation, Replay Defense & Idempotency",
        "description": "Inbound provider webhooks require cryptographic HMAC signature verification, timestamp replay window validation, payload size bounds, and persistent deduplication by providerEventId and externalMessageId. Inbound message content never triggers automatic execution of privileged actions."
      },
      {
        "id": "INV-OMN-05",
        "code": "INV-OMN-05",
        "title": "Communication Preferences, Consent Enforcement & Attachment Safety",
        "description": "Outbound delivery verifies customer channel opt-in/consent and channel-specific attachment size, MIME type, and security scan status before dispatch. Disallowed formats (.exe, .bat, .sh, .js) and unauthorized cross-tenant attachment downloads are strictly blocked."
      },
      {
        "id": "INV-OMN-06",
        "code": "INV-OMN-06",
        "title": "Bounded Retry Policy, Failure Classification & Ambiguous Timeout Reconciliation",
        "description": "Permanent delivery failures (INVALID_DESTINATION, PERMANENT_REJECTION, INVALID_MESSAGE_CONTENT) are never retried. Transient failures use bounded retries with backoff, and AMBIGUOUS_TIMEOUT deliveries require state reconciliation before retry to prevent duplicate outbound sends."
      },
      {
        "id": "INV-OMN-07",
        "code": "INV-OMN-07",
        "title": "Controlled Cross-Channel Agent Handoff & Duplicate-Reply Prevention",
        "description": "Switching a conversation's active channel requires a verified customer endpoint on the target channel, active channel consent, and an operational provider adapter, while preserving conversationId, ticketReference, agent assignment, and outbound idempotency keys."
      },
      {
        "id": "INV-OMN-08",
        "code": "INV-OMN-08",
        "title": "Internal Note Confidentiality & Auditor Zero-Mutation Guard",
        "description": "Internal support notes (INTERNAL visibility) are never exposed in customer timelines, outbound channel dispatches, or channel handoffs. ROLE_SUPPORT_AUDITOR / ROLE_AUDITOR is strictly read-only across all omnichannel mutation endpoints."
      }
    ],
    "supportedChannels": [
      {
        "channelId": "IN_APP",
        "displayName": "HirrApp Authenticated In-App Support",
        "direction": "BIDIRECTIONAL",
        "operational": true,
        "providerStatus": "CONFIGURED_INTERNAL",
        "supportsReadReceipts": true,
        "maxAttachmentSizeBytes": 10485760
      },
      {
        "channelId": "EMAIL",
        "displayName": "Enterprise Support Email Relay",
        "direction": "BIDIRECTIONAL",
        "operational": true,
        "providerStatus": "CONFIGURED_SMTP_WEBHOOK",
        "supportsReadReceipts": false,
        "maxAttachmentSizeBytes": 10485760
      },
      {
        "channelId": "LIVE_CHAT",
        "displayName": "HirrApp Web Live Chat",
        "direction": "BIDIRECTIONAL",
        "operational": true,
        "providerStatus": "CONFIGURED_WEBSOCKET",
        "supportsReadReceipts": true,
        "maxAttachmentSizeBytes": 5242880
      },
      {
        "channelId": "SMS_GATEWAY",
        "displayName": "External SMS Gateway",
        "direction": "BIDIRECTIONAL",
        "operational": false,
        "providerStatus": "UNCONFIGURED",
        "supportsReadReceipts": false,
        "maxAttachmentSizeBytes": 0
      },
      {
        "channelId": "WHATSAPP_BUSINESS",
        "displayName": "WhatsApp Business Cloud API",
        "direction": "BIDIRECTIONAL",
        "operational": false,
        "providerStatus": "UNCONFIGURED",
        "supportsReadReceipts": true,
        "maxAttachmentSizeBytes": 0
      }
    ]
  },
  "capabilities": [
    {
      "id": "CAP-OMN-CATALOG",
      "name": "Omnichannel Architecture Catalog & Channel Availability Registry",
      "endpoint": "/api/v1/support/omnichannel/catalog"
    },
    {
      "id": "CAP-OMN-CHANNELS",
      "name": "Configured & Unconfigured Channel Status Inspection",
      "endpoint": "/api/v1/support/omnichannel/channels"
    },
    {
      "id": "CAP-OMN-CONTINUITY",
      "name": "Unified Cross-Channel Conversation & Timeline Retrieval",
      "endpoint": "/api/v1/support/omnichannel/conversations/{ticketReference}"
    },
    {
      "id": "CAP-OMN-OUTBOUND",
      "name": "Consent-Verified Outbound Channel Dispatch & Idempotency",
      "endpoint": "/api/v1/support/omnichannel/conversations/{ticketReference}/messages"
    },
    {
      "id": "CAP-OMN-INBOUND",
      "name": "Authenticated Inbound Webhook & Message Normalization Pipeline",
      "endpoint": "/api/v1/support/omnichannel/webhooks/inbound"
    },
    {
      "id": "CAP-OMN-STATUS-CALLBACK",
      "name": "Evidence-Based Provider Delivery Status Callback & Reconciliation",
      "endpoint": "/api/v1/support/omnichannel/webhooks/delivery-status"
    },
    {
      "id": "CAP-OMN-HANDOFF",
      "name": "Verified Cross-Channel Agent Handoff",
      "endpoint": "/api/v1/support/omnichannel/conversations/{ticketReference}/handoff"
    },
    {
      "id": "CAP-OMN-RETRY",
      "name": "Bounded Delivery Retry & Ambiguous Timeout Reconciliation",
      "endpoint": "/api/v1/support/omnichannel/messages/{messageId}/retry"
    },
    {
      "id": "CAP-OMN-PREFERENCES",
      "name": "Customer Channel Preferences, Consent & Verified Identity Management",
      "endpoint": "/api/v1/support/omnichannel/preferences"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_52__omnichannel_support_communication_conversation_continuity.sql` (tables: app_omnichannel_channel_configs, app_omnichannel_verified_identities, app_omnichannel_preferences, app_omnichannel_messages, app_omnichannel_handoffs, app_omnichannel_webhook_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/omnichannel/controller/OmnichannelSupportContinuityController.java`
  - Endpoints: /api/v1/support/omnichannel/api/v1/support/omnichannel, /api/v1/support/omnichannel/catalog, /api/v1/support/omnichannel/channels, /api/v1/support/omnichannel/conversations/{ticketReference}, /api/v1/support/omnichannel/conversations/{ticketReference}/messages, /api/v1/support/omnichannel/conversations/{ticketReference}/handoff, /api/v1/support/omnichannel/webhooks/inbound, /api/v1/support/omnichannel/webhooks/delivery-status, /api/v1/support/omnichannel/messages/{messageId}/retry, /api/v1/support/omnichannel/preferences, /api/v1/support/omnichannel/identities, /api/v1/support/omnichannel/metrics
  - Methods: getCatalog, getChannelCapabilities, getConversationContinuityView, sendOutboundMessage, initiateChannelHandoff, processInboundWebhook, processDeliveryStatusCallback, reconcileAndRetryDelivery, getCustomerPreferences, updateCustomerPreferences, registerVerifiedIdentity, getOperationalMetrics
- `src/main/java/com/hyrrapp/modules/support/omnichannel/service/impl/OmnichannelSupportContinuityServiceImpl.java`
  - Constants: MAX_WEBHOOK_REPLAY_WINDOW_SECONDS = 300L; MAX_INBOUND_CONTENT_LENGTH = 10000; PERMANENT_FAILURE_CATEGORIES = Set.of(
            "INVALID_DESTINATION",
            "PERMANENT_REJECTION",
            "INVALID_MESSAGE_CONTENT",
            "INVALID_CREDENTIALS"
    ); TRANSIENT_FAILURE_CATEGORIES = Set.of(
            "TEMPORARY_PROVIDER_OUTAGE",
            "RATE_LIMIT",
            "RECIPIENT_UNAVAILABLE"
    ); DISALLOWED_ATTACHMENT_EXTENSIONS = Set.of(
            ".exe", ".bat", ".cmd", ".sh", ".ps1", ".vbs", ".js", ".msi", ".dll", ".scr"
    ); REPLY_TO_TICKET_PATTERN = Pattern.compile(
            "(?:support\\+|hirr\\.)((?:TKT|HIRR|TICK)-[A-Z0-9-]+)",
            Pattern.CASE_INSENSITIVE
    )
  - Methods: getCatalog, getChannelCapabilities, getConversationContinuityView, sendOutboundMessage, processInboundWebhook, processDeliveryStatusCallback, reconcileAndRetryDelivery, initiateChannelHandoff, getCustomerPreferences, updateCustomerPreferences, registerVerifiedIdentity, getOperationalMetrics, computeInboundWebhookSignature, computeDeliveryStatusWebhookSignature
