package com.hyrrapp.modules.search.zeroresult;

import com.hyrrapp.modules.search.suggestion.CanonicalJobTitleDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalLocationDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary.CanonicalSkill;
import com.hyrrapp.modules.search.suggestion.CanonicalJobTitleDictionary.CanonicalJobTitle;
import com.hyrrapp.modules.search.suggestion.CanonicalLocationDictionary.CanonicalLocation;
import com.hyrrapp.modules.search.suggestion.DeterministicNlpAssistanceEngine;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.NlpAssistanceRequest;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.NlpAssistanceResponse;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Deterministic Zero-Result and Low-Yield Recovery Analysis Engine (HUSP Module 78).
 * Analyzes search execution constraints and generates explainable, actionable recommendations.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeterministicRecoveryAnalysisEngine {

    private final CanonicalSkillDictionary skillDictionary;
    private final CanonicalJobTitleDictionary jobTitleDictionary;
    private final CanonicalLocationDictionary locationDictionary;
    private final DeterministicNlpAssistanceEngine nlpEngine;

    private static final Pattern UNCLOSED_QUOTE_PATTERN = Pattern.compile("^([^\"]*\"[^\"]*\")*[^\"]*\"[^\"]*$");
    private static final Pattern EXP_RANGE_PATTERN = Pattern.compile("(?i)(?:experience|exp)\\s*[:=><]?\\s*(\\d+)(?:\\s*(?:-|to)\\s*(\\d+))?");
    private static final Pattern AND_PATTERN = Pattern.compile("(?i)\\bAND\\b");

    /**
     * Classifies search outcome based on execution signals, error state, and result counts.
     */
    public ZeroResultClassification classify(RecoveryAnalysisRequest request) {
        if (request == null) {
            return ZeroResultClassification.NO_RECOVERY_REQUIRED;
        }

        if (request.isError() || (request.getErrorMessage() != null && !request.getErrorMessage().isBlank())) {
            return ZeroResultClassification.SEARCH_ERROR;
        }

        String query = request.getQuery() != null ? request.getQuery().trim() : "";

        // Check for syntax errors (unclosed quotes, mismatched parentheses)
        if (hasSyntaxErrors(query)) {
            return ZeroResultClassification.INVALID_QUERY;
        }

        int threshold = request.getLowResultThreshold() != null ? request.getLowResultThreshold() : 3;

        if (request.getTotalResults() == 0) {
            // Check if active filters eliminated records that might have otherwise matched
            if (request.getActiveFilters() != null && request.getActiveFilters().size() >= 2 && !query.isEmpty()) {
                return ZeroResultClassification.FILTERED_OUT;
            }
            return ZeroResultClassification.ZERO_RESULTS;
        } else if (request.getTotalResults() < threshold) {
            return ZeroResultClassification.LOW_RESULTS;
        }

        return ZeroResultClassification.NO_RECOVERY_REQUIRED;
    }

    /**
     * Evaluates constraints and generates deterministic recovery recommendations.
     */
    public List<RecoveryRecommendationDto> analyzeAndRecommend(
            RecoveryAnalysisRequest request,
            ZeroResultClassification classification
    ) {
        if (classification == ZeroResultClassification.NO_RECOVERY_REQUIRED) {
            return Collections.emptyList();
        }

        List<RecoveryRecommendationDto> recommendations = new ArrayList<>();
        String query = request.getQuery() != null ? request.getQuery().trim() : "";
        String domain = request.getDomain() != null ? request.getDomain().toUpperCase(Locale.ROOT) : "JOB";
        Map<String, Object> filters = request.getActiveFilters() != null ? request.getActiveFilters() : Collections.emptyMap();

        // 1. Syntax / Invalid Query Recovery (Priority 1)
        if (classification == ZeroResultClassification.INVALID_QUERY) {
            if (UNCLOSED_QUOTE_PATTERN.matcher(query).matches()) {
                String fixedQuery = query + "\"";
                recommendations.add(RecoveryRecommendationDto.builder()
                        .recommendationId("rec_syntax_quote")
                        .category(RecoveryCategory.KEYWORD_ALTERNATIVE)
                        .title("Close Unmatched Double Quote")
                        .description("Your query contains an unclosed quotation mark preventing exact phrase matching.")
                        .originalCondition(query)
                        .proposedCondition(fixedQuery)
                        .proposedQuery(fixedQuery)
                        .rationale("Fixing quote termination allows the search parser to execute a valid phrase search.")
                        .priority(1)
                        .estimatedImpact("Restores valid query execution syntax")
                        .build());
            }
            return recommendations;
        }

        // 2. Boolean Query Simplification (Priority 2)
        Matcher andMatcher = AND_PATTERN.matcher(query);
        int andCount = 0;
        while (andMatcher.find()) andCount++;

        if (andCount >= 3) {
            // Overly restrictive AND conjunction: suggest relaxing to OR clusters
            String simplifiedQuery = query.replaceAll("(?i)\\s+AND\\s+", " OR ");
            recommendations.add(RecoveryRecommendationDto.builder()
                    .recommendationId("rec_bool_relax")
                    .category(RecoveryCategory.BOOLEAN_SIMPLIFICATION)
                    .title("Relax Strict AND Conjunctions to OR")
                    .description("Query requires all " + (andCount + 1) + " conditions simultaneously. Broadening some terms to OR increases relevant matches.")
                    .originalCondition(query)
                    .proposedCondition(simplifiedQuery)
                    .proposedQuery(simplifiedQuery)
                    .rationale("Candidates or jobs matching several key criteria may be omitted because one peripheral condition failed.")
                    .priority(2)
                    .estimatedImpact("Significantly increases candidate pool while preserving core keywords")
                    .build());
        }

        // 3. Location Broadening / Hierarchy Expansion (Priority 3)
        String locationVal = extractFilterString(filters, "location");
        if (locationVal == null || locationVal.isBlank()) {
            locationVal = extractLocationFromQuery(query);
        }

        if (locationVal != null && !locationVal.isBlank()) {
            Optional<CanonicalLocation> canonicalLoc = locationDictionary.findMatches(locationVal, 1).stream().findFirst();
            if (canonicalLoc.isPresent()) {
                CanonicalLocation loc = canonicalLoc.get();
                if (!loc.isRemote()) {
                    String broaderLoc = loc.state() != null && !loc.state().isBlank()
                            ? loc.state() + ", " + loc.country()
                            : loc.country();
                    String remoteAlternative = "Remote - " + loc.country();

                    recommendations.add(RecoveryRecommendationDto.builder()
                            .recommendationId("rec_loc_broaden")
                            .category(RecoveryCategory.LOCATION_EXPANSION)
                            .title("Expand Location to Regional Scope (" + broaderLoc + ")")
                            .description("Expand search from city (" + loc.city() + ") to broader administrative region (" + broaderLoc + ").")
                            .originalCondition("location: " + loc.city())
                            .proposedCondition("location: " + broaderLoc)
                            .proposedQuery(query.replace(locationVal, broaderLoc))
                            .proposedFilters(Map.of("location", broaderLoc))
                            .rationale("Candidates in adjacent suburbs or commuting distance will be included.")
                            .priority(3)
                            .estimatedImpact("Expands geographic coverage to regional talent pool")
                            .build());

                    recommendations.add(RecoveryRecommendationDto.builder()
                            .recommendationId("rec_loc_remote")
                            .category(RecoveryCategory.LOCATION_EXPANSION)
                            .title("Include Remote Work Opportunities (" + remoteAlternative + ")")
                            .description("Include candidates or requisitions open to remote arrangements within " + loc.country() + ".")
                            .originalCondition("location: " + loc.city())
                            .proposedCondition("location: " + remoteAlternative)
                            .proposedQuery(query + " OR location:\"" + remoteAlternative + "\"")
                            .proposedFilters(Map.of("location", remoteAlternative))
                            .rationale("Many top distributed engineers are classified under remote work modes.")
                            .priority(4)
                            .estimatedImpact("Includes remote professionals throughout the country")
                            .build());
                }
            }
        }

        // 4. Experience Range Adjustment (Priority 4)
        Object minExpObj = filters.get("minExp");
        Object maxExpObj = filters.get("maxExp");
        Integer minExp = minExpObj instanceof Number ? ((Number) minExpObj).intValue() : null;
        Integer maxExp = maxExpObj instanceof Number ? ((Number) maxExpObj).intValue() : null;

        if (minExp == null && maxExp == null) {
            Matcher expMatcher = EXP_RANGE_PATTERN.matcher(query);
            if (expMatcher.find()) {
                try {
                    minExp = Integer.parseInt(expMatcher.group(1));
                    if (expMatcher.group(2) != null) {
                        maxExp = Integer.parseInt(expMatcher.group(2));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        if (minExp != null && maxExp != null) {
            if (minExp > maxExp) {
                // Inverted range recovery
                String corrected = "experience: " + maxExp + "-" + minExp;
                recommendations.add(RecoveryRecommendationDto.builder()
                        .recommendationId("rec_exp_inversion")
                        .category(RecoveryCategory.EXPERIENCE_BROADENING)
                        .title("Fix Inverted Experience Range")
                        .description("Minimum experience (" + minExp + " yrs) is greater than maximum (" + maxExp + " yrs).")
                        .originalCondition("experience: " + minExp + "-" + maxExp)
                        .proposedCondition(corrected)
                        .proposedQuery(query.replace(minExp + "-" + maxExp, maxExp + "-" + minExp))
                        .proposedFilters(Map.of("minExp", maxExp, "maxExp", minExp))
                        .rationale("Resolves conflicting mathematical bounds so candidates can match.")
                        .priority(1)
                        .estimatedImpact("Corrects logical contradiction in experience filter")
                        .build());
            } else if (maxExp - minExp <= 1) {
                // Overly narrow range
                int broadenedMin = Math.max(0, minExp - 1);
                int broadenedMax = maxExp + 2;
                String broadenedCondition = "experience: " + broadenedMin + "-" + broadenedMax + " yrs";
                recommendations.add(RecoveryRecommendationDto.builder()
                        .recommendationId("rec_exp_widen")
                        .category(RecoveryCategory.EXPERIENCE_BROADENING)
                        .title("Widen Narrow Experience Bracket (" + broadenedMin + "–" + broadenedMax + " yrs)")
                        .description("Your search requires exactly " + minExp + "–" + maxExp + " years of experience. Expanding by 1–2 years includes adjacent qualified talent.")
                        .originalCondition("experience: " + minExp + "-" + maxExp + " yrs")
                        .proposedCondition(broadenedCondition)
                        .proposedQuery(query.replace(minExp + "-" + maxExp, broadenedMin + "-" + broadenedMax))
                        .proposedFilters(Map.of("minExp", broadenedMin, "maxExp", broadenedMax))
                        .rationale("Highly qualified candidates with slightly less or more tenure match core skills.")
                        .priority(3)
                        .estimatedImpact("Includes highly capable talent just outside strict year limits")
                        .build());
            }
        }

        // 5. Skill Conjunction Relaxation and Complementary Skills (Priority 5)
        List<String> rawSkills = extractFilterList(filters, "skills");
        if (rawSkills.isEmpty()) {
            rawSkills = extractSkillsFromQuery(query);
        }

        if (rawSkills.size() >= 3) {
            // Suggest making secondary skills optional
            String coreSkill = rawSkills.get(0);
            String secondarySkills = rawSkills.subList(1, rawSkills.size()).stream().collect(Collectors.joining(" OR "));
            String relaxedQuery = coreSkill + " AND (" + secondarySkills + ")";
            recommendations.add(RecoveryRecommendationDto.builder()
                    .recommendationId("rec_skill_relax_and")
                    .category(RecoveryCategory.SKILL_RELAXATION)
                    .title("Relax Skill Requirements: Require '" + coreSkill + "' + Any Secondary Skill")
                    .description("Currently requiring all " + rawSkills.size() + " skills simultaneously (" + String.join(", ", rawSkills) + "). Require core skill '" + coreSkill + "' plus at least one supporting skill.")
                    .originalCondition("skills: " + String.join(" AND ", rawSkills))
                    .proposedCondition(relaxedQuery)
                    .proposedQuery(relaxedQuery)
                    .rationale("Reduces skill over-specification while ensuring the primary technology is present.")
                    .priority(2)
                    .estimatedImpact("Substantially increases candidate discovery without sacrificing core competence")
                    .build());
        } else if (rawSkills.size() == 1) {
            String singleSkill = rawSkills.get(0);
            Optional<CanonicalSkill> skillOpt = skillDictionary.findByNameOrSynonym(singleSkill);
            if (skillOpt.isPresent() && skillOpt.get().complementarySkills() != null && !skillOpt.get().complementarySkills().isEmpty()) {
                String complementary = skillOpt.get().complementarySkills().get(0);
                String altQuery = singleSkill + " OR " + complementary;
                recommendations.add(RecoveryRecommendationDto.builder()
                        .recommendationId("rec_skill_complementary")
                        .category(RecoveryCategory.SKILL_RELAXATION)
                        .title("Include Complementary Technology (" + complementary + ")")
                        .description("Include candidates with closely related canonical skill '" + complementary + "'.")
                        .originalCondition("skill: " + singleSkill)
                        .proposedCondition(altQuery)
                        .proposedQuery(altQuery)
                        .rationale("Engineers proficient in " + singleSkill + " frequently list " + complementary + ".")
                        .priority(4)
                        .estimatedImpact("Broadens skill net to related framework specialists")
                        .build());
            }
        }

        // 6. Job Title Alternatives (Priority 6)
        Optional<CanonicalJobTitle> titleOpt = jobTitleDictionary.findByTitle(query);
        if (titleOpt.isEmpty()) {
            titleOpt = jobTitleDictionary.findMatches(query, 1).stream().findFirst();
        }

        if (titleOpt.isPresent()) {
            CanonicalJobTitle title = titleOpt.get();
            if (title.variations() != null && !title.variations().isEmpty()) {
                String altTitle = title.variations().get(0);
                String altQuery = "\"" + altTitle + "\"";
                recommendations.add(RecoveryRecommendationDto.builder()
                        .recommendationId("rec_title_variation")
                        .category(RecoveryCategory.KEYWORD_ALTERNATIVE)
                        .title("Try Canonical Title Variation: '" + altTitle + "'")
                        .description("Search for the standard industry variation '" + altTitle + "'.")
                        .originalCondition(query)
                        .proposedCondition(altQuery)
                        .proposedQuery(altQuery)
                        .rationale("Different hiring organizations post identical responsibilities under alternate title conventions.")
                        .priority(3)
                        .estimatedImpact("Captures job postings and profiles using alternative title nomenclature")
                        .build());
            }
        }

        // 7. Natural Language Query Refinement (Priority 7)
        NlpAssistanceResponse nlpResp = nlpEngine.evaluate(NlpAssistanceRequest.builder().query(query).build());
        if (nlpResp != null && nlpResp.isNaturalLanguage() && nlpResp.getSuggestedStructuredQuery() != null) {
            recommendations.add(RecoveryRecommendationDto.builder()
                    .recommendationId("rec_nlp_structured")
                    .category(RecoveryCategory.NATURAL_LANGUAGE_REFINEMENT)
                    .title("Convert to Precise Structured Search")
                    .description("Transform conversational phrase into canonical field queries: " + nlpResp.getSuggestedStructuredQuery())
                    .originalCondition(query)
                    .proposedCondition(nlpResp.getSuggestedStructuredQuery())
                    .proposedQuery(nlpResp.getSuggestedStructuredQuery())
                    .rationale("Conversational stop words often dilute search relevance. Structured field parameters target exact indexed attributes.")
                    .priority(2)
                    .estimatedImpact("Improves search precision by targeting index fields directly")
                    .build());
        }

        // Sort by priority ascending (1 = highest priority)
        recommendations.sort(Comparator.comparingInt(RecoveryRecommendationDto::getPriority));

        // Limit recommendations to top 5
        return recommendations.stream().limit(5).collect(Collectors.toList());
    }

    /**
     * Compares original and proposed query conditions to generate a transparent preview diff.
     */
    public RecoveryPreviewResponse generatePreview(RecoveryPreviewRequest request) {
        String origQ = request != null && request.getOriginalQuery() != null ? request.getOriginalQuery().trim() : "";
        String propQ = request != null && request.getProposedQuery() != null ? request.getProposedQuery().trim() : origQ;

        List<QueryConditionDiffDto> diffs = new ArrayList<>();

        if (!origQ.equals(propQ)) {
            diffs.add(QueryConditionDiffDto.builder()
                    .conditionKey("query_text")
                    .changeType("MODIFIED")
                    .originalValue(origQ)
                    .proposedValue(propQ)
                    .explanation("Query expression transformed to broaden or correct search constraints.")
                    .build());
        } else {
            diffs.add(QueryConditionDiffDto.builder()
                    .conditionKey("query_text")
                    .changeType("UNCHANGED")
                    .originalValue(origQ)
                    .proposedValue(origQ)
                    .explanation("Core search query retained without modification.")
                    .build());
        }

        Map<String, Object> origF = request != null && request.getOriginalFilters() != null ? request.getOriginalFilters() : Collections.emptyMap();
        Map<String, Object> propF = request != null && request.getProposedFilters() != null ? request.getProposedFilters() : Collections.emptyMap();

        Set<String> allFilterKeys = new LinkedHashSet<>(origF.keySet());
        allFilterKeys.addAll(propF.keySet());

        for (String key : allFilterKeys) {
            Object origVal = origF.get(key);
            Object propVal = propF.get(key);

            if (origVal != null && propVal == null) {
                diffs.add(QueryConditionDiffDto.builder()
                        .conditionKey(key)
                        .changeType("REMOVED")
                        .originalValue(String.valueOf(origVal))
                        .proposedValue(null)
                        .explanation("Filter removed to relax overly restrictive matching criteria.")
                        .build());
            } else if (origVal == null && propVal != null) {
                diffs.add(QueryConditionDiffDto.builder()
                        .conditionKey(key)
                        .changeType("ADDED")
                        .originalValue(null)
                        .proposedValue(String.valueOf(propVal))
                        .explanation("Filter introduced to direct search recovery.")
                        .build());
            } else if (!Objects.equals(origVal, propVal)) {
                diffs.add(QueryConditionDiffDto.builder()
                        .conditionKey(key)
                        .changeType("MODIFIED")
                        .originalValue(String.valueOf(origVal))
                        .proposedValue(String.valueOf(propVal))
                        .explanation("Filter value broadened or updated.")
                        .build());
            } else {
                diffs.add(QueryConditionDiffDto.builder()
                        .conditionKey(key)
                        .changeType("UNCHANGED")
                        .originalValue(String.valueOf(origVal))
                        .proposedValue(String.valueOf(propVal))
                        .explanation("Filter retained as configured.")
                        .build());
            }
        }

        int changedCount = (int) diffs.stream().filter(d -> !"UNCHANGED".equals(d.getChangeType())).count();
        int unchangedCount = diffs.size() - changedCount;

        return RecoveryPreviewResponse.builder()
                .originalQuery(origQ)
                .proposedQuery(propQ)
                .diffs(diffs)
                .changedConditionsCount(changedCount)
                .unchangedConditionsCount(unchangedCount)
                .safeToExecute(true)
                .build();
    }

    private boolean hasSyntaxErrors(String query) {
        if (query == null || query.isBlank()) return false;
        if (UNCLOSED_QUOTE_PATTERN.matcher(query).matches()) return true;

        // Check for unbalanced parentheses
        int depth = 0;
        for (char c : query.toCharArray()) {
            if (c == '(') depth++;
            else if (c == ')') depth--;
            if (depth < 0) return true;
        }
        return depth != 0;
    }

    private String extractFilterString(Map<String, Object> filters, String key) {
        Object val = filters.get(key);
        return val != null ? String.valueOf(val).trim() : null;
    }

    @SuppressWarnings("unchecked")
    private List<String> extractFilterList(Map<String, Object> filters, String key) {
        Object val = filters.get(key);
        if (val instanceof List<?> list) {
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        } else if (val instanceof String str && !str.isBlank()) {
            return Arrays.stream(str.split("[,;|]")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    private String extractLocationFromQuery(String query) {
        for (CanonicalLocation loc : locationDictionary.getAllLocations()) {
            if (query.toLowerCase(Locale.ROOT).contains(loc.city().toLowerCase(Locale.ROOT))) {
                return loc.city();
            }
        }
        return null;
    }

    private List<String> extractSkillsFromQuery(String query) {
        List<String> matched = new ArrayList<>();
        for (CanonicalSkill skill : skillDictionary.getAllSkills()) {
            if (query.toLowerCase(Locale.ROOT).contains(skill.name().toLowerCase(Locale.ROOT))) {
                matched.add(skill.name());
            }
        }
        return matched;
    }
}

