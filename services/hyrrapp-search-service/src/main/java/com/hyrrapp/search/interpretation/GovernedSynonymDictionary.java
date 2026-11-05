package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Governed, validated synonym dictionary for HUSP search query interpretation (Module 21).
 *
 * <p>Enforces strict startup/load validation, normalizes all canonical and alternative terms
 * through {@link SearchQueryNormalizer}, scopes rules by {@link SearchEntityType}, and performs
 * single-pass non-recursive expansion with bounded output counts.
 */
@Component
public class GovernedSynonymDictionary {

    private static final Pattern SAFE_RULE_ID_PATTERN = Pattern.compile("^[A-Z0-9_-]{3,40}$");
    private static final Set<String> SUPPORTED_LOCALES = Set.of("en");
    private static final Set<String> PROHIBITED_DSL_MARKERS = Set.of(
            "{", "}", "_index", "_script", "_source", "_routing", "match_all", "query_string", "function_score"
    );

    private final SearchQueryNormalizer normalizer;
    private volatile Map<String, SynonymRule> rulesById = Collections.emptyMap();

    public GovernedSynonymDictionary() {
        this(new DefaultSearchQueryNormalizer());
    }

    @Autowired
    public GovernedSynonymDictionary(SearchQueryNormalizer normalizer) {
        this.normalizer = Objects.requireNonNull(normalizer, "SearchQueryNormalizer must not be null");
        loadRules(defaultGovernedRules());
    }

    /**
     * Atomically validates and loads a collection of synonym rules.
     * Rejects the entire configuration if any rule is invalid, preventing partial/corrupted state.
     */
    public synchronized void loadRules(Collection<SynonymRule> candidateRules) {
        if (candidateRules == null) {
            throw new IllegalArgumentException("Synonym rules collection must not be null");
        }

        Map<String, SynonymRule> validatedMap = new LinkedHashMap<>();

        for (SynonymRule rawRule : candidateRules) {
            if (rawRule == null) {
                throw new IllegalArgumentException("SynonymRule entry must not be null");
            }

            String ruleId = rawRule.getRuleId() != null ? rawRule.getRuleId().trim() : "";
            if (!SAFE_RULE_ID_PATTERN.matcher(ruleId).matches()) {
                throw new IllegalArgumentException("Invalid synonym ruleId: '" + rawRule.getRuleId() + "'");
            }
            if (validatedMap.containsKey(ruleId)) {
                throw new IllegalArgumentException("Duplicate synonym ruleId detected: '" + ruleId + "'");
            }

            String locale = rawRule.getLocale() != null ? rawRule.getLocale().trim().toLowerCase(Locale.ROOT) : "en";
            if (!SUPPORTED_LOCALES.contains(locale)) {
                throw new IllegalArgumentException("Unsupported locale '" + locale + "' in synonym rule " + ruleId);
            }

            if (rawRule.getVersion() < 1) {
                throw new IllegalArgumentException("Invalid version in synonym rule " + ruleId);
            }

            SynonymDirection direction = rawRule.getDirection() != null
                    ? rawRule.getDirection()
                    : SynonymDirection.BIDIRECTIONAL;

            String normalizedCanonical = validateAndNormalizeTerm(ruleId, rawRule.getCanonicalTerm());

            if (rawRule.getAlternatives() == null || rawRule.getAlternatives().isEmpty()) {
                throw new IllegalArgumentException("Synonym rule " + ruleId + " must define at least one alternative");
            }
            if (rawRule.getAlternatives().size() > 8) {
                throw new IllegalArgumentException("Synonym rule " + ruleId + " exceeds maximum alternatives per rule (8)");
            }

            Set<String> deduplicatedAlternatives = new LinkedHashSet<>();
            for (String rawAlt : rawRule.getAlternatives()) {
                String normAlt = validateAndNormalizeTerm(ruleId, rawAlt);
                if (normAlt.equals(normalizedCanonical)) {
                    throw new IllegalArgumentException("Self-referential synonym alternative '" + normAlt + "' in rule " + ruleId);
                }
                deduplicatedAlternatives.add(normAlt);
            }

            Set<SearchEntityType> applicableTypes = (rawRule.getApplicableEntityTypes() != null)
                    ? Set.copyOf(rawRule.getApplicableEntityTypes())
                    : Set.of();

            SynonymRule validatedRule = SynonymRule.builder()
                    .ruleId(ruleId)
                    .canonicalTerm(normalizedCanonical)
                    .alternatives(List.copyOf(deduplicatedAlternatives))
                    .direction(direction)
                    .applicableEntityTypes(applicableTypes)
                    .locale(locale)
                    .enabled(rawRule.isEnabled())
                    .version(rawRule.getVersion())
                    .build();

            validatedMap.put(ruleId, validatedRule);
        }

        this.rulesById = Collections.unmodifiableMap(validatedMap);
    }

