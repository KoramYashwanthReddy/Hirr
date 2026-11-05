package com.hyrrapp.modules.search.suggestion;

import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.QueryCorrectionDto;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic Query Correction Engine (HUSP Module 76).
 * Handles tech spelling corrections, inverted numeric ranges, and syntax closure errors.
 */
@Component
public class DeterministicQueryCorrectionEngine {

    private static final Map<String, String> COMMON_TYPOS = new HashMap<>();

    static {
        // Tech stack typos
        COMMON_TYPOS.put("sprng", "Spring Boot");
        COMMON_TYPOS.put("springg", "Spring Boot");
        COMMON_TYPOS.put("jva", "Java");
        COMMON_TYPOS.put("jav", "Java");
        COMMON_TYPOS.put("pytn", "Python");
        COMMON_TYPOS.put("pythn", "Python");
        COMMON_TYPOS.put("kubernets", "Kubernetes");
        COMMON_TYPOS.put("kubernetis", "Kubernetes");
        COMMON_TYPOS.put("dockr", "Docker");
        COMMON_TYPOS.put("dokcer", "Docker");
        COMMON_TYPOS.put("anglar", "Angular");
        COMMON_TYPOS.put("posgres", "PostgreSQL");
        COMMON_TYPOS.put("postgre", "PostgreSQL");
        COMMON_TYPOS.put("postgresq", "PostgreSQL");
        COMMON_TYPOS.put("typescrpt", "TypeScript");
        COMMON_TYPOS.put("typscript", "TypeScript");
        COMMON_TYPOS.put("kotln", "Kotlin");
        COMMON_TYPOS.put("azur", "Azure");
        COMMON_TYPOS.put("micoservices", "Microservices");
        COMMON_TYPOS.put("microservics", "Microservices");
        COMMON_TYPOS.put("mangodb", "MongoDB");
        COMMON_TYPOS.put("mongod", "MongoDB");
        COMMON_TYPOS.put("elsticsearch", "Elasticsearch");
        COMMON_TYPOS.put("elastisearch", "Elasticsearch");
        COMMON_TYPOS.put("opensearc", "OpenSearch");
        COMMON_TYPOS.put("terrafrm", "Terraform");
        COMMON_TYPOS.put("terform", "Terraform");
        COMMON_TYPOS.put("jenkns", "Jenkins");
        COMMON_TYPOS.put("selnium", "Selenium");

        // Indian City Typos / Historical Names
        COMMON_TYPOS.put("bangalore", "Bengaluru");
        COMMON_TYPOS.put("bengalor", "Bengaluru");
        COMMON_TYPOS.put("banglore", "Bengaluru");
        COMMON_TYPOS.put("hyderabd", "Hyderabad");
        COMMON_TYPOS.put("hydrabad", "Hyderabad");
        COMMON_TYPOS.put("bombay", "Mumbai");
        COMMON_TYPOS.put("madras", "Chennai");
        COMMON_TYPOS.put("calcutta", "Kolkata");
    }

    private static final Pattern RANGE_PATTERN = Pattern.compile("(?i)\\b(experience|exp|salary|ctc):(\\d+)-(\\d+)\\b");

    public List<QueryCorrectionDto> findCorrections(String query) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<QueryCorrectionDto> corrections = new ArrayList<>();

        // 1. Inverted Numeric Ranges Check
        Matcher rangeMatcher = RANGE_PATTERN.matcher(query);
        while (rangeMatcher.find()) {
            String field = rangeMatcher.group(1);
            int min = Integer.parseInt(rangeMatcher.group(2));
            int max = Integer.parseInt(rangeMatcher.group(3));
            if (min > max) {
                String original = rangeMatcher.group(0);
                String inverted = field + ":" + max + "-" + min;
                String fixedQuery = query.substring(0, rangeMatcher.start()) + inverted + query.substring(rangeMatcher.end());
                corrections.add(QueryCorrectionDto.builder()
                        .originalToken(original)
                        .suggestedCorrection(inverted)
                        .correctionType("RANGE_INVERSION")
                        .explanation("Minimum " + field + " (" + min + ") exceeds maximum (" + max + "). Inverted to " + max + "-" + min + ".")
                        .suggestedFullQuery(fixedQuery)
                        .build());
            }
        }

        // 2. Syntax Closure: Unclosed Quotes Check
        long quoteCount = query.chars().filter(ch -> ch == '"').count();
        if (quoteCount % 2 != 0) {
            String fixedQuery = query.trim() + "\"";
            corrections.add(QueryCorrectionDto.builder()
                    .originalToken(query)
                    .suggestedCorrection(fixedQuery)
                    .correctionType("SYNTAX_CLOSURE")
                    .explanation("Unclosed double-quote detected. Added closing quote.")
                    .suggestedFullQuery(fixedQuery)
                    .build());
        }

        // 3. Syntax Closure: Unclosed Parentheses Check
        long openParens = query.chars().filter(ch -> ch == '(').count();
        long closeParens = query.chars().filter(ch -> ch == ')').count();
        if (openParens > closeParens) {
            int missing = (int) (openParens - closeParens);
            String fixedQuery = query.trim() + ")".repeat(missing);
            corrections.add(QueryCorrectionDto.builder()
                    .originalToken(query)
                    .suggestedCorrection(fixedQuery)
                    .correctionType("SYNTAX_CLOSURE")
                    .explanation("Missing " + missing + " closing parenthesis. Added closing parenthesis.")
                    .suggestedFullQuery(fixedQuery)
                    .build());
        }

        // 4. Token Spelling Typos
        String[] tokens = query.split("\\s+");
        for (String token : tokens) {
            String clean = token.replaceAll("[^a-zA-Z0-9-]", "").toLowerCase(Locale.ROOT);
            if (COMMON_TYPOS.containsKey(clean)) {
                String replacement = COMMON_TYPOS.get(clean);
                String fixedQuery = query.replaceAll("(?i)\\b" + Pattern.quote(token) + "\\b", replacement);
                corrections.add(QueryCorrectionDto.builder()
                        .originalToken(token)
                        .suggestedCorrection(replacement)
                        .correctionType("SPELLING")
                        .explanation("Recognized common typo '" + token + "'. Did you mean '" + replacement + "'?")
                        .suggestedFullQuery(fixedQuery)
                        .build());
            }
        }

        return corrections;
    }
}

