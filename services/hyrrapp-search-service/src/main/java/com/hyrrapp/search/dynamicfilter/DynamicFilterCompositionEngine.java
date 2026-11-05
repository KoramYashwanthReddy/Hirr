package com.hyrrapp.search.dynamicfilter;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.querybuilder.LogicalCombinator;
import com.hyrrapp.search.querybuilder.QueryBuilderOperator;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministic Dynamic Filter Composition and Validation Engine (Module 65).
 * <p>
 * Validates multi-criteria filter groups, enforces depth and complexity limits, compiles
 * structured filter trees into canonical Module 61 Boolean AST expressions, and combines
 * them with existing search queries from Modules 61–64.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DynamicFilterCompositionEngine {

    private static final int MAX_NESTING_DEPTH = 5;
    private static final int MAX_TOTAL_RULES = 32;

    private final DynamicFilterMetadataRegistry metadataRegistry;
    private final BooleanSearchService booleanSearchService;

    /**
     * Validates a dynamic filter group tree and produces a dual preview.
     */
    public DynamicFilterPreviewDto validateAndPreview(DynamicFilterRequest request, SearchPrincipal principal) {
        SearchEntityType domain = request.getDomain() != null ? request.getDomain() : SearchEntityType.JOB;
        DynamicFilterGroupDto root = request.getFilterGroup();

        List<String> messages = new ArrayList<>();
        if (root == null || (isEmpty(root))) {
            return DynamicFilterPreviewDto.builder()
                    .valid(true)
                    .domain(domain)
                    .humanReadableFilterExpression("(No dynamic filters applied)")
                    .compiledBooleanFilter("*")
                    .astValid(true)
                    .ruleCount(0)
                    .depth(0)
                    .build();
        }

        int depth = computeDepth(root);
        int ruleCount = countRules(root);

        if (depth > MAX_NESTING_DEPTH) {
            messages.add("Filter group nesting depth (" + depth + ") exceeds maximum limit of " + MAX_NESTING_DEPTH);
        }
        if (ruleCount > MAX_TOTAL_RULES) {
            messages.add("Total filter rules (" + ruleCount + ") exceeds maximum permitted limit of " + MAX_TOTAL_RULES);
        }

        // Validate individual rules recursively
        validateGroupRecursively(root, domain, principal, messages);

        boolean valid = messages.isEmpty();
        String humanExpr = valid ? compileToHumanReadable(root, domain) : "(Invalid filter expression)";
        String compiledBoolean = valid ? compileToBooleanExpression(root) : "";

        boolean astValid = false;
        if (valid && !compiledBoolean.isBlank() && !compiledBoolean.equals("*")) {
            try {
                BooleanExpressionNode ast = booleanSearchService.parseToAst(compiledBoolean);
                astValid = (ast != null);
            } catch (Exception e) {
                messages.add("Compiled Boolean expression failed AST validation: " + e.getMessage());
                valid = false;
            }
        } else if (valid) {
            astValid = true;
        }

        return DynamicFilterPreviewDto.builder()
                .valid(valid)
                .domain(domain)
                .humanReadableFilterExpression(humanExpr)
                .compiledBooleanFilter(compiledBoolean)
                .astValid(astValid)
                .ruleCount(ruleCount)
                .depth(depth)
                .validationMessages(messages)
                .build();
    }

    private void validateGroupRecursively(
            DynamicFilterGroupDto group,
            SearchEntityType domain,
            SearchPrincipal principal,
            List<String> messages
    ) {
        if (group == null) return;

        if (group.getRules() != null) {
            for (DynamicFilterRuleDto rule : group.getRules()) {
                validateRule(rule, domain, principal, messages);
            }
        }

        if (group.getGroups() != null) {
            for (DynamicFilterGroupDto child : group.getGroups()) {
                validateGroupRecursively(child, domain, principal, messages);
            }
        }
    }

    private void validateRule(
            DynamicFilterRuleDto rule,
            SearchEntityType domain,
            SearchPrincipal principal,
            List<String> messages
    ) {
        if (rule.getField() == null || rule.getField().isBlank()) {
            messages.add("Filter rule missing required field identifier.");
            return;
        }

        Optional<DynamicFilterDefinitionDto> defOpt = metadataRegistry.getDefinition(domain, rule.getField());
        if (defOpt.isEmpty()) {
            messages.add("Unknown or unsupported filter field '" + rule.getField() + "' for domain " + domain);
            return;
        }

        DynamicFilterDefinitionDto def = defOpt.get();

        // Check role requirements
        if (def.isRequiresRecruiterOrAdmin() && !isRecruiterOrAdmin(principal)) {
            messages.add("Access denied: field '" + rule.getField() + "' requires recruiter or admin privileges.");
            return;
        }

        // Check operator compatibility
        if (rule.getOperator() == null) {
            messages.add("Missing comparison operator for field '" + rule.getField() + "'.");
            return;
        }

        if (!def.getSupportedOperators().contains(rule.getOperator())) {
            messages.add("Operator " + rule.getOperator() + " is not permitted for field '" + rule.getField() + "'.");
            return;
        }

        // Check unary vs binary requirements
        if (!rule.getOperator().requiresNoValue()) {
            if (rule.getValues() == null || rule.getValues().isEmpty()) {
                messages.add("Field '" + rule.getField() + "' with operator " + rule.getOperator() + " requires at least one value.");
            }
            if (rule.getOperator() == QueryBuilderOperator.BETWEEN && (rule.getSecondaryValue() == null || rule.getSecondaryValue().isBlank())) {
                messages.add("Operator BETWEEN for field '" + rule.getField() + "' requires a secondary value.");
            }
        }

        // Check enum values
        if (def.getValueType() == FilterValueType.ENUM && def.getAllowedValues() != null && !def.getAllowedValues().isEmpty()) {
            if (rule.getValues() != null) {
                for (String val : rule.getValues()) {
                    boolean match = def.getAllowedValues().stream().anyMatch(allowed -> allowed.equalsIgnoreCase(val));
                    if (!match) {
                        messages.add("Value '" + val + "' is not a valid option for enum field '" + rule.getField() + "'. Allowed: " + def.getAllowedValues());
                    }
                }
            }
        }

        // Check numeric format
        if (def.getValueType() == FilterValueType.NUMERIC && rule.getValues() != null) {
            for (String val : rule.getValues()) {
                try {
                    Double.parseDouble(val);
                } catch (NumberFormatException e) {
                    messages.add("Field '" + rule.getField() + "' requires a numeric value, but got: " + val);
                }
            }
        }
    }

    /**
     * Compiles the dynamic filter tree into a human-readable expression string.
     */
    public String compileToHumanReadable(DynamicFilterGroupDto group, SearchEntityType domain) {
        if (group == null || isEmpty(group)) return "(No filters)";

        List<String> parts = new ArrayList<>();

        if (group.getRules() != null) {
            for (DynamicFilterRuleDto rule : group.getRules()) {
                parts.add(formatRuleHumanReadable(rule, domain));
            }
        }

        if (group.getGroups() != null) {
            for (DynamicFilterGroupDto child : group.getGroups()) {
                if (!isEmpty(child)) {
                    parts.add(compileToHumanReadable(child, domain));
                }
            }
        }

        if (parts.isEmpty()) return "(No filters)";

        String joiner = group.getCombinator() == LogicalCombinator.OR ? " OR " : " AND ";
        String joined = String.join(joiner, parts);

        if (parts.size() > 1) {
            joined = "(" + joined + ")";
        }

        if (group.isNegated()) {
            joined = "NOT " + joined;
        }

        return joined;
    }

    private String formatRuleHumanReadable(DynamicFilterRuleDto rule, SearchEntityType domain) {
        Optional<DynamicFilterDefinitionDto> defOpt = metadataRegistry.getDefinition(domain, rule.getField());
        String display = defOpt.map(DynamicFilterDefinitionDto::getDisplayName).orElse(rule.getField());

        StringBuilder sb = new StringBuilder();
        if (rule.isNegated()) {
            sb.append("NOT (");
        }

        sb.append(display).append(" ").append(rule.getOperator().getSymbol());

        if (!rule.getOperator().requiresNoValue()) {
            if (rule.getOperator() == QueryBuilderOperator.BETWEEN) {
                sb.append(" [").append(rule.getPrimaryValue()).append(" AND ").append(rule.getSecondaryValue()).append("]");
            } else if (rule.getValues().size() > 1) {
                sb.append(" (").append(String.join(", ", rule.getValues())).append(")");
            } else {
                sb.append(" \"").append(rule.getPrimaryValue()).append("\"");
            }
        }

        if (rule.isNegated()) {
            sb.append(")");
        }

        return sb.toString();
    }

    /**
     * Compiles the dynamic filter tree into a canonical Module 61 Boolean query expression.
     */
    public String compileToBooleanExpression(DynamicFilterGroupDto group) {
        if (group == null || isEmpty(group)) return "*";

        List<String> parts = new ArrayList<>();

        if (group.getRules() != null) {
            for (DynamicFilterRuleDto rule : group.getRules()) {
                String token = compileRuleToBooleanToken(rule);
                if (token != null && !token.isBlank()) {
                    parts.add(token);
                }
            }
        }

        if (group.getGroups() != null) {
            for (DynamicFilterGroupDto child : group.getGroups()) {
                if (!isEmpty(child)) {
                    String childCompiled = compileToBooleanExpression(child);
                    if (!childCompiled.isBlank() && !childCompiled.equals("*")) {
                        parts.add(childCompiled);
                    }
                }
            }
        }

        if (parts.isEmpty()) return "*";

        String joiner = group.getCombinator() == LogicalCombinator.OR ? " OR " : " AND ";
        String joined = String.join(joiner, parts);

        if (parts.size() > 1) {
            joined = "(" + joined + ")";
        }

        if (group.isNegated()) {
            joined = "NOT " + joined;
        }

        return joined;
    }

    private String compileRuleToBooleanToken(DynamicFilterRuleDto rule) {
        String field = rule.getField();
        QueryBuilderOperator op = rule.getOperator();
        String primary = rule.getPrimaryValue();

        String token;
        switch (op) {
            case EQUALS, EXACT_PHRASE, ON -> {
                if ("true".equalsIgnoreCase(primary) || "false".equalsIgnoreCase(primary)) {
                    token = field + ":" + primary.toLowerCase(Locale.ROOT);
                } else {
                    token = field + ":\"" + primary + "\"";
                }
            }
            case DOES_NOT_CONTAIN -> token = "NOT " + field + ":\"" + primary + "\"";
            case CONTAINS -> token = field + ":\"" + primary + "\"";
            case STARTS_WITH -> token = field + ":\"" + primary + "*\"";
            case GREATER_THAN -> token = field + ":>" + primary;
            case GREATER_THAN_OR_EQUAL, MINIMUM -> token = field + ":>=" + primary;
            case LESS_THAN -> token = field + ":<" + primary;
            case LESS_THAN_OR_EQUAL, MAXIMUM -> token = field + ":<=" + primary;
            case AFTER -> token = field + ":>=\"" + primary + "\"";
            case BEFORE -> token = field + ":<\"" + primary + "\"";
            case IS_TRUE -> token = field + ":true";
            case IS_FALSE -> token = field + ":false";
            case BETWEEN -> token = "(" + field + ":>=" + primary + " AND " + field + ":<=" + rule.getSecondaryValue() + ")";
            case CONTAINS_ANY, WITHIN -> {
                List<String> inClauses = new ArrayList<>();
                if (rule.getValues() != null) {
                    for (String v : rule.getValues()) {
                        inClauses.add(field + ":\"" + v + "\"");
                    }
                }
                token = inClauses.isEmpty() ? field + ":\"" + primary + "\""
                        : inClauses.size() == 1 ? inClauses.get(0)
                        : "(" + String.join(" OR ", inClauses) + ")";
            }
            case CONTAINS_ALL -> {
                List<String> allClauses = new ArrayList<>();
                if (rule.getValues() != null) {
                    for (String v : rule.getValues()) {
                        allClauses.add(field + ":\"" + v + "\"");
                    }
                }
                token = allClauses.isEmpty() ? field + ":\"" + primary + "\""
                        : allClauses.size() == 1 ? allClauses.get(0)
                        : "(" + String.join(" AND ", allClauses) + ")";
            }
            case EXCLUDES -> {
                List<String> exClauses = new ArrayList<>();
                if (rule.getValues() != null) {
                    for (String v : rule.getValues()) {
                        exClauses.add("NOT " + field + ":\"" + v + "\"");
                    }
                }
                token = exClauses.isEmpty() ? "NOT " + field + ":\"" + primary + "\""
                        : exClauses.size() == 1 ? exClauses.get(0)
                        : "(" + String.join(" AND ", exClauses) + ")";
            }
            default -> token = field + ":\"" + primary + "\"";
        }

        if (rule.isNegated()) {
            token = "NOT " + token;
        }

        return token;
    }

    /**
     * Combines an optional base query (Boolean, natural-language, or keyword) with compiled dynamic filters.
     */
    public String combineQueryWithFilters(String rawQuery, String compiledFilter) {
        boolean hasQuery = (rawQuery != null && !rawQuery.isBlank() && !rawQuery.equals("*"));
        boolean hasFilter = (compiledFilter != null && !compiledFilter.isBlank() && !compiledFilter.equals("*"));

        if (hasQuery && hasFilter) {
            return "(" + rawQuery.trim() + ") AND (" + compiledFilter.trim() + ")";
        } else if (hasQuery) {
            return rawQuery.trim();
        } else if (hasFilter) {
            return compiledFilter.trim();
        } else {
            return "*";
        }
    }

    public String composeFinalQuery(String rawQuery, String compiledFilter) {
        return combineQueryWithFilters(rawQuery, compiledFilter);
    }

    private int computeDepth(DynamicFilterGroupDto group) {
        if (group == null) return 0;
        int maxChildDepth = 0;
        if (group.getGroups() != null) {
            for (DynamicFilterGroupDto child : group.getGroups()) {
                maxChildDepth = Math.max(maxChildDepth, computeDepth(child));
            }
        }
        return 1 + maxChildDepth;
    }

    private int countRules(DynamicFilterGroupDto group) {
        if (group == null) return 0;
        int count = group.getRules() != null ? group.getRules().size() : 0;
        if (group.getGroups() != null) {
            for (DynamicFilterGroupDto child : group.getGroups()) {
                count += countRules(child);
            }
        }
        return count;
    }

    private boolean isEmpty(DynamicFilterGroupDto group) {
        boolean noRules = (group.getRules() == null || group.getRules().isEmpty());
        boolean noGroups = (group.getGroups() == null || group.getGroups().stream().allMatch(this::isEmpty));
        return noRules && noGroups;
    }

    private boolean isRecruiterOrAdmin(SearchPrincipal principal) {
        if (principal == null || principal.getRole() == null) return false;
        String role = principal.getRole().toUpperCase(Locale.ROOT);
        return role.contains("RECRUITER") ||
               role.contains("ADMIN") ||
               role.contains("OWNER") ||
               role.contains("SUPER_ADMIN");
    }
}

