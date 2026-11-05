package com.hyrrapp.search.context;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageParser;
import com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto;
import com.hyrrapp.search.naturallanguage.ExperienceConditionDto;
import com.hyrrapp.search.naturallanguage.ExperienceOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Deterministic Query Merging and Conflict Resolution Engine (Module 64).
 * <p>
 * Combines incoming refinement instructions with previous active context into a coherent,
 * validated structured state, and compiles the result into canonical Module 61 Boolean AST expressions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeterministicSearchContextMergeEngine {

    private final DeterministicNaturalLanguageParser nlpParser;
    private final BooleanSearchService booleanSearchService;

    /**
     * Merges an incoming query and classification into the active context.
     */
    public ContextualPreviewDto mergeContext(
            SearchContextStateDto activeContext,
            ContextualRefinementClassifier.ClassificationResult classification,
            String rawQuery,
            SearchEntityType requestedDomain,
            String userRole
    ) {
        // If classification flagged an unresolved ambiguity, return clarification immediately
        if (classification.requiresClarification()) {
            return ContextualPreviewDto.builder()
                    .sessionId(activeContext != null ? activeContext.getSessionId() : UUID.randomUUID().toString())
                    .contextVersion(activeContext != null ? activeContext.getContextVersion() : 1)
                    .domain(activeContext != null ? activeContext.getDomain() : requestedDomain)
                    .detectedOperation(classification.operation())
                    .refinement(true)
                    .requiresClarification(true)
                    .clarificationPrompt(classification.clarificationPrompt())
                    .conflictType(classification.conflictType())
                    .updatedContext(activeContext)
                    .build();
        }

        // Handle RESET
        if (classification.operation() == ContextRefinementOperation.RESET) {
            SearchContextStateDto resetState = SearchContextStateDto.builder()
                    .sessionId(activeContext != null ? activeContext.getSessionId() : UUID.randomUUID().toString())
                    .contextVersion(activeContext != null ? activeContext.getContextVersion() + 1 : 1)
                    .domain(requestedDomain != null ? requestedDomain : SearchEntityType.JOB)
                    .lastOperation(ContextRefinementOperation.RESET)
                    .rawQuery("")
                    .compiledBooleanQuery("")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusHours(2))
                    .build();

            return ContextualPreviewDto.builder()
                    .sessionId(resetState.getSessionId())
                    .contextVersion(resetState.getContextVersion())
                    .domain(resetState.getDomain())
                    .detectedOperation(ContextRefinementOperation.RESET)
                    .refinement(true)
                    .requiresClarification(false)
                    .humanReadableSummary("Search context reset to initial state.")
                    .updatedContext(resetState)
                    .build();
        }

        // Prepare working copy of context
        SearchContextStateDto working;
        boolean isNew = (activeContext == null || classification.operation() == ContextRefinementOperation.INITIAL_SEARCH);

        if (isNew) {
            working = SearchContextStateDto.builder()
                    .sessionId(activeContext != null ? activeContext.getSessionId() : UUID.randomUUID().toString())
                    .contextVersion(1)
                    .domain(requestedDomain != null ? requestedDomain : SearchEntityType.JOB)
                    .createdAt(LocalDateTime.now())
                    .build();
        } else {
            working = copyContext(activeContext);
            working.setContextVersion(working.getContextVersion() + 1);
        }

        List<String> retainedConditions = new ArrayList<>();
        List<String> addedConditions = new ArrayList<>();
        List<String> removedConditions = new ArrayList<>();
        List<String> modifiedConditions = new ArrayList<>();

        // Record initial retained state
        if (!isNew) {
            recordRetainedConditions(activeContext, retainedConditions);
        }

        // Execute specific refinement operations
        switch (classification.operation()) {
            case INITIAL_SEARCH -> {
                applyInitialSearch(working, rawQuery, requestedDomain, addedConditions);
            }
            case ADD -> {
                applyAddOperation(working, classification.extractedArgument(), rawQuery, addedConditions);
            }
            case EXCLUDE -> {
                applyExcludeOperation(working, classification.extractedArgument(), addedConditions, removedConditions);
            }
            case REPLACE -> {
                applyReplaceOperation(working, classification.extractedArgument(), classification.secondaryArgument(), modifiedConditions);
            }
            case NARROW -> {
                applyNarrowOperation(working, classification.extractedArgument(), rawQuery, addedConditions, modifiedConditions);
            }
            case BROADEN -> {
                applyBroadenOperation(working, classification.extractedArgument(), addedConditions);
            }
            case CLEAR_FILTER -> {
                applyClearFilterOperation(working, classification.extractedArgument(), removedConditions);
            }
            case REMOVE -> {
                applyRemoveOperation(working, classification.extractedArgument(), removedConditions);
            }
            default -> {
                applyInitialSearch(working, rawQuery, requestedDomain, addedConditions);
            }
        }

        // Clean up retained conditions list to remove anything that was removed or modified
        retainedConditions.removeIf(r -> {
            for (String rem : removedConditions) {
                if (r.toLowerCase().contains(rem.toLowerCase())) return true;
            }
            for (String mod : modifiedConditions) {
                String prefix = mod.split(":")[0];
                if (r.startsWith(prefix)) return true;
            }
            return false;
        });

        // Compile working state to Module 61 Boolean Query
        String compiledBoolean = compileToBooleanQuery(working);
        working.setCompiledBooleanQuery(compiledBoolean);
        working.setRawQuery(rawQuery);
        working.setLastOperation(classification.operation());
        working.setUpdatedAt(LocalDateTime.now());
        working.setExpiresAt(LocalDateTime.now().plusHours(2));

        // Format Human Readable Summary
        String humanSummary = formatHumanReadableSummary(working, classification.operation(), addedConditions, removedConditions, modifiedConditions);

        return ContextualPreviewDto.builder()
                .sessionId(working.getSessionId())
                .contextVersion(working.getContextVersion())
                .domain(working.getDomain())
                .detectedOperation(classification.operation())
                .refinement(!isNew)
                .requiresClarification(false)
                .retainedConditions(retainedConditions)
                .addedConditions(addedConditions)
                .removedConditions(removedConditions)
                .modifiedConditions(modifiedConditions)
                .compiledBooleanQuery(compiledBoolean)
                .humanReadableSummary(humanSummary)
                .updatedContext(working)
                .build();
    }

    private void applyInitialSearch(SearchContextStateDto ctx, String query, SearchEntityType requestedDomain, List<String> added) {
        DeterministicQueryInterpretationDto parsed = nlpParser.parse(query);

        if (requestedDomain != null) {
            ctx.setDomain(requestedDomain);
        } else if (parsed.getSearchDomain() != null) {
            ctx.setDomain(parsed.getSearchDomain());
        }

        if (parsed.getExtractedSkills() != null && !parsed.getExtractedSkills().isEmpty()) {
            ctx.getSkills().addAll(parsed.getExtractedSkills());
            added.add("Skills: " + String.join(", ", parsed.getExtractedSkills()));
        } else if (query != null && !query.isBlank() && !parsed.isRequiresClarification()) {
            // Fallback for simple keyword tokens
            String[] tokens = query.split("\\s+");
            for (String tok : tokens) {
                String cleaned = tok.replaceAll("[^a-zA-Z0-9#+]", "");
                if (cleaned.length() > 1 && !isStopWord(cleaned)) {
                    ctx.getSkills().add(cleaned);
                    added.add("Term: " + cleaned);
                }
            }
        }

        if (parsed.getExtractedLocations() != null && !parsed.getExtractedLocations().isEmpty()) {
            ctx.getLocations().addAll(parsed.getExtractedLocations());
            added.add("Location: " + String.join(", ", parsed.getExtractedLocations()));
        }

        if (parsed.getExtractedExperience() != null) {
            ctx.setExperience(parsed.getExtractedExperience());
            added.add("Experience: " + formatExperience(parsed.getExtractedExperience()));
        }

        if (parsed.getExtractedWorkMode() != null) {
            ctx.setWorkMode(parsed.getExtractedWorkMode());
            added.add("Work Mode: " + parsed.getExtractedWorkMode());
        }

        if (parsed.getExtractedSeniority() != null) {
            String sen = parsed.getExtractedSeniority().toUpperCase(Locale.ROOT);
            ctx.setSeniority(sen);
            added.add("Seniority: " + sen);
        }
    }

    private void applyAddOperation(SearchContextStateDto ctx, String argument, String rawQuery, List<String> added) {
        String textToParse = (argument != null && !argument.isBlank()) ? argument : rawQuery;
        DeterministicQueryInterpretationDto parsed = nlpParser.parse(textToParse);

        if (parsed.getExtractedSkills() != null && !parsed.getExtractedSkills().isEmpty()) {
            List<String> deduplicated = deduplicateSubSkills(parsed.getExtractedSkills());
            for (String s : deduplicated) {
                if (!containsIgnoreCase(ctx.getSkills(), s)) {
                    ctx.getSkills().add(s);
                    ctx.getExcludedSkills().removeIf(ex -> ex.equalsIgnoreCase(s));
                    added.add("Skill: " + s);
                }
            }
        } else if (argument != null && !argument.isBlank()) {
            String cleaned = argument.replaceAll("(?i)\\b(with|and|experience|developers?|engineers?)\\b", "").trim();
            if (!cleaned.isEmpty() && !containsIgnoreCase(ctx.getSkills(), cleaned)) {
                ctx.getSkills().add(cleaned);
                ctx.getExcludedSkills().removeIf(ex -> ex.equalsIgnoreCase(cleaned));
                added.add("Skill: " + cleaned);
            }
        }

        if (parsed.getExtractedLocations() != null && !parsed.getExtractedLocations().isEmpty()) {
            for (String loc : parsed.getExtractedLocations()) {
                if (!containsIgnoreCase(ctx.getLocations(), loc)) {
                    ctx.getLocations().add(loc);
                    added.add("Location: " + loc);
                }
            }
        }

        if (parsed.getExtractedExperience() != null) {
            ctx.setExperience(parsed.getExtractedExperience());
            added.add("Experience: " + formatExperience(parsed.getExtractedExperience()));
        }

        if (parsed.getExtractedWorkMode() != null) {
            ctx.setWorkMode(parsed.getExtractedWorkMode());
            added.add("Work Mode: " + parsed.getExtractedWorkMode());
        }

        if (parsed.getExtractedSeniority() != null) {
            String sen = parsed.getExtractedSeniority().toUpperCase(Locale.ROOT);
            ctx.setSeniority(sen);
            added.add("Seniority: " + sen);
        }
    }

    private void applyExcludeOperation(SearchContextStateDto ctx, String target, List<String> added, List<String> removed) {
        if (target == null || target.isBlank()) return;
        String cleaned = target.trim();

        // Check if excluded target was in active skills
        boolean wasInSkills = ctx.getSkills().removeIf(s -> s.equalsIgnoreCase(cleaned));
        if (wasInSkills) {
            removed.add("Skill: " + cleaned);
        }

        if (!containsIgnoreCase(ctx.getExcludedSkills(), cleaned)) {
            ctx.getExcludedSkills().add(cleaned);
            added.add("Excluded Skill (NOT): " + cleaned);
        }
    }

    private void applyReplaceOperation(SearchContextStateDto ctx, String from, String to, List<String> modified) {
        if ("location".equalsIgnoreCase(from) && to != null) {
            String oldLoc = ctx.getLocations().isEmpty() ? "Any" : String.join(", ", ctx.getLocations());
            ctx.getLocations().clear();
            ctx.getLocations().add(to);
            modified.add("Location: " + oldLoc + " -> " + to);
            return;
        }

        if (from != null && to != null) {
            boolean removed = ctx.getSkills().removeIf(s -> s.equalsIgnoreCase(from));
            if (removed || !containsIgnoreCase(ctx.getSkills(), to)) {
                ctx.getSkills().add(to);
                modified.add("Skill: " + from + " -> " + to);
            }
        }
    }

    private void applyNarrowOperation(SearchContextStateDto ctx, String argument, String rawQuery, List<String> added, List<String> modified) {
        String textToParse = (argument != null && !argument.isBlank()) ? argument : rawQuery;
        DeterministicQueryInterpretationDto parsed = nlpParser.parse(textToParse);

        if (parsed.getExtractedExperience() != null) {
            ctx.setExperience(parsed.getExtractedExperience());
            modified.add("Experience: " + formatExperience(parsed.getExtractedExperience()));
        }
        if (parsed.getExtractedSeniority() != null) {
            String sen = parsed.getExtractedSeniority().toUpperCase(Locale.ROOT);
            ctx.setSeniority(sen);
            added.add("Seniority: " + sen);
        }
        if (parsed.getExtractedSkills() != null) {
            for (String s : parsed.getExtractedSkills()) {
                if (!containsIgnoreCase(ctx.getSkills(), s)) {
                    ctx.getSkills().add(s);
                    added.add("Skill: " + s);
                }
            }
        }
    }

    private void applyBroadenOperation(SearchContextStateDto ctx, String argument, List<String> added) {
        if (argument == null) return;
        DeterministicQueryInterpretationDto parsed = nlpParser.parse(argument);
        if (parsed.getExtractedSkills() != null) {
            for (String s : parsed.getExtractedSkills()) {
                if (!containsIgnoreCase(ctx.getSkills(), s)) {
                    ctx.getSkills().add(s);
                    added.add("Alternative Skill: " + s);
                }
            }
        }
    }

    private void applyClearFilterOperation(SearchContextStateDto ctx, String filterName, List<String> removed) {
        if (filterName == null) return;
        String lower = filterName.toLowerCase();
        if (lower.contains("location")) {
            ctx.getLocations().clear();
            removed.add("Location filter removed");
        } else if (lower.contains("experience")) {
            ctx.setExperience(null);
            removed.add("Experience filter removed");
        } else if (lower.contains("work") || lower.contains("mode")) {
            ctx.setWorkMode(null);
            removed.add("Work mode filter removed");
        }
    }

    private void applyRemoveOperation(SearchContextStateDto ctx, String target, List<String> removed) {
        if (target == null) return;
        boolean removedSkill = ctx.getSkills().removeIf(s -> s.equalsIgnoreCase(target));
        if (removedSkill) {
            removed.add("Skill: " + target);
        }
        boolean removedLoc = ctx.getLocations().removeIf(l -> l.equalsIgnoreCase(target));
        if (removedLoc) {
            removed.add("Location: " + target);
        }
    }

    private void recordRetainedConditions(SearchContextStateDto ctx, List<String> retained) {
        for (String s : ctx.getSkills()) {
            retained.add("Skill: " + s);
        }
        for (String l : ctx.getLocations()) {
            retained.add("Location: " + l);
        }
        if (ctx.getExperience() != null) {
            retained.add("Experience: " + formatExperience(ctx.getExperience()));
        }
        if (ctx.getWorkMode() != null) {
            retained.add("Work Mode: " + ctx.getWorkMode());
        }
        if (ctx.getSeniority() != null) {
            retained.add("Seniority: " + ctx.getSeniority());
        }
        for (String ex : ctx.getExcludedSkills()) {
            retained.add("Excluded: " + ex);
        }
    }

    /**
     * Compiles structured context state into a canonical Module 61 Boolean expression.
     */
    public String compileToBooleanQuery(SearchContextStateDto ctx) {
        List<String> clauses = new ArrayList<>();

        // 1. Positive skills (joined with AND)
        if (!ctx.getSkills().isEmpty()) {
            List<String> skillClauses = new ArrayList<>();
            for (String s : ctx.getSkills()) {
                skillClauses.add("skills:\"" + s + "\"");
            }
            if (skillClauses.size() == 1) {
                clauses.add(skillClauses.get(0));
            } else {
                clauses.add("(" + String.join(" AND ", skillClauses) + ")");
            }
        }

        // 2. Locations
        if (!ctx.getLocations().isEmpty()) {
            List<String> locClauses = new ArrayList<>();
            for (String l : ctx.getLocations()) {
                locClauses.add("location:\"" + l + "\"");
            }
            if (locClauses.size() == 1) {
                clauses.add(locClauses.get(0));
            } else {
                clauses.add("(" + String.join(" OR ", locClauses) + ")");
            }
        }

        // 3. Experience
        if (ctx.getExperience() != null) {
            ExperienceConditionDto exp = ctx.getExperience();
            if (exp.getOperator() == ExperienceOperator.EXACT) {
                clauses.add("experience:" + exp.getMinYears());
            } else if (exp.getOperator() == ExperienceOperator.GREATER_THAN_OR_EQUAL) {
                clauses.add("experience:>=" + exp.getMinYears());
            } else if (exp.getOperator() == ExperienceOperator.GREATER_THAN) {
                clauses.add("experience:>" + exp.getMinYears());
            } else if (exp.getOperator() == ExperienceOperator.LESS_THAN) {
                clauses.add("experience:<" + exp.getMinYears());
            } else if (exp.getOperator() == ExperienceOperator.BETWEEN && exp.getMaxYears() != null) {
                clauses.add("experience:[" + exp.getMinYears() + " TO " + exp.getMaxYears() + "]");
            }
        }

        // 4. Work Mode
        if (ctx.getWorkMode() != null && !ctx.getWorkMode().isBlank()) {
            clauses.add("workMode:\"" + ctx.getWorkMode() + "\"");
        }

        // 5. Seniority
        if (ctx.getSeniority() != null && !ctx.getSeniority().isBlank()) {
            clauses.add("title:\"" + ctx.getSeniority() + "*\"");
        }

        // 6. Excluded Skills (NOT)
        if (!ctx.getExcludedSkills().isEmpty()) {
            for (String ex : ctx.getExcludedSkills()) {
                clauses.add("NOT skills:\"" + ex + "\"");
            }
        }

        if (clauses.isEmpty()) {
            return "*";
        }
        return String.join(" AND ", clauses);
    }

    private String formatHumanReadableSummary(
            SearchContextStateDto ctx,
            ContextRefinementOperation op,
            List<String> added,
            List<String> removed,
            List<String> modified
    ) {
        StringBuilder sb = new StringBuilder();
        if (op == ContextRefinementOperation.INITIAL_SEARCH) {
            sb.append("Initial Search (").append(ctx.getDomain()).append("): ");
        } else {
            sb.append("Refined Search [").append(op.name()).append("] (").append(ctx.getDomain()).append("): ");
        }

        List<String> parts = new ArrayList<>();
        if (!ctx.getSkills().isEmpty()) {
            parts.add("Skills: " + String.join(", ", ctx.getSkills()));
        }
        if (!ctx.getLocations().isEmpty()) {
            parts.add("Location: " + String.join(", ", ctx.getLocations()));
        }
        if (ctx.getExperience() != null) {
            parts.add("Experience: " + formatExperience(ctx.getExperience()));
        }
        if (ctx.getWorkMode() != null) {
            parts.add("Work Mode: " + ctx.getWorkMode());
        }
        if (ctx.getSeniority() != null) {
            parts.add("Seniority: " + ctx.getSeniority());
        }
        if (!ctx.getExcludedSkills().isEmpty()) {
            parts.add("Excluded: " + String.join(", ", ctx.getExcludedSkills()));
        }

        sb.append(String.join(" | ", parts));
        return sb.toString();
    }

    private String formatExperience(ExperienceConditionDto exp) {
        if (exp == null) return "";
        if (exp.getOperator() == ExperienceOperator.EXACT) {
            return exp.getMinYears() + " years";
        } else if (exp.getOperator() == ExperienceOperator.GREATER_THAN_OR_EQUAL) {
            return "At least " + exp.getMinYears() + " years";
        } else if (exp.getOperator() == ExperienceOperator.GREATER_THAN) {
            return "More than " + exp.getMinYears() + " years";
        } else if (exp.getOperator() == ExperienceOperator.LESS_THAN) {
            return "Less than " + exp.getMinYears() + " years";
        } else if (exp.getOperator() == ExperienceOperator.BETWEEN) {
            return "Between " + exp.getMinYears() + " and " + exp.getMaxYears() + " years";
        }
        return exp.getMinYears() + "+ years";
    }

    private boolean containsIgnoreCase(List<String> list, String value) {
        if (list == null || value == null) return false;
        return list.stream().anyMatch(v -> v.equalsIgnoreCase(value));
    }

    private boolean isStopWord(String word) {
        Set<String> stops = Set.of("the", "a", "an", "and", "or", "in", "with", "for", "at", "to", "by", "from", "on", "developer", "engineers", "roles", "jobs", "candidates");
        return stops.contains(word.toLowerCase());
    }

    private List<String> deduplicateSubSkills(List<String> skills) {
        if (skills == null || skills.size() <= 1) return skills != null ? skills : Collections.emptyList();
        List<String> result = new ArrayList<>();
        for (String s : skills) {
            boolean isSub = false;
            for (String other : skills) {
                if (!s.equalsIgnoreCase(other) && other.toLowerCase().contains(s.toLowerCase())) {
                    isSub = true;
                    break;
                }
            }
            if (!isSub) {
                result.add(s);
            }
        }
        return result;
    }

    private SearchContextStateDto copyContext(SearchContextStateDto orig) {
        return SearchContextStateDto.builder()
                .sessionId(orig.getSessionId())
                .contextVersion(orig.getContextVersion())
                .domain(orig.getDomain())
                .skills(new ArrayList<>(orig.getSkills()))
                .jobTitles(new ArrayList<>(orig.getJobTitles()))
                .locations(new ArrayList<>(orig.getLocations()))
                .excludedSkills(new ArrayList<>(orig.getExcludedSkills()))
                .excludedLocations(new ArrayList<>(orig.getExcludedLocations()))
                .experience(orig.getExperience())
                .workMode(orig.getWorkMode())
                .employmentType(orig.getEmploymentType())
                .company(orig.getCompany())
                .seniority(orig.getSeniority())
                .rawQuery(orig.getRawQuery())
                .compiledBooleanQuery(orig.getCompiledBooleanQuery())
                .lastOperation(orig.getLastOperation())
                .activeFilters(new HashMap<>(orig.getActiveFilters()))
                .userPreferences(new HashMap<>(orig.getUserPreferences()))
                .createdAt(orig.getCreatedAt())
                .updatedAt(orig.getUpdatedAt())
                .expiresAt(orig.getExpiresAt())
                .build();
    }
}
