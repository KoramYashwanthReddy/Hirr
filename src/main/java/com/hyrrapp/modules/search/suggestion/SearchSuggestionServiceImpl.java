package com.hyrrapp.modules.search.suggestion;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.SearchExecutionHistoryDto;
import com.hyrrapp.modules.search.history.service.SearchHistoryService;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.SearchPreferencesDto;
import com.hyrrapp.modules.search.personalization.service.SearchPreferencesService;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of HUSP Module 76 — Intelligent Search Suggestions and Query Assistance.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchSuggestionServiceImpl implements SearchSuggestionService {

    private final CanonicalSkillDictionary skillDictionary;
    private final CanonicalJobTitleDictionary jobTitleDictionary;
    private final CanonicalLocationDictionary locationDictionary;
    private final DeterministicQueryCorrectionEngine correctionEngine;
    private final DeterministicBooleanAssistanceEngine booleanEngine;
    private final DeterministicNlpAssistanceEngine nlpEngine;
    private final SearchHistoryService historyService;
    private final SearchPreferencesService preferencesService;

    @Override
    public SearchSuggestionResponse getSuggestions(
            String query,
            String category,
            String domain,
            int limit,
            UserPrincipal principal
    ) {
        long startTime = System.currentTimeMillis();
        int maxResults = Math.min(Math.max(1, limit), 30);
        String cleanQuery = (query != null) ? query.trim() : "";
        String catFilter = (category != null && !category.isBlank()) ? category.toUpperCase(Locale.ROOT) : "ALL";

        List<SearchSuggestionItemDto> allItems = new ArrayList<>();

        // 1. Fetch user preferences if available (for boosting)
        Set<String> preferredLocations = new HashSet<>();
        Set<String> preferredSkills = new HashSet<>();
        if (principal != null) {
            try {
                SearchPreferencesDto prefs = preferencesService.getPreferences(principal);
                if (prefs != null && prefs.isPersonalizationEnabled()) {
                    if (prefs.getPreferredLocations() != null) {
                        prefs.getPreferredLocations().forEach(l -> preferredLocations.add(l.toLowerCase(Locale.ROOT)));
                    }
                    if (prefs.getPreferredSkills() != null) {
                        prefs.getPreferredSkills().forEach(s -> preferredSkills.add(s.toLowerCase(Locale.ROOT)));
                    }
                }
            } catch (Exception e) {
                log.debug("Unable to load user preferences for suggestion boosting: {}", e.getMessage());
            }
        }

        // 2. Recent Queries Suggestions
        if (principal != null && ("ALL".equals(catFilter) || "RECENT_QUERY".equals(catFilter))) {
            allItems.addAll(getRecentQuerySuggestions(cleanQuery, 3, principal));
        }

        // 3. Skill Suggestions
        if ("ALL".equals(catFilter) || "SKILL".equals(catFilter)) {
            for (var skill : skillDictionary.findMatches(cleanQuery, maxResults)) {
                boolean isExact = skill.name().equalsIgnoreCase(cleanQuery);
                boolean isPreferred = preferredSkills.contains(skill.name().toLowerCase(Locale.ROOT));
                double score = isExact ? 1.0 : (isPreferred ? 0.95 : 0.90);

                allItems.add(SearchSuggestionItemDto.builder()
                        .id(skill.id())
                        .text(skill.name())
                        .displayText(skill.name() + " (" + formatCategory(skill.category()) + ")")
                        .category(SuggestionCategory.SKILL)
                        .matchType(isExact ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(skill.name(), cleanQuery))
                        .replacementText(skill.name())
                        .score(score)
                        .metadata(Map.of("skillCategory", skill.category(), "canonical", true))
                        .build());
            }
        }

        // 4. Job Title Suggestions
        if ("ALL".equals(catFilter) || "JOB_TITLE".equals(catFilter)) {
            for (var title : jobTitleDictionary.findMatches(cleanQuery, maxResults)) {
                boolean isExact = title.title().equalsIgnoreCase(cleanQuery);
                double score = isExact ? 1.0 : 0.88;

                allItems.add(SearchSuggestionItemDto.builder()
                        .id(title.id())
                        .text(title.title())
                        .displayText(title.title() + " (" + title.seniority() + ")")
                        .category(SuggestionCategory.JOB_TITLE)
                        .matchType(isExact ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(title.title(), cleanQuery))
                        .replacementText("\"" + title.title() + "\"")
                        .score(score)
                        .metadata(Map.of("seniority", title.seniority(), "function", title.function()))
                        .build());
            }
        }

        // 5. Location Suggestions
        if ("ALL".equals(catFilter) || "LOCATION".equals(catFilter)) {
            for (var loc : locationDictionary.findMatches(cleanQuery, maxResults)) {
                boolean isExact = loc.city().equalsIgnoreCase(cleanQuery);
                boolean isPreferred = preferredLocations.contains(loc.city().toLowerCase(Locale.ROOT));
                double score = isExact ? 1.0 : (isPreferred ? 0.93 : 0.85);

                allItems.add(SearchSuggestionItemDto.builder()
                        .id(loc.id())
                        .text(loc.city())
                        .displayText(loc.formattedDisplay())
                        .category(SuggestionCategory.LOCATION)
                        .matchType(isExact ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(loc.formattedDisplay(), cleanQuery))
                        .replacementText("\"" + loc.city() + "\"")
                        .score(score)
                        .metadata(Map.of("country", loc.country(), "isRemote", loc.isRemote()))
                        .build());
            }
        }

        // 6. Dynamic Filter Suggestions
        if ("ALL".equals(catFilter) || "FILTER_SUGGESTION".equals(catFilter)) {
            allItems.addAll(getFilterSuggestions(cleanQuery, domain, 3));
        }

        // 7. Boolean Operator Suggestions (if query ends with space or term)
        if ("ALL".equals(catFilter) || "BOOLEAN_OPERATOR".equals(catFilter)) {
            if (!cleanQuery.isEmpty()) {
                if (cleanQuery.endsWith(" AND") || cleanQuery.endsWith(" OR") || cleanQuery.endsWith(" NOT")) {
                    // Operator already placed
                } else {
                    allItems.add(SearchSuggestionItemDto.builder()
                            .id("bool_and")
                            .text("AND")
                            .displayText("AND (Boolean Match Both)")
                            .category(SuggestionCategory.BOOLEAN_OPERATOR)
                            .matchType(SuggestionMatchType.CONTEXTUAL)
                            .highlight("AND")
                            .replacementText(cleanQuery + " AND ")
                            .score(0.75)
                            .build());
                    allItems.add(SearchSuggestionItemDto.builder()
                            .id("bool_or")
                            .text("OR")
                            .displayText("OR (Boolean Match Either)")
                            .category(SuggestionCategory.BOOLEAN_OPERATOR)
                            .matchType(SuggestionMatchType.CONTEXTUAL)
                            .highlight("OR")
                            .replacementText(cleanQuery + " OR ")
                            .score(0.74)
                            .build());
                }
            }
        }

        // 8. Deduplicate and Rank
        Map<String, SearchSuggestionItemDto> deduplicated = new LinkedHashMap<>();
        allItems.stream()
                .sorted(Comparator.comparingDouble(SearchSuggestionItemDto::getScore).reversed())
                .forEach(item -> {
                    String key = item.getCategory() + ":" + item.getText().toLowerCase(Locale.ROOT);
                    if (!deduplicated.containsKey(key)) {
                        deduplicated.put(key, item);
                    }
                });

        List<SearchSuggestionItemDto> rankedSuggestions = deduplicated.values().stream()
                .limit(maxResults)
                .collect(Collectors.toList());

        // 9. Check Query Corrections
        List<QueryCorrectionDto> corrections = correctionEngine.findCorrections(cleanQuery);

        // 10. Boolean Assistance
        BooleanAssistanceResponse booleanAssistance = null;
        if (cleanQuery.contains("AND") || cleanQuery.contains("OR") || cleanQuery.contains("NOT") ||
                cleanQuery.contains("(") || cleanQuery.contains(")") || cleanQuery.contains("\"")) {
            booleanAssistance = booleanEngine.evaluate(BooleanAssistanceRequest.builder().query(cleanQuery).build());
        }

        // 11. NLP Preview
        NlpAssistanceResponse nlpPreview = null;
        if (cleanQuery.length() >= 5) {
            NlpAssistanceResponse nlp = nlpEngine.evaluate(NlpAssistanceRequest.builder().query(cleanQuery).build());
            if (nlp.isNaturalLanguage()) {
                nlpPreview = nlp;
            }
        }

        long duration = System.currentTimeMillis() - startTime;

        return SearchSuggestionResponse.builder()
                .query(cleanQuery)
                .category(catFilter)
                .suggestions(rankedSuggestions)
                .corrections(corrections)
                .booleanAssistance(booleanAssistance)
                .nlpPreview(nlpPreview)
                .totalMatches(rankedSuggestions.size())
                .durationMs(duration)
                .build();
    }

    @Override
    public List<SearchSuggestionItemDto> getSkillSuggestions(String query, int limit) {
        String clean = (query != null) ? query.trim() : "";
        int max = Math.min(Math.max(1, limit), 20);
        return skillDictionary.findMatches(clean, max).stream()
                .map(s -> SearchSuggestionItemDto.builder()
                        .id(s.id())
                        .text(s.name())
                        .displayText(s.name() + " (" + formatCategory(s.category()) + ")")
                        .category(SuggestionCategory.SKILL)
                        .matchType(s.name().equalsIgnoreCase(clean) ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(s.name(), clean))
                        .replacementText(s.name())
                        .score(s.name().equalsIgnoreCase(clean) ? 1.0 : 0.9)
                        .metadata(Map.of("skillCategory", s.category()))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<SearchSuggestionItemDto> getJobTitleSuggestions(String query, int limit) {
        String clean = (query != null) ? query.trim() : "";
        int max = Math.min(Math.max(1, limit), 20);
        return jobTitleDictionary.findMatches(clean, max).stream()
                .map(t -> SearchSuggestionItemDto.builder()
                        .id(t.id())
                        .text(t.title())
                        .displayText(t.title() + " (" + t.seniority() + ")")
                        .category(SuggestionCategory.JOB_TITLE)
                        .matchType(t.title().equalsIgnoreCase(clean) ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(t.title(), clean))
                        .replacementText("\"" + t.title() + "\"")
                        .score(t.title().equalsIgnoreCase(clean) ? 1.0 : 0.88)
                        .metadata(Map.of("seniority", t.seniority(), "function", t.function()))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<SearchSuggestionItemDto> getLocationSuggestions(String query, int limit) {
        String clean = (query != null) ? query.trim() : "";
        int max = Math.min(Math.max(1, limit), 20);
        return locationDictionary.findMatches(clean, max).stream()
                .map(l -> SearchSuggestionItemDto.builder()
                        .id(l.id())
                        .text(l.city())
                        .displayText(l.formattedDisplay())
                        .category(SuggestionCategory.LOCATION)
                        .matchType(l.city().equalsIgnoreCase(clean) ? SuggestionMatchType.EXACT : SuggestionMatchType.PREFIX)
                        .highlight(highlightMatch(l.formattedDisplay(), clean))
                        .replacementText("\"" + l.city() + "\"")
                        .score(l.city().equalsIgnoreCase(clean) ? 1.0 : 0.85)
                        .metadata(Map.of("country", l.country(), "isRemote", l.isRemote()))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<SearchSuggestionItemDto> getFilterSuggestions(String query, String domain, int limit) {
        String clean = (query != null) ? query.trim().toLowerCase(Locale.ROOT) : "";
        List<SearchSuggestionItemDto> filters = new ArrayList<>();

        List<Map<String, String>> candidates = List.of(
                Map.of("filter", "skills", "desc", "Filter by required candidate skills", "sample", "skills:Java"),
                Map.of("filter", "experience", "desc", "Filter by minimum/range experience in years", "sample", "experience:3-5"),
                Map.of("filter", "location", "desc", "Filter by job or candidate location", "sample", "location:Bengaluru"),
                Map.of("filter", "employmentType", "desc", "Filter by Full-Time, Contract, or Part-Time", "sample", "employmentType:Full-Time"),
                Map.of("filter", "workplaceType", "desc", "Filter by Remote, Hybrid, or On-Site", "sample", "workplaceType:Remote")
        );

        for (var f : candidates) {
            String name = f.get("filter");
            if (clean.isEmpty() || name.toLowerCase(Locale.ROOT).startsWith(clean) || clean.startsWith(name.toLowerCase(Locale.ROOT))) {
                filters.add(SearchSuggestionItemDto.builder()
                        .id("filter_" + name)
                        .text(name + ":")
                        .displayText(name + ": (" + f.get("desc") + ")")
                        .category(SuggestionCategory.FILTER_SUGGESTION)
                        .matchType(SuggestionMatchType.PREFIX)
                        .highlight(name + ":")
                        .replacementText(f.get("sample"))
                        .score(0.78)
                        .metadata(Map.of("filterName", name, "sample", f.get("sample")))
                        .build());
            }
        }

        return filters.stream().limit(limit).collect(Collectors.toList());
    }

    @Override
    public List<SearchSuggestionItemDto> getRecentQuerySuggestions(String query, int limit, UserPrincipal principal) {
        if (principal == null) return Collections.emptyList();
        String clean = (query != null) ? query.trim().toLowerCase(Locale.ROOT) : "";

        try {
            Page<SearchExecutionHistoryDto> history = historyService.getHistory(
                    principal, null, null, null, null, null, PageRequest.of(0, 15)
            );
            if (history == null || history.isEmpty()) {
                return Collections.emptyList();
            }

            Set<String> seen = new HashSet<>();
            List<SearchSuggestionItemDto> results = new ArrayList<>();

            for (SearchExecutionHistoryDto item : history.getContent()) {
                String q = item.getQueryText();
                if (q != null && !q.isBlank() && !seen.contains(q.toLowerCase(Locale.ROOT))) {
                    seen.add(q.toLowerCase(Locale.ROOT));
                    if (clean.isEmpty() || q.toLowerCase(Locale.ROOT).contains(clean)) {
                        results.add(SearchSuggestionItemDto.builder()
                                .id("recent_" + item.getExecutionId())
                                .text(q)
                                .displayText(q + " (Recent Search)")
                                .category(SuggestionCategory.RECENT_QUERY)
                                .matchType(SuggestionMatchType.HISTORY)
                                .highlight(highlightMatch(q, query))
                                .replacementText(q)
                                .score(0.86)
                                .metadata(Map.of("executedAt", item.getExecutedAt() != null ? item.getExecutedAt().toString() : ""))
                                .build());
                        if (results.size() >= limit) break;
                    }
                }
            }
            return results;
        } catch (Exception e) {
            log.debug("Unable to fetch recent queries for user {}: {}", principal.getId(), e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public BooleanAssistanceResponse getBooleanAssistance(BooleanAssistanceRequest request) {
        return booleanEngine.evaluate(request);
    }

    @Override
    public NlpAssistanceResponse getNlpAssistance(NlpAssistanceRequest request) {
        return nlpEngine.evaluate(request);
    }

    @Override
    public ContextualSuggestionResponse getContextualSuggestions(ContextualSuggestionRequest request, UserPrincipal principal) {
        String domain = request != null && request.getDomain() != null ? request.getDomain() : "CANDIDATE";
        List<String> skills = request != null && request.getSelectedSkills() != null ? request.getSelectedSkills() : Collections.emptyList();

        List<CanonicalSkillDictionary.CanonicalSkill> compSkills = skillDictionary.getComplementarySkills(skills, 5);
        List<SearchSuggestionItemDto> skillItems = compSkills.stream()
                .map(s -> SearchSuggestionItemDto.builder()
                        .id(s.id())
                        .text(s.name())
                        .displayText(s.name() + " (" + formatCategory(s.category()) + ")")
                        .category(SuggestionCategory.SKILL)
                        .matchType(SuggestionMatchType.CONTEXTUAL)
                        .highlight(s.name())
                        .replacementText(s.name())
                        .score(0.85)
                        .metadata(Map.of("skillCategory", s.category()))
                        .build())
                .collect(Collectors.toList());

        List<SearchSuggestionItemDto> filterItems = getFilterSuggestions("", domain, 3);

        List<SearchSuggestionItemDto> relatedTitles = Collections.emptyList();
        if (request != null && request.getSelectedJobTitle() != null && !request.getSelectedJobTitle().isBlank()) {
            relatedTitles = getJobTitleSuggestions(request.getSelectedJobTitle(), 3);
        }

        return ContextualSuggestionResponse.builder()
                .domain(domain)
                .suggestedSkills(skillItems)
                .suggestedFilters(filterItems)
                .relatedJobTitles(relatedTitles)
                .build();
    }

    private String highlightMatch(String text, String prefix) {
        if (text == null || prefix == null || prefix.isBlank()) return text;
        int idx = text.toLowerCase(Locale.ROOT).indexOf(prefix.toLowerCase(Locale.ROOT));
        if (idx < 0) return text;
        return text.substring(0, idx) + "<mark>" + text.substring(idx, idx + prefix.length()) + "</mark>" + text.substring(idx + prefix.length());
    }

    private String formatCategory(String cat) {
        if (cat == null) return "Skill";
        return switch (cat) {
            case "LANGUAGE" -> "Language";
            case "FRAMEWORK" -> "Framework";
            case "CLOUD_DEVOPS" -> "Cloud/DevOps";
            case "DATABASE" -> "Database";
            case "TESTING" -> "Testing";
            case "ARCHITECTURE" -> "Architecture";
            default -> "Skill";
        };
    }
}

