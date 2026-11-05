package com.hyrrapp.notification.contract;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Module 41: Authoritative in-memory registry of notification API and Event contracts,
 * their lifecycle states, deprecation policies, and successor routes.
 */
@Component
public class NotificationContractRegistry {

    private final Map<String, ContractMetadata> registry = new ConcurrentHashMap<>();

    public NotificationContractRegistry() {
        initializeCanonicalContracts();
    }

    private void initializeCanonicalContracts() {
        // 1. Canonical REST APIs (ACTIVE)
        register(ContractMetadata.builder()
                .contractId("API-NOTIF-V1-LIST")
                .type(ContractType.REST_API)
                .name("List Notifications V1")
                .version("v1")
                .canonicalPathOrTopic("/api/v1/notifications")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-notification-service")
                .description("Canonical paginated notification inbox query endpoint")
                .build());

        register(ContractMetadata.builder()
                .contractId("API-NOTIF-V1-READ")
                .type(ContractType.REST_API)
                .name("Mark Notification Read V1")
                .version("v1")
                .canonicalPathOrTopic("/api/v1/notifications/{id}/read")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-notification-service")
                .description("Canonical PATCH read-state mutation endpoint")
                .build());

        register(ContractMetadata.builder()
                .contractId("API-PREF-V1")
                .type(ContractType.REST_API)
                .name("Notification Preferences V1")
                .version("v1")
                .canonicalPathOrTopic("/api/v1/notification-preferences")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-notification-service")
                .description("Canonical recipient preference and quiet-hours configuration endpoint")
                .build());

        register(ContractMetadata.builder()
                .contractId("API-RECOVERY-V1")
                .type(ContractType.REST_API)
                .name("Disaster Recovery Controls V1")
                .version("v1")
                .canonicalPathOrTopic("/api/v1/admin/observability/recovery")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-notification-service")
                .description("Administrative disaster recovery and reconciliation API")
                .build());

        // 2. Legacy Aliased REST APIs (DEPRECATED / SUNSET_SCHEDULED)
        register(ContractMetadata.builder()
                .contractId("API-NOTIF-LEGACY-UNVERSIONED")
                .type(ContractType.REST_API)
                .name("Unversioned Notification API Alias")
                .version("legacy")
                .canonicalPathOrTopic("/api/notifications")
                .successor("/api/v1/notifications")
                .state(ContractLifecycleState.DEPRECATED)
                .deprecationDate(Instant.parse("2026-01-01T00:00:00Z"))
                .sunsetDate(Instant.parse("2026-12-31T23:59:59Z"))
                .owningService("hyrrapp-notification-service")
                .description("Legacy unversioned endpoint aliased for backward compatibility with older clients")
                .build());

        register(ContractMetadata.builder()
                .contractId("API-PREF-LEGACY-UNVERSIONED")
                .type(ContractType.REST_API)
                .name("Unversioned Preferences API Alias")
                .version("legacy")
                .canonicalPathOrTopic("/api/notification-preferences")
                .successor("/api/v1/notification-preferences")
                .state(ContractLifecycleState.DEPRECATED)
                .deprecationDate(Instant.parse("2026-01-01T00:00:00Z"))
                .sunsetDate(Instant.parse("2026-12-31T23:59:59Z"))
                .owningService("hyrrapp-notification-service")
                .description("Legacy unversioned preference endpoint aliased for backward compatibility")
                .build());

        register(ContractMetadata.builder()
                .contractId("API-NOTIF-LEGACY-PUT-READ")
                .type(ContractType.REST_API)
                .name("Legacy PUT Read-State Mutation")
                .version("legacy")
                .canonicalPathOrTopic("PUT /api/notifications/{id}/read")
                .successor("PATCH /api/v1/notifications/{id}/read")
                .state(ContractLifecycleState.DEPRECATED)
                .deprecationDate(Instant.parse("2026-01-01T00:00:00Z"))
                .sunsetDate(Instant.parse("2026-12-31T23:59:59Z"))
                .owningService("hyrrapp-notification-service")
                .description("Legacy idempotent PUT endpoint for mark-read, maintained for backward compatibility")
                .build());

        // 3. Domain Event Contracts (ACTIVE)
        register(ContractMetadata.builder()
                .contractId("EVT-SUBSCRIPTION-TIER-CHANGED-V1")
                .type(ContractType.EVENT_SCHEMA)
                .name("SubscriptionTierChangedEvent")
                .version("1")
                .canonicalPathOrTopic("subscription.tier.changed")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-billing-service")
                .description("Inbound subscription entitlement event processed with monotonic versioning")
                .build());

        register(ContractMetadata.builder()
                .contractId("EVT-NOTIFICATION-DISPATCHED-V1")
                .type(ContractType.EVENT_SCHEMA)
                .name("NotificationDispatchedEvent")
                .version("1")
                .canonicalPathOrTopic("notification.delivery.dispatched")
                .state(ContractLifecycleState.ACTIVE)
                .owningService("hyrrapp-notification-service")
                .description("Outbound domain event published when notification dispatch completes")
                .build());
    }

    public void register(ContractMetadata metadata) {
        if (metadata != null && metadata.getContractId() != null) {
            registry.put(metadata.getContractId(), metadata);
        }
    }

    public List<ContractMetadata> getAllContracts() {
        return new ArrayList<>(registry.values());
    }

    public List<ContractMetadata> getContractsByState(ContractLifecycleState state) {
        return registry.values().stream()
                .filter(c -> c.getState() == state)
                .collect(Collectors.toList());
    }

    public List<ContractMetadata> getDeprecatedContracts() {
        return registry.values().stream()
                .filter(c -> c.getState() == ContractLifecycleState.DEPRECATED
                        || c.getState() == ContractLifecycleState.SUNSET_SCHEDULED)
                .collect(Collectors.toList());
    }

    public Optional<ContractMetadata> getContract(String contractId) {
        return Optional.ofNullable(registry.get(contractId));
    }
}

