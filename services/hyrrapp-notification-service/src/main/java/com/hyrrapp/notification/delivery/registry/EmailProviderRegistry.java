package com.hyrrapp.notification.delivery.registry;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import com.hyrrapp.notification.delivery.capabilities.ProviderLifecycleState;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 44: Central Registry for Email Provider Adapters, Lifecycle States & Health Management.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailProviderRegistry {

    private final List<EmailDeliveryProviderAdapter> adapters;
    private final NotificationEmailProperties emailProperties;

    private final Map<String, EmailDeliveryProviderAdapter> adapterMap = new ConcurrentHashMap<>();
    private final Map<String, Boolean> dynamicEnablementMap = new ConcurrentHashMap<>();
    private final Map<String, ProviderLifecycleState> lifecycleStateMap = new ConcurrentHashMap<>();
    private final List<ProviderLifecycleAuditEvent> auditHistory = Collections.synchronizedList(new ArrayList<>());

    @PostConstruct
    public void initialize() {
        adapterMap.clear();
        Set<String> seenIds = new HashSet<>();

        for (EmailDeliveryProviderAdapter adapter : adapters) {
            String pid = adapter.getProviderId();
            if (pid == null || pid.isBlank()) {
                throw new IllegalStateException("Email delivery provider adapter must declare a non-blank provider ID: " + adapter.getClass().getName());
            }

            String normalizedId = pid.toUpperCase(Locale.ROOT);
            if (!seenIds.add(normalizedId)) {
                throw new IllegalStateException("Duplicate email provider adapter registered with ID '" + normalizedId + "': " + adapter.getClass().getName());
            }

            adapterMap.put(normalizedId, adapter);

            // Initial lifecycle state based on configuration
            boolean enabledByDefault = isConfiguredEnabled(normalizedId);
            dynamicEnablementMap.put(normalizedId, enabledByDefault);
            lifecycleStateMap.put(normalizedId, enabledByDefault ? ProviderLifecycleState.ENABLED : ProviderLifecycleState.DISABLED);

            log.info("Registered email provider adapter [{}] (enabled={}) from {}",
                    normalizedId, enabledByDefault, adapter.getClass().getSimpleName());
        }

        // Support canonical alias for local sandbox simulation
        if (adapterMap.containsKey("JAKARTA_SMTP")) {
            EmailDeliveryProviderAdapter smtp = adapterMap.get("JAKARTA_SMTP");
            adapterMap.put("LOCAL_SANDBOX_CAPTURE", smtp);
            dynamicEnablementMap.put("LOCAL_SANDBOX_CAPTURE", true);
            lifecycleStateMap.put("LOCAL_SANDBOX_CAPTURE", ProviderLifecycleState.ENABLED);
        }
    }

    private boolean isConfiguredEnabled(String providerId) {
        if ("SENDGRID".equalsIgnoreCase(providerId)) {
            return emailProperties.isSendgridEnabled();
        }
        if ("JAKARTA_SMTP".equalsIgnoreCase(providerId)) {
            return emailProperties.isEnabled();
        }
        if ("MOCK_SANDBOX".equalsIgnoreCase(providerId) || "LOCAL_SANDBOX_CAPTURE".equalsIgnoreCase(providerId)) {
            return true;
        }
        return true;
    }

    public Optional<EmailDeliveryProviderAdapter> getAdapter(String providerId) {
        if (providerId == null) return Optional.empty();
        return Optional.ofNullable(adapterMap.get(providerId.toUpperCase(Locale.ROOT)));
    }

    public List<EmailDeliveryProviderAdapter> getAllAdapters() {
        return new ArrayList<>(adapterMap.values());
    }

    public boolean isProviderEnabled(String providerId) {
        if (providerId == null) return false;
        String normalized = providerId.toUpperCase(Locale.ROOT);
        return dynamicEnablementMap.getOrDefault(normalized, false);
    }

    public synchronized void setProviderEnabled(String providerId, boolean enabled, String actor, String reason) {
        if (providerId == null) return;
        String normalized = providerId.toUpperCase(Locale.ROOT);
        EmailDeliveryProviderAdapter adapter = adapterMap.get(normalized);
        if (adapter == null) {
            throw new IllegalArgumentException("Unknown email provider ID: " + providerId);
        }

        boolean previousState = dynamicEnablementMap.getOrDefault(normalized, false);
        dynamicEnablementMap.put(normalized, enabled);
        ProviderLifecycleState newState = enabled ? ProviderLifecycleState.ENABLED : ProviderLifecycleState.DISABLED;
        lifecycleStateMap.put(normalized, newState);

        ProviderLifecycleAuditEvent audit = ProviderLifecycleAuditEvent.builder()
                .providerId(normalized)
                .action(enabled ? "ENABLE" : "DISABLE")
                .actor(actor != null ? actor : "ADMIN")
                .reason(reason != null ? reason : "Operational lifecycle update")
                .previousState(String.valueOf(previousState))
                .newState(String.valueOf(enabled))
                .timestamp(Instant.now())
                .build();

        auditHistory.add(audit);
        log.warn("Email provider [{}] state mutated to {} by {} (reason: {})",
                normalized, enabled ? "ENABLED" : "DISABLED", actor, reason);
    }

    public ProviderLifecycleState getLifecycleState(String providerId) {
        if (providerId == null) return ProviderLifecycleState.UNAVAILABLE;
        return lifecycleStateMap.getOrDefault(providerId.toUpperCase(Locale.ROOT), ProviderLifecycleState.UNAVAILABLE);
    }

    public ProviderDiagnosticsResult runDiagnostics(String providerId) {
        Optional<EmailDeliveryProviderAdapter> opt = getAdapter(providerId);
        if (opt.isEmpty()) {
            return ProviderDiagnosticsResult.builder()
                    .providerId(providerId)
                    .healthy(false)
                    .status("NOT_FOUND")
                    .checkedAt(Instant.now())
                    .details(Map.of("error", "No provider adapter registered with ID: " + providerId))
                    .build();
        }
        return opt.get().checkHealthAndDiagnostics();
    }

    public List<ProviderLifecycleAuditEvent> getAuditHistory(String providerId) {
        if (providerId == null || providerId.isBlank()) {
            return new ArrayList<>(auditHistory);
        }
        String normalized = providerId.toUpperCase(Locale.ROOT);
        return auditHistory.stream()
                .filter(a -> a.getProviderId().equalsIgnoreCase(normalized))
                .toList();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ProviderLifecycleAuditEvent {
        private String providerId;
        private String action;
        private String actor;
        private String reason;
        private String previousState;
        private String newState;
        private Instant timestamp;
    }
}
