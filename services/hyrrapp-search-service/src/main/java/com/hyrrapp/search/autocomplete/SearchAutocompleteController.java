package com.hyrrapp.search.autocomplete;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST API controller for HUSP Search Autocomplete and Typeahead (Module 32).
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET /api/v1/search/autocomplete} — Retrieves instant prefix suggestions across authorized domains.</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/autocomplete")
@RequiredArgsConstructor
public class SearchAutocompleteController {

    private final SearchAutocompleteEngine autocompleteEngine;

    /**
     * Executes fast typeahead prefix retrieval.
     *
     * @param q         raw search query prefix (alias 1)
     * @param query     raw search query prefix (alias 2)
     * @param domain    optional domain filter code (e.g. "job", "company", "candidate", "document")
     * @param limit     bounded maximum suggestions to return (default 10, max 25)
     * @param principal authenticated caller principal (resolved from JWT; null for anonymous)
     * @return standardized {@link ApiResponse} containing {@link AutocompleteResponse}
     */
    @GetMapping
    public ResponseEntity<ApiResponse<AutocompleteResponse>> autocomplete(
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "query") String query,
            @RequestParam(required = false, name = "domain") String domain,
            @RequestParam(required = false, name = "limit") Integer limit,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        String searchTerm = (q != null && !q.isBlank()) ? q : query;
        log.debug("Received autocomplete request: query='{}', domain='{}', limit={}", searchTerm, domain, limit);

        AutocompleteResponse response = autocompleteEngine.autocomplete(searchTerm, domain, limit, principal);
        return ResponseEntity.ok(ApiResponse.success("Autocomplete suggestions retrieved successfully", response));
    }
}

