package com.hyrrapp.modules.support.reply.placeholder;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class ContextualPlaceholderEngineImpl implements ContextualPlaceholderEngine {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{([a-zA-Z0-9_.]+)\\}\\}");

    private static final Set<String> ALLOWLISTED_TOKENS = Set.of(
            "ticket.reference",
            "ticket.subject",
            "ticket.title",
            "ticket.status",
            "ticket.priority",
            "ticket.category",
            "ticket.queue",
            "requester.name",
            "requester.firstName",
            "requester.email",
            "agent.name",
            "agent.firstName",
            "agent.email",
            "company.name"
    );

    @Override
    public Set<String> getAllowlistedTokens() {
        return ALLOWLISTED_TOKENS;
    }

    @Override
    public void validateTemplatePlaceholders(String body) {
        if (body == null || body.isBlank()) {
            return;
        }

        // Detect any curly brace tokens
        Pattern rawPattern = Pattern.compile("\\{\\{([^\\}]+)\\}\\}");
        Matcher matcher = rawPattern.matcher(body);
        while (matcher.find()) {
            String token = matcher.group(1).trim();
            if (!ALLOWLISTED_TOKENS.contains(token)) {
                throw new BadRequestException(String.format(
                        "Unapproved placeholder: '{{%s}}'. Allowed placeholders: %s",
                        token, String.join(", ", ALLOWLISTED_TOKENS)
                ));
            }
        }
    }

    @Override
    public ResolutionResult resolve(String rawBody, TicketDto ticket, UserPrincipal agentPrincipal) {
        if (rawBody == null || rawBody.isBlank()) {
            return new ResolutionResult("", Collections.emptyList(), Collections.emptyList());
        }

        Map<String, String> contextValues = buildContextMap(ticket, agentPrincipal);

        List<String> resolvedTokens = new ArrayList<>();
        List<String> unresolvedTokens = new ArrayList<>();

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(rawBody);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String token = matcher.group(1);
            if (contextValues.containsKey(token)) {
                String val = contextValues.get(token);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(val != null ? val : ""));
                resolvedTokens.add("{{" + token + "}}");
            } else if (ALLOWLISTED_TOKENS.contains(token)) {
                // Allowlisted but context not available for this run (e.g. ticket is null)
                matcher.appendReplacement(sb, Matcher.quoteReplacement(""));
                unresolvedTokens.add("{{" + token + "}}");
            } else {
                // Not in allowlist, leave as-is
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
                unresolvedTokens.add("{{" + token + "}}");
            }
        }
        matcher.appendTail(sb);

        return new ResolutionResult(sb.toString(), resolvedTokens, unresolvedTokens);
    }

    private Map<String, String> buildContextMap(TicketDto ticket, UserPrincipal agentPrincipal) {
        Map<String, String> map = new HashMap<>();

        // 1. Ticket Context
        if (ticket != null) {
            String ref = ticket.getPublicReference() != null ? ticket.getPublicReference() : "this case";
            String subject = ticket.getSubject() != null ? ticket.getSubject() : "your inquiry";
            String status = ticket.getStatus() != null ? ticket.getStatus() : "OPEN";
            String priority = ticket.getPriority() != null ? ticket.getPriority() : "NORMAL";
            String category = ticket.getCategoryName() != null ? ticket.getCategoryName()
                    : (ticket.getCategoryCode() != null ? ticket.getCategoryCode() : "General Support");
            String queue = ticket.getAssignedQueueName() != null ? ticket.getAssignedQueueName() : "General Queue";
            String reqName = ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer";
            String reqEmail = ticket.getRequesterEmail() != null ? ticket.getRequesterEmail() : "";
            String company = ticket.getCompanyId() != null ? ticket.getCompanyId() : "HirrApp";

            map.put("ticket.reference", ref);
            map.put("ticket.subject", subject);
            map.put("ticket.title", subject);
            map.put("ticket.status", status);
            map.put("ticket.priority", priority);
            map.put("ticket.category", category);
            map.put("ticket.queue", queue);
            map.put("requester.name", reqName);
            map.put("requester.firstName", extractFirstName(reqName));
            map.put("requester.email", reqEmail);
            map.put("company.name", company);
        } else {
            map.put("ticket.reference", "this case");
            map.put("ticket.subject", "your inquiry");
            map.put("ticket.title", "your inquiry");
            map.put("ticket.status", "OPEN");
            map.put("ticket.priority", "NORMAL");
            map.put("ticket.category", "General Support");
            map.put("ticket.queue", "General Queue");
            map.put("requester.name", "Customer");
            map.put("requester.firstName", "Customer");
            map.put("requester.email", "your registered email");
            map.put("company.name", "HirrApp");
        }

        // 2. Agent Principal Context
        if (agentPrincipal != null) {
            String first = agentPrincipal.getFirstName() != null ? agentPrincipal.getFirstName() : "";
            String last = agentPrincipal.getLastName() != null ? agentPrincipal.getLastName() : "";
            String full = (first + " " + last).trim();
            if (full.isEmpty()) {
                full = agentPrincipal.getUsername() != null ? agentPrincipal.getUsername() : "Support Agent";
            }
            if (first.isEmpty()) {
                first = full;
            }
            String email = agentPrincipal.getEmail() != null ? agentPrincipal.getEmail() : "support@hirrapp.com";

            map.put("agent.name", full);
            map.put("agent.firstName", first);
            map.put("agent.email", email);
        } else {
            map.put("agent.name", "Support Team");
            map.put("agent.firstName", "Support");
            map.put("agent.email", "support@hirrapp.com");
        }

        return map;
    }

    private String extractFirstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "Customer";
        }
        String trimmed = fullName.trim();
        int spaceIdx = trimmed.indexOf(' ');
        if (spaceIdx > 0) {
            return trimmed.substring(0, spaceIdx);
        }
        return trimmed;
    }
}
