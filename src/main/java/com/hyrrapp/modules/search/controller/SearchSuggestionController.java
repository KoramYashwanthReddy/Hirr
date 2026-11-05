package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionDtos.*;
import com.hyrrapp.modules.search.suggestion.SearchSuggestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for HUSP Module 76 — Intelligent Search Suggestions and Query Assistance.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/suggestions")
@RequiredArgsConstructor
public class SearchSuggestionController {

    private final SearchSuggestionService suggestionService;

    @GetMapping("/query")
    public ResponseEntity<ApiResponse<SearchSuggestionResponse>> getSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false, defaultValue = "JOB") String domain,
            @RequestParam(required = false, defaultValue = "10") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.debug("Fetching search suggestions for query='{}', category='{}', domain='{}', user={}",
                query, category, domain, userPrincipal != null ? userPrincipal.getId() : "anonymous");
        SearchSuggestionResponse response = suggestionService.getSuggestions(query, category, domain, limit, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getSkillSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> skills = suggestionService.getSkillSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success(skills));
    }

    @GetMapping("/titles")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getJobTitleSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> titles = suggestionService.getJobTitleSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success(titles));
    }

    @GetMapping("/locations")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getLocationSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "10") int limit
    ) {
        List<SearchSuggestionItemDto> locations = suggestionService.getLocationSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.success(locations));
    }

    @GetMapping("/filters")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getFilterSuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "JOB") String domain,
            @RequestParam(required = false, defaultValue = "5") int limit
    ) {
        List<SearchSuggestionItemDto> filters = suggestionService.getFilterSuggestions(query, domain, limit);
        return ResponseEntity.ok(ApiResponse.success(filters));
    }

    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<SearchSuggestionItemDto>>> getRecentQuerySuggestions(
            @RequestParam(required = false, defaultValue = "") String query,
            @RequestParam(required = false, defaultValue = "5") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<SearchSuggestionItemDto> recent = suggestionService.getRecentQuerySuggestions(query, limit, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success(recent));
    }

    @PostMapping("/boolean-assistance")
    public ResponseEntity<ApiResponse<BooleanAssistanceResponse>> getBooleanAssistance(
            @RequestBody BooleanAssistanceRequest request
    ) {
        BooleanAssistanceResponse assistance = suggestionService.getBooleanAssistance(request);
        return ResponseEntity.ok(ApiResponse.success(assistance));
    }

    @PostMapping("/nlp-assistance")
    public ResponseEntity<ApiResponse<NlpAssistanceResponse>> getNlpAssistance(
            @RequestBody NlpAssistanceRequest request
    ) {
        NlpAssistanceResponse assistance = suggestionService.getNlpAssistance(request);
        return ResponseEntity.ok(ApiResponse.success(assistance));
    }

    @PostMapping("/contextual")
    public ResponseEntity<ApiResponse<ContextualSuggestionResponse>> getContextualSuggestions(
            @RequestBody ContextualSuggestionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        ContextualSuggestionResponse response = suggestionService.getContextualSuggestions(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}