    public Collection<SynonymRule> getAllRules() {
        return rulesById.values();
    }

    public record SynonymExpansionResult(List<String> alternatives, List<String> appliedRuleIds) {}

    /**
     * Performs a deterministic, single-pass (non-recursive) synonym expansion over the given
     * {@link NormalizedSearchQuery} for the target entity types.
     */
    public SynonymExpansionResult expand(
            NormalizedSearchQuery normalizedQuery,
            Collection<SearchEntityType> requestedEntities,
            int maxAlternatives) {

        if (normalizedQuery == null || !normalizedQuery.isValidSearchable() || maxAlternatives <= 0) {
            return new SynonymExpansionResult(List.of(), List.of());
        }

        String originalMatchingQuery = normalizedQuery.getNormalizedMatchingQuery();
        Set<String> generatedAlternatives = new LinkedHashSet<>();
        Set<String> appliedRuleIds = new LinkedHashSet<>();

        for (SynonymRule rule : rulesById.values()) {
            if (!isRuleApplicable(rule, requestedEntities)) {
                continue;
            }

            // Single-pass check against originalMatchingQuery only (never against already generated alternatives)
            List<String> ruleExpansions = matchAndExpandSingleRule(originalMatchingQuery, rule);
            for (String expanded : ruleExpansions) {
                if (!expanded.equals(originalMatchingQuery)) {
                    generatedAlternatives.add(expanded);
                    appliedRuleIds.add(rule.getRuleId());
                    if (generatedAlternatives.size() >= maxAlternatives) {
                        return new SynonymExpansionResult(
                                List.copyOf(generatedAlternatives),
                                List.copyOf(appliedRuleIds)
                        );
                    }
                }
            }
        }

        return new SynonymExpansionResult(
                List.copyOf(generatedAlternatives),
                List.copyOf(appliedRuleIds)
        );
    }

    private boolean isRuleApplicable(SynonymRule rule, Collection<SearchEntityType> requestedEntities) {
        if (!rule.isEnabled()) {
            return false;
        }
        if (rule.getApplicableEntityTypes().isEmpty()) {
            return true;
        }
        if (requestedEntities == null || requestedEntities.isEmpty()) {
            return false;
        }
        for (SearchEntityType type : requestedEntities) {
            if (rule.appliesTo(type)) {
                return true;
            }
        }
        return false;
    }

    private List<String> matchAndExpandSingleRule(String query, SynonymRule rule) {
        List<String> results = new ArrayList<>();
        String canonical = rule.getCanonicalTerm();

        // 1. Check if canonical term appears as a whole phrase/token boundary in the original query
        if (containsWholeTerm(query, canonical)) {
            for (String alt : rule.getAlternatives()) {
                results.add(replaceWholeTerm(query, canonical, alt));
            }
            return results;
        }

        // 2. If BIDIRECTIONAL, check if any alternative appears as a whole phrase/token boundary
        if (rule.getDirection() == SynonymDirection.BIDIRECTIONAL) {
            for (String matchedAlt : rule.getAlternatives()) {
                if (containsWholeTerm(query, matchedAlt)) {
                    results.add(replaceWholeTerm(query, matchedAlt, canonical));
                    for (String siblingAlt : rule.getAlternatives()) {
                        if (!siblingAlt.equals(matchedAlt)) {
                            results.add(replaceWholeTerm(query, matchedAlt, siblingAlt));
                        }
                    }
                    break;
                }
            }
        }

        return results;
    }

