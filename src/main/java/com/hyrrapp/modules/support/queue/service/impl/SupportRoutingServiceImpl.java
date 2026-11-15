package com.hyrrapp.modules.support.queue.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.queue.dto.CreateRoutingRuleRequest;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.dto.RoutingDecisionDto;
import com.hyrrapp.modules.support.queue.dto.RoutingRuleDto;
import com.hyrrapp.modules.support.queue.dto.RuleConditionDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.dto.UpdateRoutingRuleRequest;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class SupportRoutingServiceImpl implements SupportRoutingService {

    private static final Logger log = LoggerFactory.getLogger(SupportRoutingServiceImpl.class);

    private final ObjectMapper objectMapper;
    private final SupportQueueService supportQueueService;
    private final TicketHistoryService ticketHistoryService;
    private final SupportTicketService supportTicketService;

    // Rules indexed by ID
    private final Map<String, RoutingRuleDto> rulesById = new ConcurrentHashMap<>();
    // History indexed by ticketReference
    private final Map<String, List<RoutingDecisionDto>> routingHistoryByTicket = new ConcurrentHashMap<>();

    public SupportRoutingServiceImpl(ObjectMapper objectMapper,
                                     SupportQueueService supportQueueService,
                                     TicketHistoryService ticketHistoryService,
                                     @Lazy SupportTicketService supportTicketService) {
        this.objectMapper = objectMapper;
        this.supportQueueService = supportQueueService;
        this.ticketHistoryService = ticketHistoryService;
        this.supportTicketService = supportTicketService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-queue-routing-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    JsonNode rulesNode = root.get("routingRules");
                    if (rulesNode != null && rulesNode.isArray()) {
                        for (JsonNode rNode : rulesNode) {
                            String ruleId = rNode.path("ruleId").asText();
                            String name = rNode.path("name").asText();
                            String description = rNode.path("description").asText("");
                            int priority = rNode.path("evaluationPriority").asInt(100);
                            boolean enabled = rNode.path("enabled").asBoolean(true);
                            String scopeType = rNode.path("scopeType").asText("GLOBAL");
                            String companyId = rNode.hasNonNull("companyId") ? rNode.get("companyId").asText() : null;
                            String destinationQueueId = rNode.path("destinationQueueId").asText();
                            boolean stopProcessing = rNode.path("stopProcessing").asBoolean(true);

                            List<RuleConditionDto> conditions = new ArrayList<>();
                            if (rNode.has("conditions") && rNode.get("conditions").isArray()) {
                                for (JsonNode cNode : rNode.get("conditions")) {
                                    conditions.add(new RuleConditionDto(
                                            cNode.path("field").asText(),
                                            cNode.path("operator").asText(),
                                            cNode.path("value").asText("")
                                    ));
                                }
                            }

                            RoutingRuleDto rule = new RoutingRuleDto(
                                    ruleId,
                                    name,
                                    description,
                                    priority,
                                    enabled,
                                    scopeType,
                                    companyId,
                                    conditions,
                                    destinationQueueId,
                                    stopProcessing,
                                    Instant.now(),
                                    Instant.now(),
                                    1L
                            );
                            rulesById.put(ruleId, rule);
                        }
                    }
                }
            }
            log.info("Initialized {} routing rules from catalog", rulesById.size());
        } catch (Exception e) {
            log.error("Failed to initialize routing rules from catalog", e);
        }
    }

    @Override
    public List<RoutingRuleDto> getAllRules(String companyId, Boolean enabledOnly) {
        return rulesById.values().stream()
                .filter(r -> {
                    if (Boolean.TRUE.equals(enabledOnly) && !r.isEnabled()) {
                        return false;
                    }
                    if (companyId != null && !companyId.isBlank()) {
                        return "GLOBAL".equalsIgnoreCase(r.getScopeType()) || companyId.equalsIgnoreCase(r.getCompanyId());
                    }
                    return true;
                })
                .sorted(Comparator.comparingInt(RoutingRuleDto::getEvaluationPriority)
                        .thenComparing(RoutingRuleDto::getRuleId))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<RoutingRuleDto> getRuleById(String ruleId) {
        if (ruleId == null) return Optional.empty();
        return Optional.ofNullable(rulesById.get(ruleId));
    }

    @Override
    public synchronized RoutingRuleDto createRule(CreateRoutingRuleRequest request, Long actorUserId) {
        if (request.getRuleId() == null || request.getRuleId().isBlank()) {
            throw new IllegalArgumentException("Rule ID cannot be empty");
        }
        if (rulesById.containsKey(request.getRuleId())) {
            throw new IllegalArgumentException("Rule ID '" + request.getRuleId() + "' already exists");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Rule name cannot be empty");
        }
        if (request.getDestinationQueueId() == null || request.getDestinationQueueId().isBlank()) {
            throw new IllegalArgumentException("Destination queue ID cannot be empty");
        }

        // Verify destination queue exists
        Optional<SupportQueueDto> destQueue = supportQueueService.getQueueById(request.getDestinationQueueId());
        if (destQueue.isEmpty()) {
            throw new IllegalArgumentException("Destination queue '" + request.getDestinationQueueId() + "' does not exist");
        }

        String scope = request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL";
        if (!"GLOBAL".equals(scope) && !"COMPANY".equals(scope)) {
            throw new IllegalArgumentException("Scope type must be GLOBAL or COMPANY");
        }
        if ("COMPANY".equals(scope) && (request.getCompanyId() == null || request.getCompanyId().isBlank())) {
            throw new IllegalArgumentException("Company ID is required for COMPANY scoped rules");
        }

        RoutingRuleDto rule = new RoutingRuleDto(
                request.getRuleId().trim(),
                request.getName().trim(),
                request.getDescription() != null ? request.getDescription().trim() : "",
                request.getEvaluationPriority() != null ? request.getEvaluationPriority() : 100,
                request.getEnabled() == null || request.getEnabled(),
                scope,
                "COMPANY".equals(scope) ? request.getCompanyId().trim() : null,
                request.getConditions() != null ? request.getConditions() : Collections.emptyList(),
                request.getDestinationQueueId().trim(),
                request.getStopProcessing() == null || request.getStopProcessing(),
                Instant.now(),
                Instant.now(),
                1L
        );

        rulesById.put(rule.getRuleId(), rule);
        log.info("Created routing rule {} with priority {} by user {}", rule.getRuleId(), rule.getEvaluationPriority(), actorUserId);
        return rule;
    }

    @Override
    public synchronized RoutingRuleDto updateRule(String ruleId, UpdateRoutingRuleRequest request, Long actorUserId) {
        RoutingRuleDto existing = rulesById.get(ruleId);
        if (existing == null) {
            throw new NoSuchElementException("Routing rule '" + ruleId + "' not found");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            existing.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription().trim());
        }
        if (request.getEvaluationPriority() != null) {
            existing.setEvaluationPriority(request.getEvaluationPriority());
        }
        if (request.getEnabled() != null) {
            existing.setEnabled(request.getEnabled());
        }
        if (request.getConditions() != null) {
            existing.setConditions(request.getConditions());
        }
        if (request.getDestinationQueueId() != null && !request.getDestinationQueueId().isBlank()) {
            Optional<SupportQueueDto> destQueue = supportQueueService.getQueueById(request.getDestinationQueueId());
            if (destQueue.isEmpty()) {
                throw new IllegalArgumentException("Destination queue '" + request.getDestinationQueueId() + "' does not exist");
            }
            existing.setDestinationQueueId(request.getDestinationQueueId().trim());
        }
        if (request.getStopProcessing() != null) {
            existing.setStopProcessing(request.getStopProcessing());
        }

        existing.setUpdatedAt(Instant.now());
        existing.setVersion(existing.getVersion() + 1);

        log.info("Updated routing rule {} by user {}", ruleId, actorUserId);
        return existing;
    }

    @Override
    public synchronized void deleteOrDisableRule(String ruleId, Long actorUserId) {
        RoutingRuleDto existing = rulesById.get(ruleId);
        if (existing == null) {
            throw new NoSuchElementException("Routing rule '" + ruleId + "' not found");
        }
        existing.setEnabled(false);
        existing.setUpdatedAt(Instant.now());
        log.info("Disabled routing rule {} by user {}", ruleId, actorUserId);
    }

    @Override
    public RoutingDecisionDto evaluateAndRouteTicket(TicketDto ticket, boolean isManual, String manualReason, Long actorUserId, String actorEmail) {
        if (ticket == null || ticket.getPublicReference() == null) {
            throw new IllegalArgumentException("Ticket with valid reference is required for routing evaluation");
        }

        String sourceQueueId = ticket.getAssignedQueueId();
        String destinationQueueId = null;
        String appliedRuleId = null;
        String reason = manualReason;

        if (isManual) {
            destinationQueueId = ticket.getAssignedQueueId();
            appliedRuleId = "MANUAL_ASSIGNMENT";
            if (reason == null || reason.isBlank()) {
                reason = "Manual queue reroute by authorized staff";
            }
        } else {
            // Automated deterministic rule evaluation
            List<RoutingRuleDto> sortedRules = rulesById.values().stream()
                    .filter(RoutingRuleDto::isEnabled)
                    .filter(r -> {
                        if ("GLOBAL".equalsIgnoreCase(r.getScopeType())) return true;
                        if ("COMPANY".equalsIgnoreCase(r.getScopeType())) {
                            return r.getCompanyId() != null && r.getCompanyId().equalsIgnoreCase(ticket.getCompanyId());
                        }
                        return false;
                    })
                    .sorted(Comparator.comparingInt(RoutingRuleDto::getEvaluationPriority)
                            .thenComparing(RoutingRuleDto::getRuleId))
                    .toList();

            for (RoutingRuleDto rule : sortedRules) {
                if (matchesConditions(rule, ticket)) {
                    // Check if destination queue exists and is enabled
                    Optional<SupportQueueDto> destQueue = supportQueueService.getQueueById(rule.getDestinationQueueId());
                    if (destQueue.isPresent() && destQueue.get().isEnabled()) {
                        destinationQueueId = rule.getDestinationQueueId();
                        appliedRuleId = rule.getRuleId();
                        reason = "Matched routing rule: " + rule.getName();
                        if (rule.isStopProcessing()) {
                            break;
                        }
                    } else {
                        log.warn("Rule {} matched but destination queue {} is missing or disabled", rule.getRuleId(), rule.getDestinationQueueId());
                    }
                }
            }

            // Fallback to default queue if no rule matched
            if (destinationQueueId == null) {
                SupportQueueDto defaultQueue = supportQueueService.getDefaultQueue();
                if (defaultQueue != null) {
                    destinationQueueId = defaultQueue.getQueueId();
                    appliedRuleId = "FALLBACK_DEFAULT";
                    reason = "Default fallback routing: No explicit rule matched ticket attributes";
                }
            }
        }

        return evaluateAndRouteTicketInternal(ticket, sourceQueueId, destinationQueueId, isManual, appliedRuleId, reason, actorUserId, actorEmail);
    }

    private RoutingDecisionDto evaluateAndRouteTicketInternal(TicketDto ticket, String sourceQueueId, String destinationQueueId,
                                                              boolean isManual, String appliedRuleId, String reason,
                                                              Long actorUserId, String actorEmail) {
        if (destinationQueueId == null) {
            log.error("Unable to determine destination queue for ticket {}", ticket.getPublicReference());
            return null;
        }

        // Apply queue to ticket
        ticket.setAssignedQueueId(destinationQueueId);
        supportQueueService.getQueueById(destinationQueueId).ifPresent(q -> ticket.setAssignedQueueName(q.getName()));

        // Update queue ticket counts
        if (sourceQueueId != null && !sourceQueueId.equalsIgnoreCase(destinationQueueId)) {
            supportQueueService.recordTicketCountDelta(sourceQueueId, -1);
        }
        supportQueueService.recordTicketCountDelta(destinationQueueId, 1);

        // Record routing decision history
        RoutingDecisionDto decision = new RoutingDecisionDto(
                "ROUT-" + UUID.randomUUID().toString().substring(0, 8),
                ticket.getPublicReference(),
                sourceQueueId,
                destinationQueueId,
                appliedRuleId,
                isManual ? "MANUAL" : "AUTOMATIC",
                reason,
                actorUserId,
                actorEmail,
                Instant.now()
        );

        List<RoutingDecisionDto> history = routingHistoryByTicket.computeIfAbsent(ticket.getPublicReference(), k -> new CopyOnWriteArrayList<>());
        history.add(decision);

        // Record in auditable ticket history
        try {
            ticketHistoryService.recordFieldChange(
                    ticket.getId(),
                    ticket.getPublicReference(),
                    "QUEUE_ROUTED",
                    "Ticket routed to queue " + destinationQueueId + " (" + (isManual ? "Manual" : "Rule: " + appliedRuleId) + ")",
                    "assignedQueueId",
                    sourceQueueId,
                    destinationQueueId,
                    reason,
                    "INTERNAL_ONLY",
                    actorUserId,
                    actorEmail,
                    actorEmail != null ? actorEmail : "System Routing Engine",
                    actorUserId != null ? "SUPPORT_AGENT" : "SYSTEM"
            );
        } catch (Exception ex) {
            log.warn("Could not log routing change to TicketHistoryService: {}", ex.getMessage());
        }

        log.info("Ticket {} routed to queue {} (rule: {}, type: {})",
                ticket.getPublicReference(), destinationQueueId, appliedRuleId, isManual ? "MANUAL" : "AUTOMATIC");
        return decision;
    }

    @Override
    public RoutingDecisionDto manualRerouteTicket(String ticketReference, ManualRerouteRequest request, Long actorUserId, String actorEmail) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }
        if (request.getDestinationQueueId() == null || request.getDestinationQueueId().isBlank()) {
            throw new IllegalArgumentException("Destination queue ID is required");
        }

        Optional<SupportQueueDto> targetQueueOpt = supportQueueService.getQueueById(request.getDestinationQueueId());
        if (targetQueueOpt.isEmpty()) {
            throw new NoSuchElementException("Target queue '" + request.getDestinationQueueId() + "' not found");
        }
        SupportQueueDto targetQueue = targetQueueOpt.get();
        if (!targetQueue.isEnabled()) {
            throw new IllegalStateException("Target queue '" + request.getDestinationQueueId() + "' is disabled");
        }

        Optional<TicketDto> ticketOpt = supportTicketService.findTicketByReference(ticketReference);
        if (ticketOpt.isEmpty()) {
            throw new NoSuchElementException("Ticket with reference '" + ticketReference + "' not found");
        }
        TicketDto ticket = ticketOpt.get();

        // Enforce company tenant boundary
        if ("COMPANY".equalsIgnoreCase(targetQueue.getScopeType())) {
            if (targetQueue.getCompanyId() != null && !targetQueue.getCompanyId().equalsIgnoreCase(ticket.getCompanyId())) {
                throw new SecurityException("Ticket belongs to company '" + ticket.getCompanyId()
                        + "' but queue is restricted to '" + targetQueue.getCompanyId() + "'");
            }
        }

        String sourceQueueId = ticket.getAssignedQueueId();
        ticket.setAssignedQueueId(targetQueue.getQueueId());
        ticket.setAssignedQueueName(targetQueue.getName());

        return evaluateAndRouteTicketInternal(ticket, sourceQueueId, targetQueue.getQueueId(), true, "MANUAL_ASSIGNMENT", request.getReason(), actorUserId, actorEmail);
    }

    @Override
    public List<RoutingDecisionDto> getTicketRoutingHistory(String ticketReference) {
        if (ticketReference == null) return Collections.emptyList();
        return routingHistoryByTicket.getOrDefault(ticketReference, Collections.emptyList());
    }

    private boolean matchesConditions(RoutingRuleDto rule, TicketDto ticket) {
        if (rule.getConditions() == null || rule.getConditions().isEmpty()) {
            return true; // Match-all rule (e.g. fallback)
        }

        for (RuleConditionDto cond : rule.getConditions()) {
            if (!evaluateCondition(cond, ticket)) {
                return false; // AND model across all rule conditions
            }
        }
        return true;
    }

    private boolean evaluateCondition(RuleConditionDto cond, TicketDto ticket) {
        String actualValue = extractFieldValue(cond.getField(), ticket);
        String op = cond.getOperator() != null ? cond.getOperator().toUpperCase() : "EQUALS";
        String targetValue = cond.getValue();

        switch (op) {
            case "EQUALS":
                return actualValue != null && actualValue.equalsIgnoreCase(targetValue);
            case "NOT_EQUALS":
                return actualValue == null || !actualValue.equalsIgnoreCase(targetValue);
            case "IN":
                if (actualValue == null || targetValue == null) return false;
                List<String> validList = Arrays.stream(targetValue.split(","))
                        .map(String::trim)
                        .map(String::toUpperCase)
                        .toList();
                return validList.contains(actualValue.toUpperCase());
            case "NOT_IN":
                if (actualValue == null) return true;
                if (targetValue == null) return true;
                List<String> invalidList = Arrays.stream(targetValue.split(","))
                        .map(String::trim)
                        .map(String::toUpperCase)
                        .toList();
                return !invalidList.contains(actualValue.toUpperCase());
            case "EXISTS":
                return actualValue != null && !actualValue.isBlank();
            case "IS_NULL":
                return actualValue == null || actualValue.isBlank();
            default:
                log.warn("Unknown condition operator: {}", op);
                return false;
        }
    }

    private String extractFieldValue(String field, TicketDto ticket) {
        if (field == null || ticket == null) return null;
        switch (field.toLowerCase()) {
            case "category":
                return ticket.getCategoryCode() != null ? ticket.getCategoryCode() : ticket.getCategoryName();
            case "subcategory":
                return ticket.getSubcategoryCode() != null ? ticket.getSubcategoryCode() : ticket.getSubcategoryName();
            case "priority":
                return ticket.getPriority();
            case "severity":
                return ticket.getSeverity();
            case "customerimpact":
                return ticket.getCustomerImpact();
            case "companyid":
                return ticket.getCompanyId();
            case "channel":
                return ticket.getChannel();
            default:
                return null;
        }
    }
}
