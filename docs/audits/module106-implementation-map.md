# Module 106 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/distributed-tracing-correlation-structured-logging-catalog.json`
```json
{
  "module": "MODULE_106_DISTRIBUTED_TRACING_CORRELATION_IDS_STRUCTURED_LOGGING",
  "phase": "PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE",
  "title": "Distributed Tracing, Correlation IDs & Centralized Structured Logging",
  "version": "1.0.0",
  "domains": [
    {
      "id": "REQUEST_CORRELATION",
      "name": "Request Correlation ID Management",
      "description": "Lifecycle management of unique correlation and request identifiers across inbound HTTP requests, asynchronous tasks, and outbound boundaries.",
      "headers": {
        "primary": "X-Request-ID",
        "correlation": "X-Correlation-ID",
        "traceparent": "traceparent"
      },
      "validation": {
        "pattern": "^[a-zA-Z0-9\\-_]{4,64}$",
        "maxLength": 64,
        "disallowCharacters": [
          "\r",
          "\n",
          "\t",
          " ",
          ";",
          "\"",
          "'"
        ],
        "fallback": "UUID_V4"
      }
    },
    {
      "id": "DISTRIBUTED_TRACING",
      "name": "W3C Distributed Tracing & Span Lifecycle",
      "description": "Standardized W3C Trace Context propagation, span hierarchies, probabilistic sampling, and fail-safe export dispatching.",
      "standards": [
        "W3C Trace Context (v00)",
        "B3 Header Fallback"
      ],
      "spanKinds": [
        "SERVER",
        "CLIENT",
        "INTERNAL"
      ],
      "sampling": {
        "strategy": "PROBABILISTIC",
        "defaultRate": 1,
        "configurable": true
      },
      "exporterTypes": [
        "in-memory",
        "otlp",
        "logging",
        "none"
      ]
    },
    {
      "id": "STRUCTURED_LOGGING",
      "name": "Centralized Structured Logging & MDC Lifecycle",
      "description": "Consistent JSON-formatted log emission in staging/production, human-readable console logging in development, and trusted server-side MDC management.",
      "mdcKeys": [
        "requestId",
        "correlationId",
        "traceId",
        "spanId",
        "tenantId",
        "clientIp",
        "userEmail",
        "jobId",
        "jobType",
        "operation"
      ],
      "productionSchema": {
        "timestamp": "ISO-8601 with timezone",
        "level": "INFO|WARN|ERROR|DEBUG",
        "service": "hyrrapp-backend",
        "logger": "class-name",
        "traceId": "32-hex-w3c",
        "spanId": "16-hex-w3c",
        "correlationId": "sanitized-uuid-or-id",
        "tenantId": "server-resolved-tenant",
        "clientIp": "safe-client-ip",
        "message": "redacted-newline-neutralized-string",
        "exception": "sanitized-single-stacktrace"
      }
    },
    {
      "id": "SENSITIVE_DATA_REDACTION",
      "name": "Sensitive Data Shielding & Redaction Engine",
      "description": "Automated scrubbing of credentials, tokens, credit cards, passwords, secrets, and database internals from logs, traces, and exception payloads.",
      "redactedCategories": [
        "PASSWORDS",
        "JWT_BEARER_TOKENS",
        "REFRESH_TOKENS",
        "API_KEYS_AND_SECRETS",
        "RAZORPAY_CREDENTIALS",
        "CREDIT_CARDS_AND_CVV",
        "OTP_AND_VERIFICATION_CODES",
        "DATABASE_INTERNALS_AND_CREDENTIALS"
      ]
    },
    {
      "id": "OPERATIONAL_INVESTIGATION",
      "name": "Operational Investigation & Diagnostic Telemetry",
      "description": "Interactive operator investigation tools, span waterfall inspection, trace-to-log correlation, dynamic log level overrides, and simulated diagnostic traces.",
      "endpoints": [
        "GET /api/v1/support/observability/catalog",
        "GET /api/v1/support/observability/health",
        "GET /api/v1/support/observability/config",
        "POST /api/v1/support/observability/config/log-level",
        "GET /api/v1/support/observability/traces",
        "GET /api/v1/support/observability/traces/{traceId}",
        "POST /api/v1/support/observability/traces/simulate",
        "POST /api/v1/support/observability/redaction/test"
      ]
    }
  ],
  "invariants": [
    {
      "id": "INV-OBS-01",
      "name": "Safe Request Correlation ID Guarantee",
      "description": "Incoming correlation IDs must be validated against safe bounded regex. Any malformed, blank, oversized, or control-character-bearing identifier must fallback to an unpredictable random UUID. Response headers must always return both X-Request-ID and X-Correlation-ID."
    },
    {
      "id": "INV-OBS-02",
      "name": "W3C Trace Context Standard Compliance",
      "description": "Traceparent headers must follow W3C traceparent version 00 format with 32-hex trace ID and 16-hex span ID. Spans must preserve parent-child hierarchy across service and execution boundaries."
    },
    {
      "id": "INV-OBS-03",
      "name": "Strict Context Cleanup & Zero Leakage",
      "description": "All MDC and ThreadLocal trace context variables must be cleaned up in finally blocks upon request or task completion to prevent thread pool contamination."
    },
    {
      "id": "INV-OBS-04",
      "name": "Asynchronous Execution Context Propagation",
      "description": "Task decorators must capture a snapshot of parent MDC and active trace context, restore it on worker threads, and guarantee cleanup without leaking into pooled sibling threads."
    },
    {
      "id": "INV-OBS-05",
      "name": "Independent Background Job Operation Context",
      "description": "Independently scheduled background jobs must instantiate fresh root correlation and trace contexts with distinct jobId and jobType rather than inheriting stale web request context."
    },
    {
      "id": "INV-OBS-06",
      "name": "Zero Sensitive Data Exposure in Logs & Traces",
      "description": "All logging streams and span tags must pass through SensitiveDataRedactor, masking passwords, JWTs, API keys, secrets, payment data, and database internals. Newlines in user input must be sanitized to prevent CWE-117 log injection."
    },
    {
      "id": "INV-OBS-07",
      "name": "Low Cardinality Instrumentation Principle",
      "description": "Span names and structured log tags must use normalized route patterns (e.g. /api/v1/jobs/{id}) rather than high-cardinality raw identifiers, sensitive user data, or query parameters."
    },
    {
      "id": "INV-OBS-08",
      "name": "Fail-Safe Telemetry Non-Disruption",
      "description": "Tracing, logging, or exporter errors must never cause HTTP requests, background jobs, or business transactions to fail. Exporters must handle connection errors gracefully."
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_20__distributed_tracing_correlation_ids_centralized_structured_logging.sql` (tables: support_observability_investigation_traces, support_observability_logging_configs)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/observability/controller/SupportObservabilityController.java`
  - Endpoints: /catalog, /health, /config, /config/log-level, /traces, /traces/{traceId}, /traces/simulate, /redaction/test
  - Methods: getCatalog, getHealth, getConfig, updateLogLevel, getTraces, getTraceDetail, simulateTrace, testRedaction
- `src/main/java/com/hyrrapp/common/observability/dto/ObservabilityCatalogDto.java`
- `src/main/java/com/hyrrapp/common/observability/dto/UpdateLogLevelRequest.java`
- `src/main/java/com/hyrrapp/common/observability/entity/ObservabilityInvestigationTraceEntity.java`
- `src/main/java/com/hyrrapp/common/observability/entity/ObservabilityLoggingConfigEntity.java`
- `src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java`
  - Constants: REDACTED_MARKER = "[REDACTED]"; PASSWORD_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|pass|newPassword|confirmPassword|currentPassword|clientSecret)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    ); JWT_BEARER_PATTERN = Pattern.compile(
            "Bearer\\s+[A-Za-z0-9-_=]+\\.[A-Za-z0-9-_=]+\\.?[A-Za-z0-9-_.+/=]*",
            Pattern.CASE_INSENSITIVE
    ); TOKEN_PATTERN = Pattern.compile(
            "(?i)(\"?(?:refreshToken|token|apiKey|secret|privateKey|internalServiceKey|keySecret|webhookSecret|razorpayKeySecret|razorpayWebhookSecret)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    ); RAZORPAY_KEY_PATTERN = Pattern.compile(
            "\\b(rzp_(?:live|test)_[A-Za-z0-9]{10,24})\\b"
    ); OTP_PATTERN = Pattern.compile(
            "(?i)(\"?(?:otp|verificationCode|securityCode)\"?\\s*[:=]\\s*\")([^\"]+)(\")",
            Pattern.CASE_INSENSITIVE
    ); CREDIT_CARD_PATTERN = Pattern.compile(
            "\\b(?:4[0-9]{12}(?:[0-9]{3})?|5[1-5][0-9]{14}|3[47][0-9]{13}|6(?:011|5[0-9]{2})[0-9]{12})\\b"
    ); CVV_PATTERN = Pattern.compile(
            "(?i)(\"?(?:cvv|cvc|cardVerificationValue)\"?\\s*[:=]\\s*\"?)([0-9]{3,4})(\"?)",
            Pattern.CASE_INSENSITIVE
    ); UNQUOTED_PARAM_PATTERN = Pattern.compile(
            "(?i)(\\b(?:password|pass|newPassword|confirmPassword|currentPassword|clientSecret|refreshToken|token|apiKey|secret|privateKey|internalServiceKey|keySecret|webhookSecret|razorpayKeySecret|razorpayWebhookSecret|otp)\\s*[:=]\\s*)([^\"'\\s,; EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9_.+-])[a-zA-Z0-9_.+-]*@([a-zA-Z0-9-]+\\.[a-zA-Z0-9-.]+)"
    )
  - Methods: redact, maskEmail, sanitizeExceptionMessage, sanitizeExceptionMessage, sanitizeLogMessage
- `src/main/java/com/hyrrapp/common/observability/repository/ObservabilityInvestigationTraceRepository.java`
- `src/main/java/com/hyrrapp/common/observability/repository/ObservabilityLoggingConfigRepository.java`
- `src/main/java/com/hyrrapp/common/observability/service/ObservabilityInvestigationService.java`
- `src/main/java/com/hyrrapp/common/observability/service/impl/ObservabilityInvestigationServiceImpl.java`
  - Methods: getObservabilityCatalog, getObservabilityConfig, updateLogLevel, getRecentTraces, getTraceDetail, simulateCorrelatedTrace, testRedaction, executeWithJobContext, executeWithRetry
- `src/main/java/com/hyrrapp/config/CorrelationContext.java`
  - Constants: MDC_KEY_REQUEST_ID = "requestId"; MDC_KEY_CORRELATION_ID = "correlationId"; MDC_KEY_TRACE_ID = "traceId"; MDC_KEY_SPAN_ID = "spanId"; MDC_KEY_USER_EMAIL = "userEmail"; MDC_KEY_JOB_ID = "jobId"; MDC_KEY_JOB_TYPE = "jobType"; HEADER_REQUEST_ID = "X-Request-ID"; HEADER_CORRELATION_ID = "X-Correlation-ID"; HEADER_TRACEPARENT = "traceparent"; SAFE_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{4,64}$")
  - Methods: sanitizeOrGenerate, getCorrelationId, getRequestId, getTraceId, getSpanId, getTraceparent, setCorrelationId, setContext, clear, runWithCorrelation, callWithCorrelation
- `src/main/java/com/hyrrapp/config/CorrelationFilter.java`
  - Constants: CORRELATION_HEADER = CorrelationContext.HEADER_REQUEST_ID; ALT_CORRELATION_HEADER = CorrelationContext.HEADER_CORRELATION_ID
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
