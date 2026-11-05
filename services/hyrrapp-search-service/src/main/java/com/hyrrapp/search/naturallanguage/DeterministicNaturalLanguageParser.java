package com.hyrrapp.search.naturallanguage;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic Natural-Language Search Query Parser (Module 62).
 * <p>
 * Converts conversational search sentences into structured, validated search criteria
 * and compiles them into Module 61 Boolean query expressions.
 * <p>
 * Strictly deterministic: ZERO AI, machine learning, or probabilistic models.
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class DeterministicNaturalLanguageParser {

    private final NaturalLanguageEntityDictionary dictionary;
    private final NaturalLanguageInterpretationProperties properties;

    public DeterministicNaturalLanguageParser() {
        this(new NaturalLanguageEntityDictionary(), new NaturalLanguageInterpretationProperties());
    }

    // Conversational & Intent Detection Patterns
    private static final Pattern CANDIDATE_INTENT_PATTERN = Pattern.compile(
            "\\b(candidate|candidates|developer|developers|engineer|engineers|programmer|programmers|profile|profiles|talent|recruiter|recruiters|who know|who have|looking for candidates|looking for developers)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern JOB_INTENT_PATTERN = Pattern.compile(
            "\\b(job|jobs|opening|openings|role|roles|position|positions|vacancy|vacancies|active jobs|hiring for)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern COMPANY_INTENT_PATTERN = Pattern.compile(
            "\\b(company|companies|employer|employers|organization|organizations|companies hiring)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DOCUMENT_INTENT_PATTERN = Pattern.compile(
            "\\b(document|documents|resume|resumes|cv|curriculum vitae|guideline|guidelines|template|templates)\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Experience Extraction Regex Patterns
    private static final Pattern EXP_BETWEEN_PATTERN = Pattern.compile(
            "\\b(?:between\\s+(\\d+)\\s*(?:and|to|-)\\s*(\\d+)|(\\d+)\\s*(?:to|-)\\s*(\\d+))\\s*years?(?:\\s+of)?(?:\\s+experience)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXP_AT_LEAST_PATTERN = Pattern.compile(
            "\\b(?:at least|minimum of|min|no less than)\\s+(\\d+)\\s*years?(?:\\s+of)?(?:\\s+experience)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXP_MORE_THAN_PATTERN = Pattern.compile(
            "\\b(?:more than|greater than|over|above|exceeding|>)\\s+(\\d+)\\s*years?(?:\\s+of)?(?:\\s+experience)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXP_LESS_THAN_PATTERN = Pattern.compile(
            "\\b(?:less than|fewer than|under|below|<)\\s+(\\d+)\\s*years?(?:\\s+of)?(?:\\s+experience)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EXP_STANDARD_PATTERN = Pattern.compile(
            "\\b(\\d+)\\+?\\s*years?(?:\\s+of)?(?:\\s+experience)?\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Exclusion / Negation Regex Patterns
    private static final Pattern EXCLUSION_CONNECTOR_PATTERN = Pattern.compile(
            "\\b(?:without|excluding|except|but without|but not|not having)\\s+([a-zA-Z0-9+#_.-]+)(?:\\s+(?:experience|skills?|knowledge))?\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Natural Language Trigger Indicators
    private static final Pattern NL_TRIGGER_PATTERN = Pattern.compile(
            "\\b(find|show me|looking for|who know|who have|with|without|excluding|having|in|at|between|years of experience|companies hiring|active jobs)\\b",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Determines whether a raw query string exhibits natural language sentence characteristics.
     */
    public boolean isNaturalLanguageSentence(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return false;
        }
        String trimmed = rawQuery.trim();
        String[] words = trimmed.split("\\s+");
        if (words.length < properties.getMinSentenceWordCount()) {
            return false;
        }
        return NL_TRIGGER_PATTERN.matcher(trimmed).find();
    }

    /**
     * Deterministically parses a natural language query into a structured interpretation.
     */
    public DeterministicQueryInterpretationDto parse(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new IllegalArgumentException("Cannot parse a null or blank natural language query");
        }

        String normalized = rawQuery.trim().replaceAll("\\s+", " ");
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1).trim();
        }

        List<String> rulesApplied = new ArrayList<>();

        // 1. Intent Detection and Search Domain Identification
        SearchEntityType domain = detectSearchDomain(normalized, rulesApplied);
        SearchIntentType intent = detectSearchIntent(domain, normalized, rulesApplied);

        // 2. Experience Extraction
        ExperienceConditionDto experience = extractExperience(normalized, rulesApplied);

        // 3. Location Extraction
        List<String> locations = extractLocations(normalized, rulesApplied);

        // 4. Work Mode Extraction
        String workMode = extractWorkMode(normalized, rulesApplied);

        // 5. Seniority Extraction
        String seniority = extractSeniority(normalized, rulesApplied);

        // 6. Education Extraction
        String education = extractEducation(normalized, rulesApplied);

        // 7. Exclusion / Negation Extraction
        List<String> excludedTerms = extractExclusions(normalized, rulesApplied);

        // 8. Skill and Job Title Extraction
        List<String> extractedSkills = new ArrayList<>();
        List<String> extractedTitles = new ArrayList<>();
        extractSkillsAndTitles(normalized, excludedTerms, extractedSkills, extractedTitles, rulesApplied);

        // 9. Boolean Expression Compilation (Module 61 AST Integration)
        String compiledBoolean = compileBooleanExpression(
                seniority, extractedTitles, extractedSkills, excludedTerms, normalized, rulesApplied
        );

        // 10. Ambiguity and Confidence Evaluation
        InterpretationConfidenceState confidence = evaluateConfidence(
                extractedSkills, extractedTitles, locations, experience, compiledBoolean, rulesApplied
        );

        boolean requiresClarification = (confidence == InterpretationConfidenceState.CLARIFICATION_REQUIRED
                || confidence == InterpretationConfidenceState.MULTIPLE_POSSIBLE_INTERPRETATIONS);

        String clarificationPrompt = null;
        if (requiresClarification) {
            clarificationPrompt = buildClarificationPrompt(domain, extractedSkills, extractedTitles);
        }

        // 11. User-Facing Interpretation Summary
        String explanation = buildUserExplanation(
                domain, extractedSkills, extractedTitles, locations, experience, workMode, seniority, excludedTerms
        );

        return DeterministicQueryInterpretationDto.builder()
                .originalQuery(rawQuery)
                .normalizedQuery(normalized)
                .searchDomain(domain)
                .searchIntent(intent)
                .confidenceState(confidence)
                .extractedSkills(Collections.unmodifiableList(extractedSkills))
                .extractedJobTitles(Collections.unmodifiableList(extractedTitles))
                .extractedLocations(Collections.unmodifiableList(locations))
                .extractedExperience(experience)
                .extractedWorkMode(workMode)
                .extractedSeniority(seniority)
                .extractedEducation(education)
                .compiledBooleanExpression(compiledBoolean)
                .userExplanationSummary(explanation)
                .requiresClarification(requiresClarification)
                .clarificationPrompt(clarificationPrompt)
                .diagnosticRulesApplied(Collections.unmodifiableList(rulesApplied))
                .build();
    }

    private SearchEntityType detectSearchDomain(String query, List<String> rulesApplied) {
        // Explicit domain markers checked in priority order
        if (COMPANY_INTENT_PATTERN.matcher(query).find()) {
            rulesApplied.add("DOMAIN_DETECT_COMPANY");
            return SearchEntityType.COMPANY;
        }
        if (DOCUMENT_INTENT_PATTERN.matcher(query).find()) {
            rulesApplied.add("DOMAIN_DETECT_DOCUMENT");
            return SearchEntityType.DOCUMENT;
        }
        if (JOB_INTENT_PATTERN.matcher(query).find()) {
            rulesApplied.add("DOMAIN_DETECT_JOB");
            return SearchEntityType.JOB;
        }
        if (CANDIDATE_INTENT_PATTERN.matcher(query).find()) {
            rulesApplied.add("DOMAIN_DETECT_CANDIDATE");
            return SearchEntityType.CANDIDATE;
        }

        // Default domain is CANDIDATE if skills/titles are predominant, or JOB if roles are queried
        rulesApplied.add("DOMAIN_DETECT_DEFAULT_CANDIDATE");
        return SearchEntityType.CANDIDATE;
    }

    private SearchIntentType detectSearchIntent(SearchEntityType domain, String query, List<String> rulesApplied) {
        rulesApplied.add("INTENT_DETECT_" + domain.name());
        return switch (domain) {
            case CANDIDATE -> SearchIntentType.CANDIDATE_DISCOVERY;
            case JOB -> SearchIntentType.JOB_DISCOVERY;
            case COMPANY -> SearchIntentType.COMPANY_DISCOVERY;
            case DOCUMENT, RECRUITMENT_CONTENT -> SearchIntentType.DOCUMENT_DISCOVERY;
        };
    }

    private ExperienceConditionDto extractExperience(String query, List<String> rulesApplied) {
        // 1. Between X and Y years
        Matcher mBet = EXP_BETWEEN_PATTERN.matcher(query);
        if (mBet.find()) {
            int min = Integer.parseInt(mBet.group(1) != null ? mBet.group(1) : mBet.group(3));
            int max = Integer.parseInt(mBet.group(2) != null ? mBet.group(2) : mBet.group(4));
            rulesApplied.add("EXP_EXTRACT_BETWEEN_" + min + "_" + max);
            return ExperienceConditionDto.builder()
                    .operator(ExperienceOperator.BETWEEN)
                    .minYears(min)
                    .maxYears(max)
                    .displayPhrase("Between " + min + " and " + max + " years")
                    .build();
        }

        // 2. At least X years
        Matcher mMin = EXP_AT_LEAST_PATTERN.matcher(query);
        if (mMin.find()) {
            int val = Integer.parseInt(mMin.group(1));
            rulesApplied.add("EXP_EXTRACT_AT_LEAST_" + val);
            return ExperienceConditionDto.builder()
                    .operator(ExperienceOperator.GREATER_THAN_OR_EQUAL)
                    .minYears(val)
                    .displayPhrase("At least " + val + " years")
                    .build();
        }

        // 3. More than X years
        Matcher mMore = EXP_MORE_THAN_PATTERN.matcher(query);
        if (mMore.find()) {
            int val = Integer.parseInt(mMore.group(1));
            rulesApplied.add("EXP_EXTRACT_MORE_THAN_" + val);
            return ExperienceConditionDto.builder()
                    .operator(ExperienceOperator.GREATER_THAN)
                    .minYears(val)
                    .displayPhrase("More than " + val + " years")
                    .build();
        }

        // 4. Less than X years
        Matcher mLess = EXP_LESS_THAN_PATTERN.matcher(query);
        if (mLess.find()) {
            int val = Integer.parseInt(mLess.group(1));
            rulesApplied.add("EXP_EXTRACT_LESS_THAN_" + val);
            return ExperienceConditionDto.builder()
                    .operator(ExperienceOperator.LESS_THAN)
                    .maxYears(val)
                    .displayPhrase("Less than " + val + " years")
                    .build();
        }

        // 5. Standard: X years of experience
        Matcher mStd = EXP_STANDARD_PATTERN.matcher(query);
        if (mStd.find()) {
            int val = Integer.parseInt(mStd.group(1));
            rulesApplied.add("EXP_EXTRACT_STANDARD_" + val);
            return ExperienceConditionDto.builder()
                    .operator(ExperienceOperator.GREATER_THAN_OR_EQUAL)
                    .minYears(val)
                    .displayPhrase("At least " + val + " years")
                    .build();
        }

        return null;
    }

    private List<String> extractLocations(String query, List<String> rulesApplied) {
        List<String> result = new ArrayList<>();
        String lower = query.toLowerCase(Locale.ROOT);

        for (String loc : dictionary.getCanonicalLocations()) {
            if (containsWordOrPhrase(lower, loc.toLowerCase(Locale.ROOT))) {
                result.add(loc);
                rulesApplied.add("LOCATION_MATCH_" + loc);
            }
        }

        for (Map.Entry<String, String> alias : dictionary.getLocationAliases().entrySet()) {
            if (containsWordOrPhrase(lower, alias.getKey().toLowerCase(Locale.ROOT))) {
                if (!result.contains(alias.getValue())) {
                    result.add(alias.getValue());
                    rulesApplied.add("LOCATION_ALIAS_MATCH_" + alias.getValue());
                }
            }
        }

        return result;
    }

    private String extractWorkMode(String query, List<String> rulesApplied) {
        String lower = query.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : dictionary.getWorkModeAliases().entrySet()) {
            if (containsWordOrPhrase(lower, entry.getKey())) {
                rulesApplied.add("WORKMODE_MATCH_" + entry.getValue());
                return entry.getValue();
            }
        }
        return null;
    }

    private String extractSeniority(String query, List<String> rulesApplied) {
        String lower = query.toLowerCase(Locale.ROOT);
        for (String sen : dictionary.getCanonicalSeniority()) {
            if (containsWordOrPhrase(lower, sen.toLowerCase(Locale.ROOT))) {
                rulesApplied.add("SENIORITY_MATCH_" + sen);
                return sen;
            }
        }
        return null;
    }

    private String extractEducation(String query, List<String> rulesApplied) {
        String lower = query.toLowerCase(Locale.ROOT);
        for (String edu : dictionary.getCanonicalEducation()) {
            if (containsWordOrPhrase(lower, edu.toLowerCase(Locale.ROOT))) {
                rulesApplied.add("EDUCATION_MATCH_" + edu);
                return edu;
            }
        }
        return null;
    }

    private List<String> extractExclusions(String query, List<String> rulesApplied) {
        List<String> exclusions = new ArrayList<>();
        Matcher m = EXCLUSION_CONNECTOR_PATTERN.matcher(query);
        while (m.find()) {
            String candidate = m.group(1).trim();
            // Match against canonical skills or terms
            String matched = resolveSkillOrTerm(candidate);
            if (matched != null) {
                exclusions.add(matched);
                rulesApplied.add("EXCLUSION_MATCH_" + matched);
            }
        }
        return exclusions;
    }

    private void extractSkillsAndTitles(
            String query,
            List<String> excludedTerms,
            List<String> skillsOut,
            List<String> titlesOut,
            List<String> rulesApplied
    ) {
        String positiveQuery = query;
        Matcher exMatcher = Pattern.compile("\\b(?:without|excluding|except|but without|but not|not having)\\b", Pattern.CASE_INSENSITIVE).matcher(query);
        if (exMatcher.find()) {
            positiveQuery = query.substring(0, exMatcher.start());
        }

        String lower = positiveQuery.toLowerCase(Locale.ROOT);

        // 1. Skills
        for (String skill : dictionary.getCanonicalSkills()) {
            if (containsWordOrPhrase(lower, skill.toLowerCase(Locale.ROOT))) {
                if (!excludedTerms.contains(skill) && !skillsOut.contains(skill)) {
                    skillsOut.add(skill);
                    rulesApplied.add("SKILL_MATCH_" + skill);
                }
            }
        }

        for (Map.Entry<String, String> alias : dictionary.getSkillAliases().entrySet()) {
            if (containsWordOrPhrase(lower, alias.getKey().toLowerCase(Locale.ROOT))) {
                String canonical = alias.getValue();
                if (!excludedTerms.contains(canonical) && !skillsOut.contains(canonical)) {
                    skillsOut.add(canonical);
                    rulesApplied.add("SKILL_ALIAS_MATCH_" + canonical);
                }
            }
        }

        // 2. Job Titles (matching singular and plural e.g. developer vs developers)
        for (String title : dictionary.getCanonicalJobTitles()) {
            String titleLower = title.toLowerCase(Locale.ROOT);
            if (containsWordOrPhrase(lower, titleLower) || containsWordOrPhrase(lower, titleLower + "s")) {
                if (!excludedTerms.contains(title) && !titlesOut.contains(title)) {
                    titlesOut.add(title);
                    rulesApplied.add("TITLE_MATCH_" + title);
                }
            }
        }

        for (Map.Entry<String, String> alias : dictionary.getTitleAliases().entrySet()) {
            String aliasLower = alias.getKey().toLowerCase(Locale.ROOT);
            if (containsWordOrPhrase(lower, aliasLower) || containsWordOrPhrase(lower, aliasLower + "s")) {
                String canonical = alias.getValue();
                if (!excludedTerms.contains(canonical) && !titlesOut.contains(canonical)) {
                    titlesOut.add(canonical);
                    rulesApplied.add("TITLE_ALIAS_MATCH_" + canonical);
                }
            }
        }

        // Sort extracted skills and titles by their appearance order in the positive query
        skillsOut.sort(Comparator.comparingInt(s -> {
            int pos = lower.indexOf(s.toLowerCase(Locale.ROOT));
            return pos >= 0 ? pos : Integer.MAX_VALUE;
        }));
        titlesOut.sort(Comparator.comparingInt(t -> {
            int pos = lower.indexOf(t.toLowerCase(Locale.ROOT));
            return pos >= 0 ? pos : Integer.MAX_VALUE;
        }));
    }

    private String compileBooleanExpression(
            String seniority,
            List<String> titles,
            List<String> skills,
            List<String> excludedTerms,
            String query,
            List<String> rulesApplied
    ) {
        String positiveQuery = query;
        Matcher exMatcher = Pattern.compile("\\b(?:without|excluding|except|but without|but not|not having)\\b", Pattern.CASE_INSENSITIVE).matcher(query);
        if (exMatcher.find()) {
            positiveQuery = query.substring(0, exMatcher.start());
        }

        // Detect if OR connector was used between positive skills in positive part
        boolean hasOr = Pattern.compile("\\b(\\w+)\\s+or\\s+(\\w+)\\b", Pattern.CASE_INSENSITIVE).matcher(positiveQuery).find();

        String positiveSubExpr;
        if (hasOr && skills.size() >= 2) {
            // Group skills in OR: (Java OR Kotlin)
            StringBuilder orSb = new StringBuilder("(");
            for (int i = 0; i < skills.size(); i++) {
                if (i > 0) orSb.append(" OR ");
                orSb.append(formatBooleanAtom(skills.get(i)));
            }
            orSb.append(")");
            positiveSubExpr = orSb.toString();
            rulesApplied.add("BOOLEAN_OR_GROUPED");
        } else {
            List<String> positiveTerms = new ArrayList<>();
            if (seniority != null && !seniority.isBlank()) {
                positiveTerms.add(formatBooleanAtom(seniority));
            }
            for (String skill : skills) {
                positiveTerms.add(formatBooleanAtom(skill));
            }
            for (String title : titles) {
                if (!skills.contains(title)) {
                    positiveTerms.add(formatBooleanAtom(title));
                }
            }
            positiveSubExpr = String.join(" AND ", positiveTerms);
        }

        if (positiveSubExpr.isBlank()) {
            positiveSubExpr = "Developer"; // Default fallback candidate keyword
            rulesApplied.add("BOOLEAN_FALLBACK_DEFAULT");
        }

        // Append NOT exclusions
        if (!excludedTerms.isEmpty()) {
            StringBuilder notSb = new StringBuilder();
            for (String notTerm : excludedTerms) {
                notSb.append(" AND NOT ").append(formatBooleanAtom(notTerm));
            }
            rulesApplied.add("BOOLEAN_NOT_EXCLUSION");
            return positiveSubExpr + notSb.toString();
        }

        return positiveSubExpr;
    }

    private String formatBooleanAtom(String term) {
        if (term.contains(" ") || term.contains("-")) {
            return "\"" + term + "\"";
        }
        return term;
    }

    private String resolveSkillOrTerm(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT).trim();
        for (String skill : dictionary.getCanonicalSkills()) {
            if (skill.equalsIgnoreCase(lower)) return skill;
        }
        for (Map.Entry<String, String> entry : dictionary.getSkillAliases().entrySet()) {
            if (entry.getKey().equalsIgnoreCase(lower)) return entry.getValue();
        }
        for (String title : dictionary.getCanonicalJobTitles()) {
            if (title.equalsIgnoreCase(lower)) return title;
        }
        // Capitalize single word
        if (!lower.isBlank()) {
            return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
        }
        return null;
    }

    private boolean containsWordOrPhrase(String text, String target) {
        int idx = text.indexOf(target);
        while (idx != -1) {
            boolean validStart = (idx == 0) || !Character.isLetterOrDigit(text.charAt(idx - 1));
            int endIdx = idx + target.length();
            boolean validEnd = (endIdx == text.length()) || !Character.isLetterOrDigit(text.charAt(endIdx));
            if (validStart && validEnd) {
                return true;
            }
            idx = text.indexOf(target, idx + 1);
        }
        return false;
    }

    private InterpretationConfidenceState evaluateConfidence(
            List<String> skills,
            List<String> titles,
            List<String> locations,
            ExperienceConditionDto experience,
            String compiledBoolean,
            List<String> rulesApplied
    ) {
        boolean hasEntity = !skills.isEmpty() || !titles.isEmpty();
        boolean hasModifier = !locations.isEmpty() || experience != null;

        if (hasEntity && hasModifier) {
            rulesApplied.add("CONFIDENCE_EXACT_MATCH");
            return InterpretationConfidenceState.EXACT_MATCH;
        }
        if (hasEntity) {
            rulesApplied.add("CONFIDENCE_RULE_MATCH");
            return InterpretationConfidenceState.RULE_MATCH;
        }
        if (hasModifier) {
            rulesApplied.add("CONFIDENCE_PARTIAL");
            return InterpretationConfidenceState.PARTIAL_INTERPRETATION;
        }

        rulesApplied.add("CONFIDENCE_CLARIFICATION_REQUIRED");
        return InterpretationConfidenceState.CLARIFICATION_REQUIRED;
    }

    private String buildClarificationPrompt(
            SearchEntityType domain,
            List<String> skills,
            List<String> titles
    ) {
        if (skills.isEmpty() && titles.isEmpty()) {
            return "Please specify the skills, job role, or keywords you are looking for.";
        }
        return "Please confirm if you want to search " + domain.getDescription() + " matching these criteria.";
    }

    private String buildUserExplanation(
            SearchEntityType domain,
            List<String> skills,
            List<String> titles,
            List<String> locations,
            ExperienceConditionDto experience,
            String workMode,
            String seniority,
            List<String> exclusions
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Searching ").append(domain.getDescription());

        List<String> parts = new ArrayList<>();
        if (!skills.isEmpty()) {
            parts.add("skills: " + String.join(", ", skills));
        }
        if (!titles.isEmpty()) {
            parts.add("role: " + String.join(", ", titles));
        }
        if (seniority != null) {
            parts.add("level: " + seniority);
        }
        if (experience != null) {
            parts.add("experience: " + experience.getDisplayPhrase());
        }
        if (!locations.isEmpty()) {
            parts.add("location: " + String.join(", ", locations));
        }
        if (workMode != null) {
            parts.add("work mode: " + workMode);
        }
        if (!exclusions.isEmpty()) {
            parts.add("excluding: " + String.join(", ", exclusions));
        }

        if (!parts.isEmpty()) {
            sb.append(" for ").append(String.join("; ", parts));
        }
        return sb.toString();
    }
}
