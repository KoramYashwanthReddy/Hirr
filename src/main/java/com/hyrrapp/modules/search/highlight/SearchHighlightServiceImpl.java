package com.hyrrapp.modules.search.highlight;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.highlight.DeterministicQueryTermExtractor.ExtractedQueryTerms;
import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchHighlightServiceImpl implements SearchHighlightService {

    private final DeterministicQueryTermExtractor termExtractor;
    private final ContextualSnippetGenerator snippetGenerator;

    private static final Set<String> CANDIDATE_AUTHORIZED_FIELDS = Set.of(
            "headline", "skills", "summary", "currentCompany", "location", "experienceYears"
    );

    private static final Set<String> JOB_AUTHORIZED_FIELDS = Set.of(
            "title", "company", "location", "skills", "description", "department", "experienceLevel"
    );

    private static final Set<String> RESTRICTED_FIELDS = Set.of(
            "internalRecruiterNotes", "confidentialFeedback", "restrictedSalaryDetails", "candidatePrivateEmail", "candidatePhone"
    );

    @Override
    public HighlightEvidenceDto generateHighlights(HighlightRequest request, UserPrincipal principal) {
        if (request == null || request.getFields() == null || request.getFields().isEmpty()) {
            return HighlightEvidenceDto.builder()
                    .resultId(request != null ? request.getResultId() : null)
                    .matchedKeywords(List.of())
                    .matchedPhrases(List.of())
                    .matchedSkills(List.of())
                    .matchedTitles(List.of())
                    .matchedLocations(List.of())
                    .snippets(List.of())
                    .fieldMatches(Map.of())
                    .totalMatchCount(0)
                    .evidenceSummary("No content provided for highlighting.")
                    .build();
        }

        ExtractedQueryTerms queryTerms = termExtractor.extract(request.getQuery());
        return processItemHighlights(
                request.getResultId(),
                request.getDomain(),
                request.getFields(),
                queryTerms,
                request.getMaxSnippets() != null ? request.getMaxSnippets() : 2,
                request.getMaxSnippetLength() != null ? request.getMaxSnippetLength() : 140,
                principal
        );
    }

    @Override
    public HighlightBatchResponse generateBatchHighlights(HighlightBatchRequest request, UserPrincipal principal) {
        long startTime = System.currentTimeMillis();
        String query = request != null ? request.getQuery() : "";
        String domain = request != null && request.getDomain() != null ? request.getDomain() : "CANDIDATE";
        List<Map<String, Object>> items = request != null && request.getItems() != null ? request.getItems() : List.of();

        ExtractedQueryTerms queryTerms = termExtractor.extract(query);
        int maxSnippets = request != null && request.getMaxSnippets() != null ? request.getMaxSnippets() : 2;
        int maxLen = request != null && request.getMaxSnippetLength() != null ? request.getMaxSnippetLength() : 140;

        List<HighlightEvidenceDto> evidenceList = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> itemData = items.get(i);
            String resultId = itemData.containsKey("resultId") ? String.valueOf(itemData.get("resultId"))
                    : (itemData.containsKey("id") ? String.valueOf(itemData.get("id")) : "item_" + i);

            @SuppressWarnings("unchecked")
            Map<String, Object> itemFields = itemData.containsKey("fields") && itemData.get("fields") instanceof Map<?, ?>
                    ? (Map<String, Object>) itemData.get("fields")
                    : itemData;

            evidenceList.add(processItemHighlights(resultId, domain, itemFields, queryTerms, maxSnippets, maxLen, principal));
        }

        long duration = System.currentTimeMillis() - startTime;
        return HighlightBatchResponse.builder()
                .query(query)
                .domain(domain)
                .items(evidenceList)
                .totalItems(evidenceList.size())
                .durationMs(duration)
                .build();
    }

    @Override
    public SearchHighlightConfig getConfiguration(UserPrincipal principal) {
        boolean isRecruiter = isAuthorizedRecruiter(principal);
        List<String> allowedFields = new ArrayList<>(isRecruiter ? CANDIDATE_AUTHORIZED_FIELDS : Set.of("headline", "skills", "location"));
        allowedFields.addAll(JOB_AUTHORIZED_FIELDS);

        return SearchHighlightConfig.builder()
                .maxSnippetLength(140)
                .maxSnippetsPerField(2)
                .preTag("<mark class=\"srch-hl\">")
                .postTag("</mark>")
                .highlightFields(allowedFields.stream().distinct().sorted().collect(Collectors.toList()))
                .exactPhraseEnabled(true)
                .booleanAware(true)
                .fieldAuthorizationEnforced(true)
                .build();
    }

    @Override
    public SearchResultSnippetDto generateSnippet(
            String text,
            String field,
            List<String> positiveTerms,
            List<String> exactPhrases,
            int maxSnippetLength
    ) {
        List<SearchResultSnippetDto> snippets = snippetGenerator.generateSnippets(
                text, field, positiveTerms, exactPhrases, maxSnippetLength, 1
        );
        return snippets.isEmpty() ? null : snippets.get(0);
    }

    private HighlightEvidenceDto processItemHighlights(
            String resultId,
            String domain,
            Map<String, Object> fields,
            ExtractedQueryTerms queryTerms,
            int maxSnippets,
            int maxSnippetLength,
            UserPrincipal principal
    ) {
        Set<String> allowedFields = "JOB".equalsIgnoreCase(domain) ? JOB_AUTHORIZED_FIELDS : CANDIDATE_AUTHORIZED_FIELDS;
        boolean isRecruiter = isAuthorizedRecruiter(principal);

        List<SearchResultSnippetDto> allSnippets = new ArrayList<>();
        Map<String, List<String>> fieldMatches = new LinkedHashMap<>();
        Set<String> matchedPositiveTerms = new LinkedHashSet<>();
        Set<String> matchedPhrases = new LinkedHashSet<>();
        Set<String> matchedSkills = new LinkedHashSet<>();
        Set<String> matchedTitles = new LinkedHashSet<>();
        Set<String> matchedLocations = new LinkedHashSet<>();

        for (Map.Entry<String, Object> entry : fields.entrySet()) {
            String fieldName = entry.getKey();
            Object rawValue = entry.getValue();

            // Field-level authorization checks: Never process restricted fields
            if (RESTRICTED_FIELDS.contains(fieldName) || (!isRecruiter && !allowedFields.contains(fieldName))) {
                log.debug("Field [{}] omitted from search highlight evaluation due to authorization policy", fieldName);
                continue;
            }

            if (rawValue == null) continue;

            String textContent;
            if (rawValue instanceof Collection<?> col) {
                textContent = col.stream().map(String::valueOf).collect(Collectors.joining(", "));
            } else {
                textContent = String.valueOf(rawValue);
            }

            if (textContent.isBlank()) continue;

            // Generate snippets for this field
            List<SearchResultSnippetDto> fieldSnippets = snippetGenerator.generateSnippets(
                    textContent, fieldName, queryTerms.positiveTerms(), queryTerms.exactPhrases(),
                    maxSnippetLength, maxSnippets
            );

            List<String> matchedInField = new ArrayList<>();
            for (SearchResultSnippetDto snip : fieldSnippets) {
                if (snip.getMatchCount() > 0) {
                    allSnippets.add(snip);
                    for (var seg : snip.getSegments()) {
                        if (seg.isMatched() && seg.getTerm() != null) {
                            matchedInField.add(seg.getTerm());
                            matchedPositiveTerms.add(seg.getTerm());

                            // Categorize matches
                            if (seg.getMatchType() == HighlightMatchType.EXACT_PHRASE) {
                                matchedPhrases.add(seg.getTerm());
                            }
                            if (queryTerms.matchedSkills().contains(seg.getTerm())) {
                                matchedSkills.add(seg.getTerm());
                            }
                            if (queryTerms.matchedTitles().contains(seg.getTerm())) {
                                matchedTitles.add(seg.getTerm());
                            }
                            if (queryTerms.matchedLocations().contains(seg.getTerm())) {
                                matchedLocations.add(seg.getTerm());
                            }
                        }
                    }
                }
            }

            if (!matchedInField.isEmpty()) {
                fieldMatches.put(fieldName, matchedInField.stream().distinct().collect(Collectors.toList()));
            }
        }

        int totalMatches = allSnippets.stream().mapToInt(SearchResultSnippetDto::getMatchCount).sum();

        StringBuilder summary = new StringBuilder();
        if (totalMatches > 0) {
            summary.append("Matched ").append(matchedPositiveTerms.size()).append(" search term(s) (")
                    .append(String.join(", ", matchedPositiveTerms))
                    .append(") across ")
                    .append(fieldMatches.keySet().size()).append(" field(s) [")
                    .append(String.join(", ", fieldMatches.keySet()))
                    .append("].");
        } else {
            summary.append("No active query terms matched the provided content.");
        }

        return HighlightEvidenceDto.builder()
                .resultId(resultId)
                .matchedKeywords(new ArrayList<>(matchedPositiveTerms))
                .matchedPhrases(new ArrayList<>(matchedPhrases))
                .matchedSkills(new ArrayList<>(matchedSkills))
                .matchedTitles(new ArrayList<>(matchedTitles))
                .matchedLocations(new ArrayList<>(matchedLocations))
                .snippets(allSnippets)
                .fieldMatches(fieldMatches)
                .totalMatchCount(totalMatches)
                .evidenceSummary(summary.toString())
                .build();
    }

    private boolean isAuthorizedRecruiter(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream().anyMatch(a -> {
            String auth = a.getAuthority();
            return "ROLE_RECRUITER".equals(auth) || "ROLE_COMPANY_ADMIN".equals(auth) ||
                    "ROLE_ADMIN".equals(auth) || "ROLE_SUPER_ADMIN".equals(auth);
        });
    }
}
