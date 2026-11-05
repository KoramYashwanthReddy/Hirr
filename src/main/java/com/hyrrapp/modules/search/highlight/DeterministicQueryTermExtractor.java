package com.hyrrapp.modules.search.highlight;

import com.hyrrapp.modules.search.suggestion.CanonicalJobTitleDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalLocationDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic Query Term and Phrase Extractor (HUSP Module 77 & Module 61).
 * Extracts positive terms, exact phrases, and field-scoped queries while filtering out NOT exclusions.
 */
@Component
@RequiredArgsConstructor
public class DeterministicQueryTermExtractor {

    private final CanonicalSkillDictionary skillDictionary;
    private final CanonicalJobTitleDictionary jobTitleDictionary;
    private final CanonicalLocationDictionary locationDictionary;

    private static final Pattern PHRASE_PATTERN = Pattern.compile("\"([^\"]+)\"");
    private static final Pattern FIELD_QUERY_PATTERN = Pattern.compile("(?i)\\b(\\w+):\"?([^\"]+?)\"?(?:\\s+|$)");
    private static final Pattern NOT_PATTERN = Pattern.compile("(?i)(?:\\bNOT\\b|\\s-\\s*)\\s*\"?([a-zA-Z0-9_#+.-]+)\"?");

    private static final Set<String> STOP_WORDS = Set.of(
            "and", "or", "not", "the", "a", "an", "in", "on", "with", "for", "at", "by", "from", "to", "of", "is", "are"
    );

    public record ExtractedQueryTerms(
            List<String> positiveTerms,
            List<String> exactPhrases,
            List<String> excludedTerms,
            List<String> matchedSkills,
            List<String> matchedTitles,
            List<String> matchedLocations,
            Map<String, List<String>> fieldScopedTerms
    ) {}

    public ExtractedQueryTerms extract(String query) {
        if (query == null || query.trim().isEmpty()) {
            return new ExtractedQueryTerms(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        }

        String raw = query.trim();
        Set<String> excludedTerms = new LinkedHashSet<>();
        Set<String> exactPhrases = new LinkedHashSet<>();
        Set<String> positiveTerms = new LinkedHashSet<>();
        Map<String, List<String>> fieldScoped = new LinkedHashMap<>();

        // 1. Extract Excluded Terms (NOT operator / minus prefix)
        Matcher notMatcher = NOT_PATTERN.matcher(raw);
        while (notMatcher.find()) {
            String excluded = notMatcher.group(1).trim().toLowerCase(Locale.ROOT);
            if (!excluded.isEmpty() && !STOP_WORDS.contains(excluded)) {
                excludedTerms.add(excluded);
            }
        }

        // 2. Extract Field-Scoped Queries (e.g. title:"Java Developer" or skill:React)
        Matcher fieldMatcher = FIELD_QUERY_PATTERN.matcher(raw);
        while (fieldMatcher.find()) {
            String field = fieldMatcher.group(1).trim().toLowerCase(Locale.ROOT);
            String val = fieldMatcher.group(2).trim();
            if (!val.isEmpty()) {
                fieldScoped.computeIfAbsent(field, k -> new ArrayList<>()).add(val);
                if (val.contains(" ")) {
                    exactPhrases.add(val);
                } else {
                    positiveTerms.add(val);
                }
            }
        }

        // 3. Extract Quoted Exact Phrases
        Matcher phraseMatcher = PHRASE_PATTERN.matcher(raw);
        while (phraseMatcher.find()) {
            String phrase = phraseMatcher.group(1).trim();
            if (!phrase.isEmpty() && !excludedTerms.contains(phrase.toLowerCase(Locale.ROOT))) {
                exactPhrases.add(phrase);
            }
        }

        // 4. Tokenize remaining words, removing operators and excluded terms
        String stripped = raw.replaceAll("(?i)\\bNOT\\s+\"[^\"]+\"", " ")
                .replaceAll("(?i)\\bNOT\\s+\\S+", " ")
                .replaceAll("\"[^\"]+\"", " ");

        String[] tokens = stripped.split("[\\s,;()]+");
        for (String token : tokens) {
            String clean = token.replaceAll("[^a-zA-Z0-9#+.-]", "").trim();
            String lower = clean.toLowerCase(Locale.ROOT);
            if (clean.length() >= 2 && !STOP_WORDS.contains(lower) && !excludedTerms.contains(lower)) {
                positiveTerms.add(clean);
            }
        }

        // 5. Match against Canonical Taxonomies
        List<String> matchedSkills = new ArrayList<>();
        List<String> matchedTitles = new ArrayList<>();
        List<String> matchedLocations = new ArrayList<>();

        for (var skill : skillDictionary.getAllSkills()) {
            String sLower = skill.name().toLowerCase(Locale.ROOT);
            if (containsTermOrPhrase(raw, sLower) && !excludedTerms.contains(sLower)) {
                matchedSkills.add(skill.name());
                positiveTerms.add(skill.name());
            }
        }

        for (var title : jobTitleDictionary.getAllTitles()) {
            String tLower = title.title().toLowerCase(Locale.ROOT);
            if (containsTermOrPhrase(raw, tLower) && !excludedTerms.contains(tLower)) {
                matchedTitles.add(title.title());
                exactPhrases.add(title.title());
            }
        }

        for (var loc : locationDictionary.getAllLocations()) {
            String lLower = loc.city().toLowerCase(Locale.ROOT);
            if (containsTermOrPhrase(raw, lLower) && !excludedTerms.contains(lLower)) {
                matchedLocations.add(loc.city());
                positiveTerms.add(loc.city());
            }
        }

        // Ensure no excluded terms are present in positive terms or phrases
        for (String exc : excludedTerms) {
            positiveTerms.removeIf(t -> t.equalsIgnoreCase(exc));
            exactPhrases.removeIf(p -> p.equalsIgnoreCase(exc));
            matchedSkills.removeIf(s -> s.equalsIgnoreCase(exc));
            matchedTitles.removeIf(t -> t.equalsIgnoreCase(exc));
            matchedLocations.removeIf(l -> l.equalsIgnoreCase(exc));
        }

        return new ExtractedQueryTerms(
                new ArrayList<>(positiveTerms),
                new ArrayList<>(exactPhrases),
                new ArrayList<>(excludedTerms),
                matchedSkills,
                matchedTitles,
                matchedLocations,
                fieldScoped
        );
    }

    private boolean containsTermOrPhrase(String raw, String term) {
        String lowerRaw = raw.toLowerCase(Locale.ROOT);
        return Pattern.compile("(?i)\\b" + Pattern.quote(term) + "\\b").matcher(lowerRaw).find();
    }
}

