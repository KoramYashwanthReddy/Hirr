package com.hyrrapp.search.querybuilder;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class QueryBuilderCompilerAndValidator {

    private final QueryBuilderFieldRegistry fieldRegistry;
    private final BooleanSearchService booleanSearchService;

    public static final int MAX_NESTING_DEPTH = 5;
    public static final int MAX_TOTAL_CONDITIONS = 32;

    /**
     * Validates a complete structured query builder request against syntax, types, and permissions.
     */
    public void validate(StructuredQueryBuilderRequest request, SearchPrincipal principal) {
        if (request == null) {
            throw new QueryBuilderValidationException("Structured query request cannot be null");
        }
        String domain = request.getDomain();
        if (domain == null || domain.isBlank()) {
            throw new QueryBuilderValidationException("Search domain must be specified");
        }

        ConditionGroupDto rootGroup = request.getRootGroup();
        if (rootGroup == null) {
            throw new QueryBuilderValidationException("Root condition group cannot be null");
        }

        int totalConditions = countConditions(rootGroup);
        if (totalConditions == 0) {
            throw new QueryBuilderValidationException("Query must contain at least one condition");
        }
        if (totalConditions > MAX_TOTAL_CONDITIONS) {
            throw new QueryBuilderValidationException("Query exceeds maximum allowed condition count of " + MAX_TOTAL_CONDITIONS + " (found: " + totalConditions + ")");
        }

        int maxDepth = calculateDepth(rootGroup, 1);
        if (maxDepth > MAX_NESTING_DEPTH) {
            throw new QueryBuilderValidationException("Query exceeds maximum allowed nesting depth of " + MAX_NESTING_DEPTH + " (found: " + maxDepth + ")");
        }

        validateGroup(rootGroup, domain, principal, 1);
    }

    private void validateGroup(ConditionGroupDto group, String domain, SearchPrincipal principal, int depth) {
        if (group == null) {
            return;
        }

        if (group.getConditions() != null) {
            for (ConditionRuleDto condition : group.getConditions()) {
                validateCondition(condition, domain, principal);
            }
        }

        if (group.getGroups() != null) {
            for (ConditionGroupDto childGroup : group.getGroups()) {
                validateGroup(childGroup, domain, principal, depth + 1);
            }
        }
    }

    private void validateCondition(ConditionRuleDto condition, String domain, SearchPrincipal principal) {
        if (condition == null) {
            throw new QueryBuilderValidationException("Condition rule cannot be null");
        }
        String field = condition.getField();
        if (field == null || field.isBlank()) {
            throw new QueryBuilderValidationException("Condition field name must be specified");
        }

        QueryBuilderOperator operator = condition.getOperator();
        if (operator == null) {
            throw new QueryBuilderValidationException("Condition operator must be specified for field '" + field + "'");
        }

        SearchableFieldDescriptorDto descriptor = fieldRegistry.findField(domain, field)
                .orElseThrow(() -> new QueryBuilderValidationException("Unsupported field '" + field + "' for search domain '" + domain + "'"));

        if (!operator.supports(descriptor.getFieldType())) {
            throw new QueryBuilderValidationException("Operator '" + operator.name() + "' is not supported for field '" + field + "' of type " + descriptor.getFieldType());
        }

        fieldRegistry.validateFieldAccess(domain, field, principal);

        // Value presence check
        if (!operator.requiresNoValue()) {
            Object val = condition.getValue();
            if (val == null || (val instanceof String s && s.isBlank())) {
                throw new QueryBuilderValidationException("Value cannot be empty for field '" + field + "' with operator '" + operator.name() + "'");
            }

            if (operator.requiresSecondaryValue()) {
                Object secVal = condition.getSecondaryValue();
                if (secVal == null || (secVal instanceof String s && s.isBlank())) {
                    throw new QueryBuilderValidationException("Secondary value cannot be empty for BETWEEN operator on field '" + field + "'");
                }
            }
        }
    }

    private int countConditions(ConditionGroupDto group) {
        if (group == null) {
            return 0;
        }
        int count = group.getConditions() != null ? group.getConditions().size() : 0;
        if (group.getGroups() != null) {
            for (ConditionGroupDto child : group.getGroups()) {
                count += countConditions(child);
            }
        }
        return count;
    }

    private int calculateDepth(ConditionGroupDto group, int currentDepth) {
        if (group == null || group.getGroups() == null || group.getGroups().isEmpty()) {
            return currentDepth;
        }
        int max = currentDepth;
        for (ConditionGroupDto child : group.getGroups()) {
            max = Math.max(max, calculateDepth(child, currentDepth + 1));
        }
        return max;
    }

    /**
     * Generates a preview DTO with human-readable and compiled Boolean representations.
     */
    public QueryBuilderPreviewDto preview(StructuredQueryBuilderRequest request, SearchPrincipal principal) {
        List<String> messages = new ArrayList<>();
        boolean valid = true;
        try {
            validate(request, principal);
        } catch (QueryBuilderValidationException ex) {
            valid = false;
            messages.add(ex.getMessage());
        }

        String humanReadable = compileToHumanReadable(request.getRootGroup(), request.getDomain());
        String compiledBoolean = compileToBooleanQuery(request.getRootGroup(), request.getDomain());

        return QueryBuilderPreviewDto.builder()
                .domain(request.getDomain())
                .humanReadable(humanReadable)
                .compiledBooleanQuery(compiledBoolean)
                .valid(valid)
                .validationMessages(messages)
                .build();
    }

    /**
     * Compiles a ConditionGroup into a human-readable summary string.
     */
    public String compileToHumanReadable(ConditionGroupDto group, String domain) {
        if (group == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();

        if (group.getConditions() != null) {
            for (ConditionRuleDto condition : group.getConditions()) {
                String desc = formatConditionHuman(condition, domain);
                if (!desc.isBlank()) {
                    parts.add(desc);
                }
            }
        }

        if (group.getGroups() != null) {
            for (ConditionGroupDto child : group.getGroups()) {
                String childDesc = compileToHumanReadable(child, domain);
                if (!childDesc.isBlank()) {
                    parts.add("(" + childDesc + ")");
                }
            }
        }

        if (parts.isEmpty()) {
            return "";
        }

        String combinatorStr = " " + (group.getCombinator() != null ? group.getCombinator().name() : "AND") + " ";
        String joined = String.join(combinatorStr, parts);
        return group.isNegated() ? "NOT (" + joined + ")" : joined;
    }

    private String formatConditionHuman(ConditionRuleDto condition, String domain) {
        String field = condition.getField();
        Optional<SearchableFieldDescriptorDto> descriptor = fieldRegistry.findField(domain, field);
        String displayName = descriptor.map(SearchableFieldDescriptorDto::getDisplayName).orElse(field);

        QueryBuilderOperator op = condition.getOperator();
        Object val = condition.getValue();
        Object secVal = condition.getSecondaryValue();

        String expr;
        if (op == null) {
            expr = displayName + " = " + val;
        } else if (op.requiresNoValue()) {
            expr = displayName + " " + op.getSymbol();
        } else if (op == QueryBuilderOperator.BETWEEN) {
            expr = displayName + " BETWEEN " + val + " AND " + secVal;
        } else if (op == QueryBuilderOperator.CONTAINS_ALL || op == QueryBuilderOperator.CONTAINS_ANY) {
            expr = displayName + " " + op.name().replace('_', ' ') + " (" + formatValueList(val) + ")";
        } else {
            expr = displayName + " " + op.getSymbol() + " " + formatValue(val);
        }

        return condition.isNegated() ? "NOT (" + expr + ")" : expr;
    }

    /**
     * Compiles a ConditionGroup into a canonical Module 61 Boolean expression string.
     */
    public String compileToBooleanQuery(ConditionGroupDto group, String domain) {
        if (group == null) {
            return "";
        }
        List<String> clauses = new ArrayList<>();

        if (group.getConditions() != null) {
            for (ConditionRuleDto condition : group.getConditions()) {
                String clause = compileConditionToBoolean(condition, domain);
                if (!clause.isBlank()) {
                    clauses.add(clause);
                }
            }
        }

        if (group.getGroups() != null) {
            for (ConditionGroupDto child : group.getGroups()) {
                String childClause = compileToBooleanQuery(child, domain);
                if (!childClause.isBlank()) {
                    clauses.add("(" + childClause + ")");
                }
            }
        }

        if (clauses.isEmpty()) {
            return "";
        }

        String combinator = " " + (group.getCombinator() != null ? group.getCombinator().name() : "AND") + " ";
        String joined = String.join(combinator, clauses);
        return group.isNegated() ? "NOT (" + joined + ")" : joined;
    }

    private String compileConditionToBoolean(ConditionRuleDto condition, String domain) {
        String field = condition.getField().trim().toLowerCase(Locale.ROOT);
        QueryBuilderOperator op = condition.getOperator();
        Object val = condition.getValue();
        Object secVal = condition.getSecondaryValue();

        if (op == null) {
            return field + ":\"" + escapeQuote(val) + "\"";
        }

        String clause;
        switch (op) {
            case EQUALS, EXACT_PHRASE:
                clause = field + ":\"" + escapeQuote(val) + "\"";
                break;
            case CONTAINS, STARTS_WITH:
                clause = field + ":" + formatTokenOrPhrase(val);
                break;
            case DOES_NOT_CONTAIN, EXCLUDES:
                clause = "NOT " + field + ":" + formatTokenOrPhrase(val);
                break;
            case CONTAINS_ALL:
                List<String> allItems = parseValueList(val);
                if (allItems.size() == 1) {
                    clause = field + ":\"" + escapeQuote(allItems.get(0)) + "\"";
                } else {
                    List<String> subClauses = allItems.stream().map(item -> field + ":\"" + escapeQuote(item) + "\"").toList();
                    clause = "(" + String.join(" AND ", subClauses) + ")";
                }
                break;
            case CONTAINS_ANY:
                List<String> anyItems = parseValueList(val);
                if (anyItems.size() == 1) {
                    clause = field + ":\"" + escapeQuote(anyItems.get(0)) + "\"";
                } else {
                    List<String> subClauses = anyItems.stream().map(item -> field + ":\"" + escapeQuote(item) + "\"").toList();
                    clause = "(" + String.join(" OR ", subClauses) + ")";
                }
                break;
            case GREATER_THAN:
                clause = field + ":>" + val;
                break;
            case GREATER_THAN_OR_EQUAL:
                clause = field + ":>=" + val;
                break;
            case LESS_THAN:
                clause = field + ":<" + val;
                break;
            case LESS_THAN_OR_EQUAL:
                clause = field + ":<=" + val;
                break;
            case BETWEEN:
                clause = "(" + field + ":>=" + val + " AND " + field + ":<=" + secVal + ")";
                break;
            case IS_TRUE:
                clause = field + ":true";
                break;
            case IS_FALSE:
                clause = field + ":false";
                break;
            case WITHIN:
                clause = field + ":\"" + escapeQuote(val) + "\"";
                break;
            default:
                clause = field + ":" + formatTokenOrPhrase(val);
        }

        return condition.isNegated() ? "NOT (" + clause + ")" : clause;
    }

    /**
     * Compiles the condition group into a validated Module 61 BooleanExpressionNode AST.
     */
    public BooleanExpressionNode compileToAst(ConditionGroupDto group, String domain) {
        String booleanQueryStr = compileToBooleanQuery(group, domain);
        if (booleanQueryStr.isBlank()) {
            return null;
        }
        return booleanSearchService.parseToAst(booleanQueryStr);
    }

    private String formatValue(Object val) {
        if (val == null) return "";
        return String.valueOf(val);
    }

    private String formatValueList(Object val) {
        List<String> items = parseValueList(val);
        return String.join(", ", items);
    }

    private List<String> parseValueList(Object val) {
        if (val == null) return Collections.emptyList();
        if (val instanceof List<?> list) {
            return list.stream().map(String::valueOf).map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
        String str = String.valueOf(val).trim();
        if (str.startsWith("[") && str.endsWith("]")) {
            str = str.substring(1, str.length() - 1);
        }
        return Arrays.stream(str.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String formatTokenOrPhrase(Object val) {
        String s = String.valueOf(val).trim();
        if (s.contains(" ") && !s.startsWith("\"")) {
            return "\"" + escapeQuote(s) + "\"";
        }
        return escapeQuote(s);
    }

    private String escapeQuote(Object val) {
        if (val == null) return "";
        String s = String.valueOf(val).trim();
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
            s = s.substring(1, s.length() - 1);
        }
        return s.replace("\"", "\\\"");
    }
}

