package com.hyrrapp.modules.search.suggestion;

import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.BooleanAssistanceRequest;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.BooleanAssistanceResponse;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Deterministic Boolean Query Assistance Engine (HUSP Module 76 & Module 61).
 * Inspects Boolean grammar, detects syntax errors, and provides next-token hints.
 */
@Component
public class DeterministicBooleanAssistanceEngine {

    public BooleanAssistanceResponse evaluate(BooleanAssistanceRequest request) {
        String query = request != null && request.getQuery() != null ? request.getQuery() : "";
        String trimmed = query.trim();

        if (trimmed.isEmpty()) {
            return BooleanAssistanceResponse.builder()
                    .query(query)
                    .isValid(true)
                    .nextExpectedTokens(List.of("TERM", "PHRASE", "(", "NOT"))
                    .suggestedOperators(List.of("AND", "OR", "NOT"))
                    .normalizedQuery("")
                    .unclosedParentheses(0)
                    .unclosedQuotes(false)
                    .build();
        }

        // Standardize operators
        String normalized = trimmed
                .replaceAll("(?i)\\b(and)\\b", "AND")
                .replaceAll("(?i)\\b(or)\\b", "OR")
                .replaceAll("(?i)\\b(not)\\b", "NOT");

        long quoteCount = trimmed.chars().filter(ch -> ch == '"').count();
        boolean unclosedQuotes = quoteCount % 2 != 0;

        long openParens = trimmed.chars().filter(ch -> ch == '(').count();
        long closeParens = trimmed.chars().filter(ch -> ch == ')').count();
        int unclosedParens = (int) (openParens - closeParens);

        String[] tokens = normalized.split("\\s+");
        String lastToken = tokens[tokens.length - 1];

        boolean isValid = true;
        String syntaxError = null;
        List<String> nextExpectedTokens = new ArrayList<>();
        List<String> suggestedOperators = new ArrayList<>();

        if (unclosedQuotes) {
            isValid = false;
            syntaxError = "Unclosed double quotation mark in query.";
            nextExpectedTokens.add("\"");
        } else if (unclosedParens > 0) {
            isValid = false;
            syntaxError = "Unclosed parenthesis detected (" + unclosedParens + " missing ')').";
            nextExpectedTokens.add(")");
        } else if (unclosedParens < 0) {
            isValid = false;
            syntaxError = "Unexpected closing parenthesis without matching open parenthesis.";
        }

        // Check operator placement
        if ("AND".equals(lastToken) || "OR".equals(lastToken)) {
            isValid = false;
            if (syntaxError == null) {
                syntaxError = "Dangling operator '" + lastToken + "' at end of query.";
            }
            nextExpectedTokens.addAll(List.of("TERM", "PHRASE", "(", "NOT"));
        } else if ("NOT".equals(lastToken)) {
            isValid = false;
            if (syntaxError == null) {
                syntaxError = "Dangling 'NOT' operator at end of query.";
            }
            nextExpectedTokens.addAll(List.of("TERM", "PHRASE", "("));
        } else if ("(".equals(lastToken)) {
            isValid = false;
            if (syntaxError == null) {
                syntaxError = "Open parenthesis requires an operand.";
            }
            nextExpectedTokens.addAll(List.of("TERM", "PHRASE", "(", "NOT"));
        } else {
            // Last token is a term or closing parenthesis
            suggestedOperators.addAll(List.of("AND", "OR"));
            nextExpectedTokens.addAll(List.of("AND", "OR"));
            if (unclosedParens > 0) {
                nextExpectedTokens.add(")");
            }
        }

        // Check leading binary operators
        if (tokens.length > 0 && ("AND".equals(tokens[0]) || "OR".equals(tokens[0]))) {
            isValid = false;
            syntaxError = "Query cannot begin with binary operator '" + tokens[0] + "'.";
        }

        // Check consecutive binary operators
        for (int i = 0; i < tokens.length - 1; i++) {
            String curr = tokens[i];
            String next = tokens[i + 1];
            if (("AND".equals(curr) || "OR".equals(curr)) && ("AND".equals(next) || "OR".equals(next))) {
                isValid = false;
                syntaxError = "Consecutive binary operators '" + curr + " " + next + "' are invalid.";
                break;
            }
        }

        return BooleanAssistanceResponse.builder()
                .query(query)
                .isValid(isValid)
                .syntaxError(syntaxError)
                .nextExpectedTokens(nextExpectedTokens.stream().distinct().toList())
                .suggestedOperators(suggestedOperators)
                .normalizedQuery(normalized)
                .unclosedParentheses(Math.max(0, unclosedParens))
                .unclosedQuotes(unclosedQuotes)
                .build();
    }
}

