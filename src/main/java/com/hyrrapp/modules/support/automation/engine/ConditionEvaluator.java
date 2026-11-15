package com.hyrrapp.modules.support.automation.engine;

import com.hyrrapp.modules.support.automation.dto.ConditionNodeDto;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Slf4j
@Component("supportAutomationConditionEvaluator")
public class ConditionEvaluator {

    private static final int MAX_EVALUATION_DEPTH = 10;

    /**
     * Evaluates a condition tree against a ticket context deterministically.
     */
    public boolean evaluate(ConditionNodeDto node, TicketDto ticket) {
        return evaluate(node, ticket, Collections.emptyMap());
    }

    public boolean evaluate(ConditionNodeDto node, TicketDto ticket, Map<String, Object> runtimeContext) {
        if (node == null) {
            return true; // No conditions means unconditionally matches
        }
        return evaluateInternal(node, ticket, runtimeContext != null ? runtimeContext : Collections.emptyMap(), 0);
    }

    private boolean evaluateInternal(ConditionNodeDto node, TicketDto ticket, Map<String, Object> runtimeContext, int depth) {
        if (depth > MAX_EVALUATION_DEPTH) {
            log.warn("Exceeded maximum condition evaluation depth of {}", MAX_EVALUATION_DEPTH);
            return false;
        }

        // Combinator node (AND / OR / NOT)
        if (node.getOperator() != null && !node.getOperator().isBlank()) {
            String op = node.getOperator().toUpperCase(Locale.ROOT);
            List<ConditionNodeDto> children = node.getChildren();
            if (children == null || children.isEmpty()) {
                return !"NOT".equals(op);
            }

            if ("NOT".equals(op)) {
                for (ConditionNodeDto child : children) {
                    if (evaluateInternal(child, ticket, runtimeContext, depth + 1)) {
                        return false;
                    }
                }
                return true;
            } else if ("OR".equals(op)) {
                for (ConditionNodeDto child : children) {
                    if (evaluateInternal(child, ticket, runtimeContext, depth + 1)) {
                        return true;
                    }
                }
                return false;
            } else { // Default to AND
                for (ConditionNodeDto child : children) {
                    if (!evaluateInternal(child, ticket, runtimeContext, depth + 1)) {
                        return false;
                    }
                }
                return true;
            }
        }

        // Leaf condition node
        return evaluateLeaf(node, ticket, runtimeContext);
    }

    private boolean evaluateLeaf(ConditionNodeDto node, TicketDto ticket, Map<String, Object> runtimeContext) {
        String field = node.getField();
        String op = node.getConditionOperator();
        Object expected = node.getValue();

        if (field == null || op == null) {
            return false;
        }
        if (!RuleValidator.ALLOWLISTED_FIELDS.contains(field)) {
            log.warn("Rejected evaluation of non-allowlisted field: {}", field);
            return false;
        }

        Object actual = extractFieldValue(field, ticket, runtimeContext);
        return compareValues(actual, op.toUpperCase(Locale.ROOT), expected);
    }

    public Object extractFieldValue(String field, TicketDto ticket) {
        return extractFieldValue(field, ticket, Collections.emptyMap());
    }

    public Object extractFieldValue(String field, TicketDto ticket, Map<String, Object> runtimeContext) {
        if (field == null) return null;
        if (runtimeContext != null && runtimeContext.containsKey(field)) {
            return runtimeContext.get(field);
        }
        if (ticket == null) return null;
        return switch (field) {
            case "ticket.status" -> ticket.getStatus();
            case "ticket.priority" -> ticket.getPriority();
            case "ticket.severity" -> ticket.getSeverity();
            case "ticket.urgency" -> ticket.getUrgency();
            case "ticket.customerImpact" -> ticket.getCustomerImpact();
            case "ticket.channel" -> ticket.getChannel();
            case "ticket.categoryCode" -> ticket.getCategoryCode();
            case "ticket.subcategoryCode" -> ticket.getSubcategoryCode();
            case "ticket.assignedQueueId" -> ticket.getAssignedQueueId();
            case "ticket.assignedTeamId" -> ticket.getAssignedTeamId();
            case "ticket.assignedAgentId" -> ticket.getAssignedAgentId();
            case "ticket.companyId" -> ticket.getCompanyId();
            case "ticket.subject" -> ticket.getSubject();
            case "ticket.tags" -> ticket.getTags();
            case "ticket.createdAt" -> ticket.getCreatedAt();
            case "ticket.updatedAt" -> ticket.getUpdatedAt();
            case "ticket.slaState" -> runtimeContext != null ? runtimeContext.getOrDefault("ticket.slaState", "RUNNING") : "RUNNING";
            case "ticket.unassignedMinutes" -> {
                if (ticket.getAssignedAgentId() != null) yield 0L;
                Instant ref = ticket.getCreatedAt();
                yield ref != null ? Math.max(0L, Duration.between(ref, Instant.now()).toMinutes()) : 0L;
            }
            case "ticket.inactiveMinutes", "ticket.inactivityMinutes" -> {
                Instant ref = ticket.getUpdatedAt() != null ? ticket.getUpdatedAt() : ticket.getCreatedAt();
                yield ref != null ? Math.max(0L, Duration.between(ref, Instant.now()).toMinutes()) : 0L;
            }
            case "ticket.escalationLevel" -> runtimeContext != null ? runtimeContext.getOrDefault("ticket.escalationLevel", 0) : 0;
            case "ticket.reopenCount" -> runtimeContext != null ? runtimeContext.getOrDefault("ticket.reopenCount", 0) : 0;
            case "ticket.customerResponseOverdueMinutes" -> {
                if (!"WAITING_FOR_CUSTOMER".equalsIgnoreCase(ticket.getStatus()) && !"PENDING_CUSTOMER".equalsIgnoreCase(ticket.getStatus())) {
                    yield 0L;
                }
                Instant ref = ticket.getUpdatedAt() != null ? ticket.getUpdatedAt() : ticket.getCreatedAt();
                yield ref != null ? Math.max(0L, Duration.between(ref, Instant.now()).toMinutes()) : 0L;
            }
            default -> null;
        };
    }

