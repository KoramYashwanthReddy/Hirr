package com.hyrrapp.modules.support.notification.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TemplateRenderingEngine {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*\\}\\}");
    private static final Pattern SCRIPT_TAG_PATTERN = Pattern.compile("(?i)<script.*?>.*?</script.*?>", Pattern.DOTALL);
    private static final Pattern DANGEROUS_SCHEMES = Pattern.compile("(?i)(javascript:|data:|vbscript:)[^\\s]*");

    public static final Set<String> DEFAULT_ALLOWLISTED_VARIABLES = Set.of(
            "ticketReference",
            "recipientName",
            "ticketSubject",
            "ticketStatus",
            "ticketPriority",
            "queueName",
            "actionUrl",
            "companyId",
            "assignedAgentName",
            "timestamp",
            "slaBreachTime"
    );

    public String render(String templateText, Map<String, Object> variables) {
        if (templateText == null || templateText.isBlank()) {
            return "";
        }
        if (variables == null) {
            variables = Collections.emptyMap();
        }

        // 1. Sanitize base template text for script tags
        String sanitizedText = sanitizeText(templateText);

        // 2. Perform variable interpolation
        Matcher matcher = VARIABLE_PATTERN.matcher(sanitizedText);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String varName = matcher.group(1);
            Object rawValue = variables.get(varName);
            String replacement;
            if (rawValue != null) {
                replacement = escapeHtml(String.valueOf(rawValue));
            } else {
                replacement = matcher.group(0); // keep unresolved placeholder
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);

        // 3. Final safety sanitization
        return sanitizeText(sb.toString());
    }

    public List<String> extractVariableNames(String templateText) {
        if (templateText == null || templateText.isBlank()) {
            return Collections.emptyList();
        }
        Set<String> variables = new LinkedHashSet<>();
        Matcher matcher = VARIABLE_PATTERN.matcher(templateText);
        while (matcher.find()) {
            variables.add(matcher.group(1));
        }
        return new ArrayList<>(variables);
    }

    public List<String> validateVariables(String templateText, Collection<String> declaredSchema) {
        List<String> violations = new ArrayList<>();
        List<String> used = extractVariableNames(templateText);
        Set<String> allowed = new HashSet<>(DEFAULT_ALLOWLISTED_VARIABLES);
        if (declaredSchema != null) {
            allowed.addAll(declaredSchema);
        }

        for (String var : used) {
            if (!allowed.contains(var)) {
                violations.add("Variable '" + var + "' is not declared in allowlist/schema");
            }
        }
        return violations;
    }

    public String sanitizeText(String input) {
        if (input == null) return null;
        // Strip script tags
        String clean = SCRIPT_TAG_PATTERN.matcher(input).replaceAll("");
        // Strip dangerous URI schemes
        clean = DANGEROUS_SCHEMES.matcher(clean).replaceAll("[blocked-uri]");
        return clean;
    }

    public String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