    private boolean containsWholeTerm(String query, String term) {
        if (query.equals(term)) {
            return true;
        }
        int idx = query.indexOf(term);
        while (idx != -1) {
            boolean validStart = (idx == 0) || (query.charAt(idx - 1) == ' ');
            int endIdx = idx + term.length();
            boolean validEnd = (endIdx == query.length()) || (query.charAt(endIdx) == ' ');
            if (validStart && validEnd) {
                return true;
            }
            idx = query.indexOf(term, idx + 1);
        }
        return false;
    }

    private String replaceWholeTerm(String query, String sourceTerm, String targetTerm) {
        if (query.equals(sourceTerm)) {
            return targetTerm;
        }
        StringBuilder sb = new StringBuilder(query.length() + targetTerm.length());
        int start = 0;
        int idx = query.indexOf(sourceTerm);
        while (idx != -1) {
            boolean validStart = (idx == 0) || (query.charAt(idx - 1) == ' ');
            int endIdx = idx + sourceTerm.length();
            boolean validEnd = (endIdx == query.length()) || (query.charAt(endIdx) == ' ');
            if (validStart && validEnd) {
                sb.append(query, start, idx).append(targetTerm).append(query.substring(endIdx));
                return sb.toString();
            }
            idx = query.indexOf(sourceTerm, idx + 1);
        }
        return query;
    }

    private String validateAndNormalizeTerm(String ruleId, String rawTerm) {
        if (rawTerm == null || rawTerm.isBlank()) {
            throw new IllegalArgumentException("Blank term in synonym rule " + ruleId);
        }
        String lower = rawTerm.toLowerCase(Locale.ROOT);
        for (String marker : PROHIBITED_DSL_MARKERS) {
            if (lower.contains(marker)) {
                throw new IllegalArgumentException("Prohibited DSL marker in synonym rule " + ruleId);
            }
        }
        NormalizedSearchQuery norm = normalizer.normalize(rawTerm);
        if (!norm.isValidSearchable()) {
            throw new IllegalArgumentException("Unsearchable term in synonym rule " + ruleId);
        }
        return norm.getNormalizedMatchingQuery();
    }

    public static List<SynonymRule> defaultGovernedRules() {
        return List.of(
                SynonymRule.builder()
                        .ruleId("SYN-JOB-001")
                        .canonicalTerm("software engineer")
                        .alternatives(List.of("software developer"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-REC-002")
                        .canonicalTerm("recruiter")
                        .alternatives(List.of("talent acquisition"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE, SearchEntityType.COMPANY))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-DOC-003")
                        .canonicalTerm("resume")
                        .alternatives(List.of("cv", "curriculum vitae"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.DOCUMENT, SearchEntityType.CANDIDATE))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-TECH-004")
                        .canonicalTerm("full-stack")
                        .alternatives(List.of("full stack", "fullstack"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of())
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-TECH-005")
                        .canonicalTerm("backend")
                        .alternatives(List.of("back-end", "back end"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of())
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-TECH-006")
                        .canonicalTerm("frontend")
                        .alternatives(List.of("front-end", "front end"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of())
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-TECH-007")
                        .canonicalTerm("k8s")
                        .alternatives(List.of("kubernetes"))
                        .direction(SynonymDirection.DIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build(),
                SynonymRule.builder()
                        .ruleId("SYN-TECH-008")
                        .canonicalTerm("postgres")
                        .alternatives(List.of("postgresql"))
                        .direction(SynonymDirection.BIDIRECTIONAL)
                        .applicableEntityTypes(Set.of(SearchEntityType.JOB, SearchEntityType.CANDIDATE))
                        .locale("en")
                        .enabled(true)
                        .version(1)
                        .build()
        );
    }
}