    private boolean compareValues(Object actual, String op, Object expected) {
        if ("IS_EMPTY".equals(op)) {
            if (actual == null) return true;
            if (actual instanceof String s) return s.trim().isEmpty();
            if (actual instanceof Collection<?> c) return c.isEmpty();
            return false;
        }
        if ("IS_NOT_EMPTY".equals(op)) {
            if (actual == null) return false;
            if (actual instanceof String s) return !s.trim().isEmpty();
            if (actual instanceof Collection<?> c) return !c.isEmpty();
            return true;
        }

        if (actual == null) {
            return "EQUALS".equals(op) && expected == null;
        }

        String actualStr = actual.toString();
        String expectedStr = expected != null ? expected.toString() : null;

        return switch (op) {
            case "EQUALS" -> actualStr.equalsIgnoreCase(expectedStr);
            case "NOT_EQUALS" -> !actualStr.equalsIgnoreCase(expectedStr);
            case "CONTAINS" -> {
                if (actual instanceof Collection<?> col) {
                    yield col.stream().anyMatch(item -> item != null && item.toString().equalsIgnoreCase(expectedStr));
                }
                yield expectedStr != null && actualStr.toLowerCase(Locale.ROOT).contains(expectedStr.toLowerCase(Locale.ROOT));
            }
            case "STARTS_WITH" -> expectedStr != null && actualStr.toLowerCase(Locale.ROOT).startsWith(expectedStr.toLowerCase(Locale.ROOT));
            case "IN" -> {
                if (expected instanceof Collection<?> col) {
                    yield col.stream().anyMatch(item -> item != null && item.toString().equalsIgnoreCase(actualStr));
                }
                if (expected instanceof String s) {
                    List<String> items = Arrays.asList(s.split(","));
                    yield items.stream().anyMatch(item -> item.trim().equalsIgnoreCase(actualStr));
                }
                yield false;
            }
            case "NOT_IN" -> {
                if (expected instanceof Collection<?> col) {
                    yield col.stream().noneMatch(item -> item != null && item.toString().equalsIgnoreCase(actualStr));
                }
                if (expected instanceof String s) {
                    List<String> items = Arrays.asList(s.split(","));
                    yield items.stream().noneMatch(item -> item.trim().equalsIgnoreCase(actualStr));
                }
                yield true;
            }
            case "GREATER_THAN" -> compareNumbers(actual, expected) > 0;
            case "GREATER_THAN_OR_EQUAL" -> compareNumbers(actual, expected) >= 0;
            case "LESS_THAN" -> compareNumbers(actual, expected) < 0;
            case "LESS_THAN_OR_EQUAL" -> compareNumbers(actual, expected) <= 0;
            case "BEFORE_TIMESTAMP" -> compareTimestamps(actual, expected) < 0;
            case "AFTER_TIMESTAMP" -> compareTimestamps(actual, expected) > 0;
            case "DURATION_EXCEEDS_MINUTES" -> evaluateDurationExceedsMinutes(actual, expected);
            default -> false;
        };
    }

    private int compareNumbers(Object actual, Object expected) {
        if (actual == null || expected == null) {
            throw new IllegalArgumentException("Cannot compare null numeric operands");
        }
        double a = Double.parseDouble(actual.toString().trim());
        double e = Double.parseDouble(expected.toString().trim());
        return Double.compare(a, e);
    }

    private int compareTimestamps(Object actual, Object expected) {
        Instant a = parseInstant(actual);
        Instant e = parseInstant(expected);
        if (a == null || e == null) return 0;
        return a.compareTo(e);
    }

    private boolean evaluateDurationExceedsMinutes(Object actual, Object expected) {
        if (expected == null) return false;
        double thresholdMinutes = Double.parseDouble(expected.toString().trim());
        if (actual instanceof Number num) {
            return num.doubleValue() > thresholdMinutes;
        }
        Instant ts = parseInstant(actual);
        if (ts != null) {
            long elapsedMinutes = Duration.between(ts, Instant.now()).toMinutes();
            return elapsedMinutes > thresholdMinutes;
        }
        double parsedActual = Double.parseDouble(actual.toString().trim());
        return parsedActual > thresholdMinutes;
    }

    private Instant parseInstant(Object val) {
        if (val == null) return null;
        if (val instanceof Instant inst) return inst;
        if (val instanceof LocalDateTime ldt) return ldt.toInstant(ZoneOffset.UTC);
        String str = val.toString().trim();
        try {
            return Instant.parse(str);
        } catch (Exception e1) {
            try {
                return LocalDateTime.parse(str).toInstant(ZoneOffset.UTC);
            } catch (Exception e2) {
                return null;
            }
        }
    }
}
