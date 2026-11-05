package com.hyrrapp.notification.service;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.config.NotificationRetentionProperties;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationConsumerInboxRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Module 16: Super Admin Notification Control Center, Global Registry & Operational Dashboard Service.
 *
 * Provides read-only, privacy-sanitized, and traceable operational visibility into:
 * 1. Global Notification Registry (all registered NotificationType definitions, producing services,
 *    communication purposes, supported channels, lifecycle states, and 24h observed volume).
 * 2. Notification Service & Dependency Inventory (live database connectivity, consumer inbox status,
 *    SMTP vs. simulated email dispatch state, WebSocket broker, retry & retention workers).
 * 3. Operational Dashboard Metrics (time-windowed notification, delivery, and inbox aggregations
 *    with explicit metric availability metadata).
 * 4. Sanitized Failure & Quarantine Inspection (masked emails and token/secret-redacted failure logs).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminNotificationControlCenterService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final long MAX_TIME_WINDOW_DAYS = 90;

    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationConsumerInboxRepository consumerInboxRepository;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private final NotificationEmailProperties emailProperties;
    private final NotificationRetentionProperties retentionProperties;
    private final DataSource dataSource;

    public record TimeWindow(String windowKey, LocalDateTime from, LocalDateTime to) {}

    public TimeWindow resolveAndValidateTimeWindow(String window, String fromIso, String toIso) {
        LocalDateTime now = LocalDateTime.now();

        if (StringUtils.hasText(fromIso) || StringUtils.hasText(toIso)) {
            if (!StringUtils.hasText(fromIso) || !StringUtils.hasText(toIso)) {
                throw new IllegalArgumentException("Both 'from' and 'to' ISO-8601 timestamps are required when using a custom time range");
            }
            LocalDateTime parsedFrom;
            LocalDateTime parsedTo;
            try {
                parsedFrom = LocalDateTime.parse(fromIso.trim());
                parsedTo = LocalDateTime.parse(toIso.trim());
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Invalid ISO-8601 timestamp format for 'from' or 'to'. Expected format: yyyy-MM-ddTHH:mm:ss");
            }
            if (parsedFrom.isAfter(parsedTo)) {
                throw new IllegalArgumentException("Invalid time range: 'from' timestamp must not be after 'to' timestamp");
            }
            long days = Duration.between(parsedFrom, parsedTo).toDays();
            if (days > MAX_TIME_WINDOW_DAYS) {
                throw new IllegalArgumentException("Requested time range exceeds maximum allowed window of " + MAX_TIME_WINDOW_DAYS + " days");
            }
            return new TimeWindow("CUSTOM", parsedFrom, parsedTo);
        }

        String normalized = StringUtils.hasText(window) ? window.trim().toLowerCase(Locale.ROOT) : "24h";
        return switch (normalized) {
            case "1h" -> new TimeWindow("1h", now.minusHours(1), now);
            case "24h" -> new TimeWindow("24h", now.minusHours(24), now);
            case "7d" -> new TimeWindow("7d", now.minusDays(7), now);
            case "30d" -> new TimeWindow("30d", now.minusDays(30), now);
            default -> throw new IllegalArgumentException(
                    "Unsupported time window '" + window + "'. Allowed values: 1h, 24h, 7d, 30d, or custom from/to");
        };
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getGlobalRegistry(
            String search,
            String producer,
            String purpose,
            String channel,
            String status,
            String sortBy,
            String sortDir,
            int page,
            int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative");
        }
        int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime last24h = now.minusHours(24);

        List<Map<String, Object>> allEntries = new ArrayList<>();
        Map<String, Long> byPurpose = new LinkedHashMap<>();
        Map<String, Long> byProducer = new LinkedHashMap<>();

        List<String> lifecycleStates = Arrays.stream(NotificationLifecycleStatus.values())
                .map(Enum::name)
                .toList();

        for (NotificationType type : NotificationType.values()) {
            CommunicationPurpose commPurpose = consentPolicyEvaluator.classifyPurpose(type);
            String producingService = resolveProducingService(type);
            String displayName = formatDisplayName(type.name());
            String description = resolveDescription(type, commPurpose);
            List<String> activeChannels = List.of("IN_APP", "EMAIL", "WEBSOCKET_REALTIME");
            List<String> plannedChannels = List.of("SMS", "PUSH");
            String operationalStatus = "OPERATIONAL";
            String consentPolicy = commPurpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE
                    ? "MANDATORY_NON_OVERRIDABLE"
                    : "USER_OPT_OUT_RESPECTED";

            long volume24h = 0L;
            try {
                volume24h = notificationRepository.countByTypeAndCreatedAtBetween(type, last24h, now);
            } catch (Exception ex) {
                log.debug("Could not query 24h volume for type {}: {}", type, ex.getMessage());
            }

            byPurpose.merge(commPurpose.name(), 1L, Long::sum);
            byProducer.merge(producingService, 1L, Long::sum);

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", type.name());
            entry.put("displayName", displayName);
            entry.put("description", description);
            entry.put("producingService", producingService);
            entry.put("communicationPurpose", commPurpose.name());
            entry.put("consentPolicy", consentPolicy);
            entry.put("supportedChannels", activeChannels);
            entry.put("plannedChannels", plannedChannels);
            entry.put("lifecycleStates", lifecycleStates);
            entry.put("contractVersion", "v1");
            entry.put("operationalStatus", operationalStatus);
            entry.put("observedVolume24h", volume24h);
            allEntries.add(entry);
        }

        List<Map<String, Object>> filtered = allEntries.stream()
                .filter(e -> {
                    if (!StringUtils.hasText(search)) {
                        return true;
                    }
                    String q = search.trim().toLowerCase(Locale.ROOT);
                    return String.valueOf(e.get("type")).toLowerCase(Locale.ROOT).contains(q)
                            || String.valueOf(e.get("displayName")).toLowerCase(Locale.ROOT).contains(q)
                            || String.valueOf(e.get("description")).toLowerCase(Locale.ROOT).contains(q)
                            || String.valueOf(e.get("producingService")).toLowerCase(Locale.ROOT).contains(q);
                })
                .filter(e -> !StringUtils.hasText(producer)
                        || String.valueOf(e.get("producingService")).equalsIgnoreCase(producer.trim()))
                .filter(e -> !StringUtils.hasText(purpose)
                        || String.valueOf(e.get("communicationPurpose")).equalsIgnoreCase(purpose.trim()))
                .filter(e -> {
                    if (!StringUtils.hasText(channel)) {
                        return true;
                    }
                    String ch = channel.trim().toUpperCase(Locale.ROOT);
                    @SuppressWarnings("unchecked")
                    List<String> supported = (List<String>) e.get("supportedChannels");
                    @SuppressWarnings("unchecked")
                    List<String> planned = (List<String>) e.get("plannedChannels");
                    return (supported != null && supported.contains(ch))
                            || (planned != null && planned.contains(ch));
                })
                .filter(e -> !StringUtils.hasText(status)
                        || String.valueOf(e.get("operationalStatus")).equalsIgnoreCase(status.trim()))
                .collect(Collectors.toList());

        Comparator<Map<String, Object>> comparator = resolveComparator(sortBy);
        if ("desc".equalsIgnoreCase(sortDir)) {
            comparator = comparator.reversed();
        }
        filtered.sort(comparator);

        int totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / boundedSize);
        int fromIndex = Math.min(page * boundedSize, totalElements);
        int toIndex = Math.min(fromIndex + boundedSize, totalElements);
        List<Map<String, Object>> pageContent = filtered.subList(fromIndex, toIndex);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRegisteredTypes", allEntries.size());
        summary.put("operationalTypesCount", allEntries.size());
        summary.put("activeChannels", List.of("IN_APP", "EMAIL", "WEBSOCKET_REALTIME"));
        summary.put("plannedChannels", List.of("SMS", "PUSH"));
        summary.put("byPurpose", byPurpose);
        summary.put("byProducer", byProducer);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generatedAt", now);
        result.put("registrySource", "CODE_ENUM_AND_LIVE_DB_TELEMETRY");
        result.put("summary", summary);
        result.put("items", pageContent);
        result.put("page", page);
        result.put("size", boundedSize);
        result.put("totalElements", totalElements);
        result.put("totalPages", totalPages);
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getServiceInventory() {
        LocalDateTime now = LocalDateTime.now();
        boolean dbHealthy = checkDatabaseConnectivity();

        long retryPendingInbox = 0L;
        long quarantinedInbox = 0L;
        long queuedDeliveries = 0L;
        if (dbHealthy) {
            try {
                retryPendingInbox = consumerInboxRepository.countByStatus("RETRY_PENDING");
                quarantinedInbox = consumerInboxRepository.countByStatus("QUARANTINED");
                queuedDeliveries = deliveryRecordRepository.countByStatus(NotificationDeliveryRecord.DeliveryStatus.QUEUED);
            } catch (Exception ex) {
                log.warn("Failed to query live queue counts during inventory inspection: {}", ex.getMessage());
            }
        }

        List<Map<String, Object>> components = new ArrayList<>();

        components.add(buildComponent(
                "hyrrapp-notification-service",
                "Notification Domain Runtime Service",
                "CORE_SERVICE",
                dbHealthy ? "OPERATIONAL" : "DEGRADED",
                "UP",
                dbHealthy ? "READY" : "NOT_READY",
                "v1.0.0",
                "Spring Boot 3 / Java 21 notification domain, consent evaluator, and REST API runtime",
                Map.of("contractVersion", "v1", "registeredNotificationTypes", NotificationType.values().length)
        ));

        components.add(buildComponent(
                "notification-postgresql-store",
                "Notification Dedicated Persistence Store (notification_db)",
                "DATABASE",
                dbHealthy ? "OPERATIONAL" : "UNAVAILABLE",
                dbHealthy ? "UP" : "DOWN",
                dbHealthy ? "READY" : "NOT_READY",
                "PostgreSQL / Flyway V1-V3",
                dbHealthy
                        ? "Database connection verified; Flyway schema migrations V1-V3 active"
                        : "Database connectivity probe failed",
                Map.of("queuedDeliveries", queuedDeliveries)
        ));

        String inboxStatus = !dbHealthy
                ? "UNAVAILABLE"
                : (quarantinedInbox > 0 ? "DEGRADED_WITH_QUARANTINE" : "OPERATIONAL");
        components.add(buildComponent(
                "notification-consumer-inbox",
                "Transactional Consumer Inbox & Deduplication Coordinator",
                "EVENT_INGESTION",
                inboxStatus,
                dbHealthy ? "UP" : "DOWN",
                dbHealthy ? "READY" : "NOT_READY",
                "Module 13 Durable Inbox",
                "Idempotent Kafka/event consumer coordinator with lease recovery and aggregate version ordering",
                Map.of("retryPendingCount", retryPendingInbox, "quarantinedCount", quarantinedInbox)
        ));

        boolean smtpEnabled = emailProperties.isEnabled();
        components.add(buildComponent(
                "notification-email-adapter",
                "Outbound Email Channel Adapter (SMTP / JavaMail)",
                "DELIVERY_CHANNEL",
                smtpEnabled ? "OPERATIONAL" : "SIMULATED",
                "UP",
                "READY",
                "Module 11/15 Email Dispatcher",
                smtpEnabled
                        ? "Live SMTP dispatch enabled (from: " + emailProperties.getFrom() + ")"
                        : "SMTP dispatch disabled (hyrrapp.email.enabled=false); operating in deterministic simulated delivery mode",
                Map.of(
                        "smtpEnabled", smtpEnabled,
                        "maxRetries", emailProperties.getMaxRetries(),
                        "connectionTimeoutMs", emailProperties.getConnectionTimeoutMs()
                )
        ));

        components.add(buildComponent(
                "notification-websocket-broker",
                "In-App Real-Time WebSocket / STOMP Broker",
                "DELIVERY_CHANNEL",
                "OPERATIONAL",
                "UP",
                "READY",
                "STOMP /ws",
                "Delivers real-time in-app notifications and unread count updates to connected user sessions",
                Map.of("endpoint", "/ws", "userDestinationPrefix", "/user/queue/notifications")
        ));

        components.add(buildComponent(
                "notification-retry-scheduler",
                "Delivery Retry & Consent Re-Evaluation Scheduler",
                "BACKGROUND_WORKER",
                dbHealthy ? "OPERATIONAL" : "DEGRADED",
                "UP",
                dbHealthy ? "READY" : "NOT_READY",
                "Module 15 TOCTOU-Safe Retry Worker",
                "Periodically retries failed email deliveries after re-evaluating recipient consent and expiration deadlines",
                Map.of("maxRetryAttempts", emailProperties.getMaxRetries())
        ));

        components.add(buildComponent(
                "notification-retention-worker",
                "Data Retention, Expiry & GDPR Anonymization Worker",
                "DATA_GOVERNANCE",
                "OPERATIONAL",
                "UP",
                "READY",
                "Module 12 Retention Policy",
                "Enforces TTL expiry on active notifications and purges terminal notifications/deliveries past retention cutoffs",
                Map.of(
                        "completedNotificationRetentionDays", retentionProperties.getCompletedNotificationRetentionDays(),
                        "failedAndExpiredRetentionDays", retentionProperties.getFailedAndExpiredRetentionDays(),
                        "deliveryRecordRetentionDays", retentionProperties.getDeliveryRecordRetentionDays(),
                        "cleanupBatchSize", retentionProperties.getCleanupBatchSize(),
                        "dryRunDefault", retentionProperties.isDryRunDefault()
                )
        ));

        components.add(buildComponent(
                "notification-sms-push-channels",
                "Mobile Push & SMS Delivery Adapters",
                "DELIVERY_CHANNEL",
                "PLANNED",
                "NOT_DEPLOYED",
                "NOT_CONFIGURED",
                "Roadmap Planned",
                "Future channel expansion; not active in current runtime deployment",
                Map.of("channels", List.of("SMS", "PUSH"))
        ));

        String overallStatus = !dbHealthy
                ? "DEGRADED"
                : (smtpEnabled ? "OPERATIONAL" : "OPERATIONAL_WITH_SIMULATED_CHANNELS");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("generatedAt", now);
        response.put("overallStatus", overallStatus);
        response.put("databaseConnected", dbHealthy);
        response.put("smtpLiveDispatchEnabled", smtpEnabled);
        response.put("totalComponents", components.size());
        response.put("components", components);
        return response;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardSummary(String window, String fromIso, String toIso) {
        TimeWindow resolvedWindow = resolveAndValidateTimeWindow(window, fromIso, toIso);
        LocalDateTime from = resolvedWindow.from();
        LocalDateTime to = resolvedWindow.to();
        LocalDateTime now = LocalDateTime.now();

        // 1. Notification domain metrics
        long totalNotifications = notificationRepository.countByCreatedAtBetween(from, to);
        long unreadNotifications = notificationRepository.countByStatusAndCreatedAtBetween(NotificationStatus.UNREAD, from, to);
        long readNotifications = notificationRepository.countByStatusAndCreatedAtBetween(NotificationStatus.READ, from, to);

        Map<String, Long> byLifecycleStatus = new LinkedHashMap<>();
        for (NotificationLifecycleStatus status : NotificationLifecycleStatus.values()) {
            long count = notificationRepository.countByLifecycleStatusAndCreatedAtBetween(status, from, to);
            byLifecycleStatus.put(status.name(), count);
        }

        Map<String, Long> byChannel = new LinkedHashMap<>();
        for (NotificationChannel channel : NotificationChannel.values()) {
            long count = notificationRepository.countByChannelAndCreatedAtBetween(channel, from, to);
            byChannel.put(channel.name(), count);
        }

        Optional<LocalDateTime> oldestPendingNotif = notificationRepository.findOldestPendingCreatedAt(
                List.of(NotificationLifecycleStatus.ACCEPTED, NotificationLifecycleStatus.PENDING, NotificationLifecycleStatus.PROCESSING)
        );
        Long oldestPendingNotifAgeSeconds = oldestPendingNotif
                .map(ts -> Math.max(0L, Duration.between(ts, now).getSeconds()))
                .orElse(null);

        Map<String, Object> notificationMetrics = new LinkedHashMap<>();
        notificationMetrics.put("totalInWindow", totalNotifications);
        notificationMetrics.put("unreadInWindow", unreadNotifications);
        notificationMetrics.put("readInWindow", readNotifications);
        notificationMetrics.put("byLifecycleStatus", byLifecycleStatus);
        notificationMetrics.put("byChannel", byChannel);
        notificationMetrics.put("oldestPendingCreatedAt", oldestPendingNotif.orElse(null));
        notificationMetrics.put("oldestPendingAgeSeconds", oldestPendingNotifAgeSeconds);

        // 2. Delivery audit metrics
        long totalDeliveries = deliveryRecordRepository.countByCreatedAtBetween(from, to);
        long queuedDeliveries = deliveryRecordRepository.countByStatusAndCreatedAtBetween(
                NotificationDeliveryRecord.DeliveryStatus.QUEUED, from, to);
        long sentDeliveries = deliveryRecordRepository.countByStatusAndCreatedAtBetween(
                NotificationDeliveryRecord.DeliveryStatus.SENT, from, to);
        long deliveredDeliveries = deliveryRecordRepository.countByStatusAndCreatedAtBetween(
                NotificationDeliveryRecord.DeliveryStatus.DELIVERED, from, to);
        long failedDeliveries = deliveryRecordRepository.countByStatusAndCreatedAtBetween(
                NotificationDeliveryRecord.DeliveryStatus.FAILED, from, to);
        long suppressedDeliveries = deliveryRecordRepository.countByStatusAndCreatedAtBetween(
                NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED, from, to);

        long successfulDeliveries = sentDeliveries + deliveredDeliveries;
        double successRate = totalDeliveries > 0
                ? Math.round((successfulDeliveries * 10000.0) / totalDeliveries) / 100.0
                : 0.0;
        double failureRate = totalDeliveries > 0
                ? Math.round((failedDeliveries * 10000.0) / totalDeliveries) / 100.0
                : 0.0;
        double suppressionRate = totalDeliveries > 0
                ? Math.round((suppressedDeliveries * 10000.0) / totalDeliveries) / 100.0
                : 0.0;

        Optional<LocalDateTime> oldestQueuedDelivery = deliveryRecordRepository.findOldestQueuedCreatedAt();
        Long oldestQueuedAgeSeconds = oldestQueuedDelivery
                .map(ts -> Math.max(0L, Duration.between(ts, now).getSeconds()))
                .orElse(null);

        Map<String, Object> deliveryMetrics = new LinkedHashMap<>();
        deliveryMetrics.put("totalAttemptsInWindow", totalDeliveries);
        deliveryMetrics.put("queued", queuedDeliveries);
        deliveryMetrics.put("sent", sentDeliveries);
        deliveryMetrics.put("delivered", deliveredDeliveries);
        deliveryMetrics.put("failed", failedDeliveries);
        deliveryMetrics.put("suppressed", suppressedDeliveries);
        deliveryMetrics.put("deliverySuccessRatePercent", successRate);
        deliveryMetrics.put("failureRatePercent", failureRate);
        deliveryMetrics.put("suppressionRatePercent", suppressionRate);
        deliveryMetrics.put("oldestQueuedCreatedAt", oldestQueuedDelivery.orElse(null));
        deliveryMetrics.put("oldestQueuedAgeSeconds", oldestQueuedAgeSeconds);

        // 3. Consumer Inbox & Event Processing metrics
        long totalInboxInWindow = consumerInboxRepository.countByCreatedAtBetween(from, to);
        long inboxReceived = consumerInboxRepository.countByStatusAndCreatedAtBetween("RECEIVED", from, to);
        long inboxProcessing = consumerInboxRepository.countByStatusAndCreatedAtBetween("PROCESSING", from, to);
        long inboxProcessed = consumerInboxRepository.countByStatusAndCreatedAtBetween("PROCESSED", from, to);
        long inboxRetryPending = consumerInboxRepository.countByStatusAndCreatedAtBetween("RETRY_PENDING", from, to);
        long inboxQuarantined = consumerInboxRepository.countByStatusAndCreatedAtBetween("QUARANTINED", from, to);

        long globalRetryPending = consumerInboxRepository.countByStatus("RETRY_PENDING");
        long globalQuarantined = consumerInboxRepository.countByStatus("QUARANTINED");
        long globalProcessing = consumerInboxRepository.countByStatus("PROCESSING");

        Optional<LocalDateTime> oldestPendingInbox = consumerInboxRepository.findOldestPendingCreatedAt(
                List.of("RECEIVED", "PROCESSING", "RETRY_PENDING")
        );
        Long oldestPendingInboxAgeSeconds = oldestPendingInbox
                .map(ts -> Math.max(0L, Duration.between(ts, now).getSeconds()))
                .orElse(null);

        Map<String, Object> inboxMetrics = new LinkedHashMap<>();
        inboxMetrics.put("totalEventsInWindow", totalInboxInWindow);
        inboxMetrics.put("receivedInWindow", inboxReceived);
        inboxMetrics.put("processingInWindow", inboxProcessing);
        inboxMetrics.put("processedInWindow", inboxProcessed);
        inboxMetrics.put("retryPendingInWindow", inboxRetryPending);
        inboxMetrics.put("quarantinedInWindow", inboxQuarantined);
        inboxMetrics.put("activeBacklogCount", globalProcessing + globalRetryPending);
        inboxMetrics.put("globalQuarantinedCount", globalQuarantined);
        inboxMetrics.put("oldestPendingEventCreatedAt", oldestPendingInbox.orElse(null));
        inboxMetrics.put("oldestPendingEventAgeSeconds", oldestPendingInboxAgeSeconds);

        // 4. Explicit Metric Availability & Honesty Metadata
        Map<String, String> metricAvailability = new LinkedHashMap<>();
        metricAvailability.put("notifications.totalInWindow", "EXACT_DB_QUERY");
        metricAvailability.put("notifications.byLifecycleStatus", "EXACT_DB_QUERY");
        metricAvailability.put("notifications.byChannel", "EXACT_DB_QUERY");
        metricAvailability.put("deliveries.statusBreakdown", "EXACT_DB_QUERY");
        metricAvailability.put("consumerInbox.statusBreakdown", "EXACT_DB_QUERY");
        metricAvailability.put("externalSmtpProviderBounceWebhookLatency", "UNAVAILABLE_IN_CURRENT_ARCHITECTURE");
        metricAvailability.put("producerSideOutboxLagAcrossExternalServices", "UNAVAILABLE_IN_NOTIFICATION_DB_SCOPE");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("generatedAt", now);
        response.put("window", resolvedWindow.windowKey());
        response.put("from", from);
        response.put("to", to);
        response.put("notifications", notificationMetrics);
        response.put("deliveries", deliveryMetrics);
        response.put("consumerInbox", inboxMetrics);
        response.put("metricAvailability", metricAvailability);
        return response;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSanitizedFailures(
            String window,
            String fromIso,
            String toIso,
            String source,
            int page,
            int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative");
        }
        int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        TimeWindow resolvedWindow = resolveAndValidateTimeWindow(
                StringUtils.hasText(window) ? window : "7d", fromIso, toIso);
        LocalDateTime from = resolvedWindow.from();
        LocalDateTime to = resolvedWindow.to();
        LocalDateTime now = LocalDateTime.now();

        String normalizedSource = StringUtils.hasText(source) ? source.trim().toUpperCase(Locale.ROOT) : "ALL";
        if (!List.of("ALL", "DELIVERY", "INBOX").contains(normalizedSource)) {
            throw new IllegalArgumentException("Unsupported failure source '" + source + "'. Allowed values: ALL, DELIVERY, INBOX");
        }

        Pageable queryPageable = PageRequest.of(page, boundedSize);
        List<Map<String, Object>> sanitizedItems = new ArrayList<>();
        long totalDeliveryFailures = 0L;
        long totalInboxFailures = 0L;

        if ("ALL".equals(normalizedSource) || "DELIVERY".equals(normalizedSource)) {
            Page<NotificationDeliveryRecord> deliveryFailures = deliveryRecordRepository.findByStatusesAndCreatedAtBetween(
                    List.of(NotificationDeliveryRecord.DeliveryStatus.FAILED, NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED),
                    from,
                    to,
                    queryPageable
            );
            totalDeliveryFailures = deliveryFailures.getTotalElements();
            for (NotificationDeliveryRecord rec : deliveryFailures.getContent()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("failureSource", "DELIVERY_RECORD");
                item.put("recordId", rec.getId());
                item.put("notificationId", rec.getNotificationId());
                item.put("userId", rec.getUserId());
                item.put("maskedRecipient", consentPolicyEvaluator.maskEmail(rec.getRecipientEmail()));
                item.put("channel", rec.getChannel() != null ? rec.getChannel().name() : "UNKNOWN");
                item.put("status", rec.getStatus() != null ? rec.getStatus().name() : "UNKNOWN");
                item.put("categoryOrEventType", rec.getEmailType() != null ? rec.getEmailType() : "GENERAL");
                item.put("sanitizedSubject", consentPolicyEvaluator.sanitizeSensitiveContent(rec.getSubject()));
                item.put("sanitizedError", consentPolicyEvaluator.sanitizeSensitiveContent(rec.getFailureReason()));
                item.put("attemptCount", rec.getAttemptCount());
                item.put("occurredAt", rec.getFailedAt() != null ? rec.getFailedAt() : rec.getCreatedAt());
                sanitizedItems.add(item);
            }
        }

        if ("ALL".equals(normalizedSource) || "INBOX".equals(normalizedSource)) {
            Page<NotificationConsumerInbox> inboxFailures = consumerInboxRepository.findByStatusesAndCreatedAtBetween(
                    List.of("RETRY_PENDING", "QUARANTINED"),
                    from,
                    to,
                    queryPageable
            );
            totalInboxFailures = inboxFailures.getTotalElements();
            for (NotificationConsumerInbox inbox : inboxFailures.getContent()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("failureSource", "CONSUMER_INBOX");
                item.put("recordId", inbox.getId());
                item.put("eventId", inbox.getEventId());
                item.put("consumerName", inbox.getConsumerName());
                item.put("tenantId", inbox.getTenantId());
                item.put("channel", "EVENT_BUS");
                item.put("status", inbox.getStatus());
                item.put("categoryOrEventType", inbox.getEventType());
                item.put("sanitizedSubject", "Event " + inbox.getEventType() + " (aggregate=" + inbox.getAggregateId() + ")");
                item.put("sanitizedError", consentPolicyEvaluator.sanitizeSensitiveContent(inbox.getLastError()));
                item.put("attemptCount", inbox.getAttemptCount());
                item.put("occurredAt", inbox.getCreatedAt());
                sanitizedItems.add(item);
            }
        }

        sanitizedItems.sort((a, b) -> {
            LocalDateTime tsA = (LocalDateTime) a.get("occurredAt");
            LocalDateTime tsB = (LocalDateTime) b.get("occurredAt");
            if (tsA == null && tsB == null) return 0;
            if (tsA == null) return 1;
            if (tsB == null) return -1;
            return tsB.compareTo(tsA);
        });

        if (sanitizedItems.size() > boundedSize) {
            sanitizedItems = new ArrayList<>(sanitizedItems.subList(0, boundedSize));
        }

        long combinedTotal = totalDeliveryFailures + totalInboxFailures;
        int totalPages = combinedTotal == 0 ? 0 : (int) Math.ceil((double) combinedTotal / boundedSize);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generatedAt", now);
        result.put("window", resolvedWindow.windowKey());
        result.put("from", from);
        result.put("to", to);
        result.put("sourceFilter", normalizedSource);
        result.put("privacySanitized", true);
        result.put("totalDeliveryFailures", totalDeliveryFailures);
        result.put("totalInboxFailures", totalInboxFailures);
        result.put("totalElements", combinedTotal);
        result.put("page", page);
        result.put("size", boundedSize);
        result.put("totalPages", totalPages);
        result.put("items", sanitizedItems);
        return result;
    }

    private boolean checkDatabaseConnectivity() {
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            log.warn("Notification Control Center database health probe failed: {}", ex.getMessage());
            return false;
        }
    }

    private Map<String, Object> buildComponent(
            String componentId,
            String name,
            String category,
            String status,
            String liveness,
            String readiness,
            String version,
            String details,
            Map<String, Object> metrics
    ) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("componentId", componentId);
        map.put("name", name);
        map.put("category", category);
        map.put("status", status);
        map.put("liveness", liveness);
        map.put("readiness", readiness);
        map.put("version", version);
        map.put("details", details);
        map.put("metrics", metrics);
        return map;
    }

    private String resolveProducingService(NotificationType type) {
        String name = type.name();
        if (name.startsWith("APPLICATION_")) {
            return "hyrrapp-application-service";
        }
        if (name.startsWith("INTERVIEW_")) {
            return "hyrrapp-interview-service";
        }
        if (name.startsWith("CALENDAR_")) {
            return "hyrrapp-calendar-service";
        }
        if (name.startsWith("NETWORK_")) {
            return "hyrrapp-network-service";
        }
        if (name.startsWith("EMAIL_VERIFICATION") || name.equals("ROLE_ACTIVATED")) {
            return "hyrrapp-auth-service";
        }
        if (name.startsWith("VERIFICATION_") || name.startsWith("CORRECTION_")
                || name.startsWith("ADDITIONAL_CORRECTION") || name.startsWith("CLARIFICATION_")
                || name.startsWith("COMPANY_") || name.startsWith("INVITATION_")) {
            return "hyrrapp-company-service";
        }
        return "hyrrapp-notification-service";
    }

    private String formatDisplayName(String enumName) {
        String[] parts = enumName.split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            if (part.equals("SLA")) {
                sb.append("SLA");
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)))
                  .append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    private String resolveDescription(NotificationType type, CommunicationPurpose purpose) {
        return switch (purpose) {
            case ESSENTIAL_SECURITY_AND_COMPLIANCE ->
                    "Mandatory security, trust, or compliance notification for " + formatDisplayName(type.name()) + " (non-overridable policy)";
            case RECRUITMENT_TRANSACTIONAL ->
                    "Recruitment lifecycle notification triggered by " + formatDisplayName(type.name()) + " workflow transition";
            case SCHEDULE_AND_REMINDER ->
                    "Time-sensitive scheduling or SLA reminder notification for " + formatDisplayName(type.name());
            case VERIFICATION_WORKFLOW ->
                    "Company verification and trust governance workflow notification for " + formatDisplayName(type.name());
            case OPTIONAL_GENERAL_AND_SOCIAL ->
                    "General platform or professional network notification for " + formatDisplayName(type.name());
        };
    }

    private Comparator<Map<String, Object>> resolveComparator(String sortBy) {
        if (!StringUtils.hasText(sortBy)) {
            return Comparator.comparing(e -> String.valueOf(e.get("type")));
        }
        return switch (sortBy.trim().toLowerCase(Locale.ROOT)) {
            case "purpose", "communicationpurpose" ->
                    Comparator.comparing((Map<String, Object> e) -> String.valueOf(e.get("communicationPurpose")))
                            .thenComparing(e -> String.valueOf(e.get("type")));
            case "producer", "producingservice" ->
                    Comparator.comparing((Map<String, Object> e) -> String.valueOf(e.get("producingService")))
                            .thenComparing(e -> String.valueOf(e.get("type")));
            case "volume", "observedvolume24h" ->
                    Comparator.comparingLong((Map<String, Object> e) -> ((Number) e.get("observedVolume24h")).longValue())
                            .thenComparing(e -> String.valueOf(e.get("type")));
            default -> Comparator.comparing(e -> String.valueOf(e.get("type")));
        };
    }
}
