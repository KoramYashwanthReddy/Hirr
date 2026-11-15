package com.hyrrapp.modules.support.integration.contract;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class EventContractRegistry {

    private static final Map<String, EventContractDefinitionDto> REGISTRY = new ConcurrentHashMap<>();

    static {
        registerBuiltInEvents();
    }

    public EventContractRegistry() {
    }

    private static void registerBuiltInEvents() {
        register(EventContractDefinitionDto.builder()
                .eventType("TICKET_CREATED")
                .displayName("Ticket Created")
                .version("1.0")
                .description("Emitted when a customer or support agent submits a new support ticket.")
                .requiredFields(List.of("ticketReference", "subject", "priority", "categoryCode"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "subject", "Cannot connect to SSO portal",
                        "priority", "HIGH",
                        "categoryCode", "AUTH_LOGIN",
                        "channel", "IN_APP"
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("TICKET_STATUS_CHANGED")
                .displayName("Ticket Status Changed")
                .version("1.0")
                .description("Emitted when a ticket lifecycle status transitions.")
                .requiredFields(List.of("ticketReference", "oldStatus", "newStatus"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "oldStatus", "OPEN",
                        "newStatus", "IN_PROGRESS"
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("TICKET_PRIORITY_CHANGED")
                .displayName("Ticket Priority Changed")
                .version("1.0")
                .description("Emitted when ticket priority is escalated or adjusted.")
                .requiredFields(List.of("ticketReference", "oldPriority", "newPriority"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "oldPriority", "MEDIUM",
                        "newPriority", "URGENT"
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("TICKET_ASSIGNED")
                .displayName("Ticket Assigned")
                .version("1.0")
                .description("Emitted when a ticket is assigned or transferred to an agent or queue.")
                .requiredFields(List.of("ticketReference", "assignedQueueId"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "assignedQueueId", "QUEUE-TIER-2",
                        "assignedAgentId", 42
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("TICKET_RESOLVED")
                .displayName("Ticket Resolved")
                .version("1.0")
                .description("Emitted when a ticket reaches resolution state.")
                .requiredFields(List.of("ticketReference", "resolutionSummary"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "resolutionSummary", "SAML certificate renewed on provider",
                        "resolvedAt", "2026-11-15T08:00:00Z"
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("INCIDENT_DECLARED")
                .displayName("Major Incident Declared")
                .version("1.0")
                .description("Emitted upon declaration of a critical major service incident.")
                .requiredFields(List.of("incidentId", "severity", "title"))
                .sensitivity("CONFIDENTIAL")
                .samplePayload(Map.of(
                        "incidentId", "INC-501",
                        "severity", "P1_CRITICAL",
                        "title", "Auth cluster degradation"
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("SLA_BREACH_WARNING")
                .displayName("SLA Breach Warning")
                .version("1.0")
                .description("Emitted when a ticket approaches its SLA resolution deadline threshold.")
                .requiredFields(List.of("ticketReference", "targetDeadline"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ticketReference", "TCK-8921",
                        "targetDeadline", "2026-11-15T09:30:00Z",
                        "minutesRemaining", 15
                ))
                .build());

        register(EventContractDefinitionDto.builder()
                .eventType("AUTOMATION_ACTION_EXECUTED")
                .displayName("Automation Action Executed")
                .version("1.0")
                .description("Emitted when a workflow automation rule successfully triggers an external action.")
                .requiredFields(List.of("ruleId", "ticketReference", "actionType"))
                .sensitivity("INTERNAL")
                .samplePayload(Map.of(
                        "ruleId", "AUT-100",
                        "ticketReference", "TCK-8921",
                        "actionType", "EXTERNAL_DISPATCH"
                ))
                .build());
    }

    public static void register(EventContractDefinitionDto def) {
        REGISTRY.put(def.getEventType(), def);
    }

    public static boolean isValidEventType(String eventType) {
        return eventType != null && REGISTRY.containsKey(eventType);
    }

    public boolean isSupported(String eventType) {
        return isValidEventType(eventType);
    }

    public static Optional<EventContractDefinitionDto> getContract(String eventType) {
        return Optional.ofNullable(REGISTRY.get(eventType));
    }

    public Optional<EventContractDefinitionDto> getDefinition(String eventType) {
        return getContract(eventType);
    }

    public static List<EventContractDefinitionDto> getAllContracts() {
        return new ArrayList<>(REGISTRY.values());
    }

    public Collection<EventContractDefinitionDto> getAllDefinitions() {
        return getAllContracts();
    }
}

