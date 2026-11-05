package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.*;
import com.hyrrapp.modules.search.highlight.SearchHighlightService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/highlighting")
@RequiredArgsConstructor
public class SearchHighlightController {

    private final SearchHighlightService highlightService;

    @PostMapping("/snippets")
    public ResponseEntity<ApiResponse<HighlightEvidenceDto>> generateHighlights(
            @RequestBody HighlightRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Generating search result highlights for query='{}', domain='{}', user={}",
                request != null ? request.getQuery() : "",
                request != null ? request.getDomain() : "",
                userPrincipal != null ? userPrincipal.getId() : "anonymous");
        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search highlights generated successfully", evidence));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<HighlightBatchResponse>> generateBatchHighlights(
            @RequestBody HighlightBatchRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Generating batch search result highlights for query='{}', itemsCount={}",
                request != null ? request.getQuery() : "",
                request != null && request.getItems() != null ? request.getItems().size() : 0);
        HighlightBatchResponse response = highlightService.generateBatchHighlights(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Batch search highlights generated successfully", response));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<SearchHighlightConfig>> getConfiguration(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchHighlightConfig config = highlightService.getConfiguration(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Search highlight configuration retrieved successfully", config));
    }
}

