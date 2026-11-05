package com.hyrrapp.search.context;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic classifier for search query refinement operations and contextual instructions (Module 64).
 * <p>
 * Evaluates whether an incoming query is a standalone new search or an operational refinement
 * of active session context.
 * <p>
 * Zero AI / Machine Learning: 100% deterministic pattern matching and grammar analysis.
 */
@Slf4j
@Component
public class ContextualRefinementClassifier {

    // Reset patterns
    private static final Pattern RESET_PATTERN = Pattern.compile(
            "^(?:start\\s+(?:a\\s+)?new\\s+search|new\\s+search|reset\\s+(?:the\\s+)?search|reset\\s+context|clear\\s+all|start\\s+over|reset)$",
            Pattern.CASE_INSENSITIVE
    );

    // Restore patterns
    private static final Pattern RESTORE_PATTERN = Pattern.compile(
            "^(?:restore\\s+(?:my\\s+)?(?:earlier|previous)\\s+(?:candidate\\s+|job\\s+)?search|restore\\s+(?:the\\s+)?previous\\s+search|go\\s+back|undo\\s+(?:last\\s+)?refinement|return\\s+to\\s+previous\\s+search)$",
            Pattern.CASE_INSENSITIVE
    );

    // Clear filter patterns
    private static final Pattern CLEAR_FILTER_PATTERN = Pattern.compile(
            "\\b(?:clear|remove|drop|reset)\\s+(?:the\\s+)?(location|experience|work\\s*mode|company|filter)\\b|\\b(?:any|all)\\s+locations?\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Exclude patterns
    private static final Pattern EXCLUDE_PATTERN = Pattern.compile(
            "^(?:exclude|without|no|except)\\s+(.+)$|\\b(?:exclude|without|except)\\s+([a-zA-Z0-9_#+\\s]+?)(?:\\s+developers?|\\s+engineers?|\\s+profiles?|\\s+roles?)?$",
            Pattern.CASE_INSENSITIVE
    );

    // Replace patterns
    private static final Pattern REPLACE_WITH_PATTERN = Pattern.compile(
            "^(?:replace|change|switch)\\s+([a-zA-Z0-9_#+\\s]+?)\\s+with\\s+([a-zA-Z0-9_#+\\s]+)$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CHANGE_LOCATION_PATTERN = Pattern.compile(
            "^(?:change|switch|update)\\s+location\\s+(?:to|in)\\s+([a-zA-Z0-9_#+\\s]+)$",
            Pattern.CASE_INSENSITIVE
    );

    // Add patterns
    private static final Pattern ADD_PATTERN = Pattern.compile(
            "^(?:add|include|with|plus|also\\s+add|also\\s+include)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE
    );

    // Narrow patterns
    private static final Pattern NARROW_PATTERN = Pattern.compile(
            "^(?:only|must\\s+have|restrict\\s+to)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE
    );

    // Broaden patterns
    private static final Pattern BROADEN_PATTERN = Pattern.compile(
            "^(?:also\\s+consider|include\\s+.+\\s+too|or\\s+.+)$",
            Pattern.CASE_INSENSITIVE
    );

    // Ambiguous reference patterns
    private static final Pattern AMBIGUOUS_REMOVE_SKILL = Pattern.compile(
            "^remove\\s+(?:that|the)\\s+skill$",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AMBIGUOUS_CHANGE_LOC = Pattern.compile(
            "^(?:change|update)\\s+(?:the\\s+)?location$",
            Pattern.CASE_INSENSITIVE
    );

    public record ClassificationResult(
            ContextRefinementOperation operation,
            boolean isRefinement,
            String extractedArgument,
            String secondaryArgument,
            boolean requiresClarification,
            String clarificationPrompt,
            ContextConflictType conflictType
    ) {}

    /**
     * Classifies the intent of an incoming query relative to active context.
     */
    public ClassificationResult classify(String query, SearchContextStateDto activeContext) {
        if (query == null || query.isBlank()) {
            return new ClassificationResult(ContextRefinementOperation.INITIAL_SEARCH, false, null, null, false, null, ContextConflictType.NONE);
        }

        String trimmed = query.trim();

        // 1. Reset check
        if (RESET_PATTERN.matcher(trimmed).matches()) {
            return new ClassificationResult(ContextRefinementOperation.RESET, true, null, null, false, null, ContextConflictType.NONE);
        }

        // 2. Restore check
        if (RESTORE_PATTERN.matcher(trimmed).matches()) {
            return new ClassificationResult(ContextRefinementOperation.RESTORE, true, null, null, false, null, ContextConflictType.NONE);
        }

        // If no active context exists, any query is an initial search
        if (activeContext == null || (activeContext.getSkills().isEmpty() && activeContext.getLocations().isEmpty() && activeContext.getJobTitles().isEmpty() && activeContext.getExperience() == null)) {
            return new ClassificationResult(ContextRefinementOperation.INITIAL_SEARCH, false, trimmed, null, false, null, ContextConflictType.NONE);
        }

        // 3. Ambiguous skill removal check
        if (AMBIGUOUS_REMOVE_SKILL.matcher(trimmed).matches()) {
            if (activeContext.getSkills().size() == 1) {
                return new ClassificationResult(ContextRefinementOperation.REMOVE, true, activeContext.getSkills().get(0), null, false, null, ContextConflictType.NONE);
            } else if (activeContext.getSkills().size() > 1) {
                String skillsList = String.join(", ", activeContext.getSkills());
                return new ClassificationResult(
                        ContextRefinementOperation.REMOVE,
                        true,
                        null,
                        null,
                        true,
                        "Multiple skills are active in your current search (" + skillsList + "). Please specify which skill to remove.",
                        ContextConflictType.AMBIGUOUS_REFERENCE
                );
            } else {
                return new ClassificationResult(
                        ContextRefinementOperation.REMOVE,
                        true,
                        null,
                        null,
                        true,
                        "No specific skills are currently active to remove.",
                        ContextConflictType.AMBIGUOUS_REFERENCE
                );
            }
        }

        // 4. Ambiguous location change check
        if (AMBIGUOUS_CHANGE_LOC.matcher(trimmed).matches()) {
            return new ClassificationResult(
                    ContextRefinementOperation.REPLACE,
                    true,
                    null,
                    null,
                    true,
                    "Please specify the new location you would like to search for (e.g., 'Change location to Bengaluru').",
                    ContextConflictType.AMBIGUOUS_REFERENCE
            );
        }

        // 5. Clear filter check
        Matcher clearFilterMatcher = CLEAR_FILTER_PATTERN.matcher(trimmed);
        if (clearFilterMatcher.find()) {
            String filterTarget = clearFilterMatcher.group(1);
            if (filterTarget == null) filterTarget = "location";
            return new ClassificationResult(ContextRefinementOperation.CLEAR_FILTER, true, filterTarget.trim(), null, false, null, ContextConflictType.NONE);
        }

        // 6. Explicit Replace check: "Replace Python with Kotlin"
        Matcher replaceMatcher = REPLACE_WITH_PATTERN.matcher(trimmed);
        if (replaceMatcher.matches()) {
            String from = replaceMatcher.group(1).trim();
            String to = replaceMatcher.group(2).trim();
            return new ClassificationResult(ContextRefinementOperation.REPLACE, true, from, to, false, null, ContextConflictType.NONE);
        }

        // 7. Change location check: "Change location to Bengaluru"
        Matcher changeLocMatcher = CHANGE_LOCATION_PATTERN.matcher(trimmed);
        if (changeLocMatcher.matches()) {
            String newLoc = changeLocMatcher.group(1).trim();
            return new ClassificationResult(ContextRefinementOperation.REPLACE, true, "location", newLoc, false, null, ContextConflictType.NONE);
        }

        // 8. Exclude check: "Exclude Android developers" / "Without Android"
        Matcher excludeMatcher = EXCLUDE_PATTERN.matcher(trimmed);
        if (excludeMatcher.matches()) {
            String target = excludeMatcher.group(1);
            if (target == null) target = excludeMatcher.group(2);
            return new ClassificationResult(ContextRefinementOperation.EXCLUDE, true, cleanToken(target), null, false, null, ContextConflictType.NONE);
        }

        // 9. Add check: "Add Spring Boot" / "With Spring Boot experience"
        Matcher addMatcher = ADD_PATTERN.matcher(trimmed);
        if (addMatcher.matches()) {
            String target = addMatcher.group(1).trim();
            return new ClassificationResult(ContextRefinementOperation.ADD, true, cleanToken(target), null, false, null, ContextConflictType.NONE);
        }

        // 10. Narrow check: "Only senior profiles" / "Only those with 5 years experience"
        Matcher narrowMatcher = NARROW_PATTERN.matcher(trimmed);
        if (narrowMatcher.matches()) {
            String target = narrowMatcher.group(1).trim();
            return new ClassificationResult(ContextRefinementOperation.NARROW, true, target, null, false, null, ContextConflictType.NONE);
        }

        // 11. Broaden check: "Include Python too" / "Also consider..."
        Matcher broadenMatcher = BROADEN_PATTERN.matcher(trimmed);
        if (broadenMatcher.matches()) {
            return new ClassificationResult(ContextRefinementOperation.BROADEN, true, trimmed, null, false, null, ContextConflictType.NONE);
        }

        // 12. Conversational follow-up phrases (e.g. "5 years experience", "in Hyderabad", "senior", "with Java")
        if (isConversationalFragment(trimmed)) {
            return new ClassificationResult(ContextRefinementOperation.ADD, true, trimmed, null, false, null, ContextConflictType.NONE);
        }

        // Default: If the query does not contain refinement language, check if it looks like a brand new search
        return new ClassificationResult(ContextRefinementOperation.INITIAL_SEARCH, false, trimmed, null, false, null, ContextConflictType.NONE);
    }

    private String cleanToken(String token) {
        if (token == null) return "";
        return token.replaceAll("(?i)\\b(developers?|engineers?|programmers?|profiles?|roles?|candidates?|experience)\\b", "").trim();
    }

    private boolean isConversationalFragment(String text) {
        String lower = text.toLowerCase();
        return lower.startsWith("in ") ||
               lower.startsWith("with ") ||
               lower.startsWith("only ") ||
               lower.matches(".*\\b\\d+\\s+years?.*") ||
               lower.equals("senior") ||
               lower.equals("lead") ||
               lower.equals("remote") ||
               lower.equals("hybrid");
    }
}

