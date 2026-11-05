package com.hyrrapp.search.highlight;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.highlight.SearchHighlightDtos.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization in Search Microservice.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/highlighting")
@RequiredArgsConstructor
public class SearchHighlightServiceController {

    private final SearchHighlightService highlightService;

    @PostMapping("/snippets")
    public ResponseEntity<ApiResponse<HighlightEvidenceDto>> generateHighlights(
            @RequestBody HighlightRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.debug("Generating search result highlights in Search Service for query='{}', domain='{}', user={}",
                request != null ? request.getQuery() : "",
                request != null ? request.getDomain() : "",
                principal != null ? principal.getId() : "anonymous");
        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Search highlights generated successfully", evidence));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<HighlightBatchResponse>> generateBatchHighlights(
            @RequestBody HighlightBatchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.debug("Generating batch search result highlights in Search Service for query='{}', itemsCount={}",
                request != null ? request.getQuery() : "",
                request != null && request.getItems() != null ? request.getItems().size() : 0);
        HighlightBatchResponse response = highlightService.generateBatchHighlights(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Batch search highlights generated successfully", response));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<SearchHighlightConfig>> getConfiguration(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchHighlightConfig config = highlightService.getConfiguration(principal);
        return ResponseEntity.ok(ApiResponse.success("Search highlight configuration retrieved successfully", config));
    }
}

