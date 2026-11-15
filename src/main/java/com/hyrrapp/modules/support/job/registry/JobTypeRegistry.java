package com.hyrrapp.modules.support.job.registry;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JobTypeRegistry {

    private final Map<String, JobTypeDefinition> definitions = new ConcurrentHashMap<>();
    private final Map<String, JobHandler> handlers = new ConcurrentHashMap<>();

    public JobTypeRegistry(List<JobHandler> handlerList) {
        registerBuiltInTypes();
        if (handlerList != null) {
            for (JobHandler handler : handlerList) {
                handlers.put(handler.getSupportedJobType(), handler);
            }
        }
    }

    private void registerBuiltInTypes() {
        definitions.put("NOTIFICATION_DELIVERY_DISPATCH", JobTypeDefinition.builder()
                .jobType("NOTIFICATION_DELIVERY_DISPATCH")
                .displayName("Notification Delivery Dispatch")
                .description("Dispatches support notifications via Module 92 governance.")
                .schemaVersion(1)
                .defaultRetryPolicy("NOTIFICATION_DELIVERY_POLICY")
                .requiredPayloadFields(List.of("recipientId", "category"))
                .tenantScoped(false)
                .timeoutSeconds(30)
                .build());

        definitions.put("SUPPORT_TICKET_SLA_BREACH_CHECK", JobTypeDefinition.builder()
                .jobType("SUPPORT_TICKET_SLA_BREACH_CHECK")
                .displayName("Support Ticket SLA Breach Check")
                .description("Monitors tickets approaching SLA target and records breach warning events.")
                .schemaVersion(1)
                .defaultRetryPolicy("CRITICAL_SLA_BREACH_POLICY")
                .requiredPayloadFields(List.of("ticketReference"))
                .tenantScoped(true)
                .timeoutSeconds(60)
                .build());

        definitions.put("SUPPORT_AUTOMATION_ASYNC_ACTION", JobTypeDefinition.builder()
                .jobType("SUPPORT_AUTOMATION_ASYNC_ACTION")
                .displayName("Support Automation Async Action")
                .description("Executes deferred action emitted by Module 91 workflow rules.")
                .schemaVersion(1)
                .defaultRetryPolicy("DEFAULT_EXPONENTIAL_BACKOFF")
                .requiredPayloadFields(List.of("ruleId", "ticketReference", "actionType"))
                .tenantScoped(true)
                .timeoutSeconds(120)
                .build());

        definitions.put("SUPPORT_DATA_CLEANUP_MAINTENANCE", JobTypeDefinition.builder()
                .jobType("SUPPORT_DATA_CLEANUP_MAINTENANCE")
                .displayName("Support Data Cleanup Maintenance")
                .description("Periodic background cleanup of expired leases and transient buffers.")
                .schemaVersion(1)
                .defaultRetryPolicy("DEFAULT_EXPONENTIAL_BACKOFF")
                .requiredPayloadFields(Collections.emptyList())
                .tenantScoped(false)
                .timeoutSeconds(300)
                .build());
    }

    public boolean isRegistered(String jobType) {
        return jobType != null && definitions.containsKey(jobType);
    }

    public Optional<JobTypeDefinition> getDefinition(String jobType) {
        return Optional.ofNullable(definitions.get(jobType));
    }

    public Optional<JobHandler> getHandler(String jobType) {
        return Optional.ofNullable(handlers.get(jobType));
    }

    public Collection<JobTypeDefinition> getAllDefinitions() {
        return Collections.unmodifiableCollection(definitions.values());
    }
}

