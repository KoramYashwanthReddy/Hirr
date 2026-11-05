package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.context.*;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Context-Aware Search Query Understanding and Interpretation (Module 64).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/context")
@RequiredArgsConstructor
public class SearchContextController {

    private final SearchContextService searchContextService;

    /**
     * Interprets a search query or refinement against active session context, providing previews and explanations.
     */
    @PostMapping("/interpret")
    public ResponseEntity<ApiResponse<ContextualPreviewDto>> interpret(
            @RequestBody ContextualInterpretationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        ContextualPreviewDto preview = searchContextService.interpret(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Context interpreted successfully", preview));
    }

    /**
     * Interprets and executes the contextual search query in one step.
     */
    @PostMapping("/execute")
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> execute(
            @RequestBody ContextualInterpretationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        GlobalSearchResponse response = searchContextService.execute(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Contextual search executed successfully", response));
    }

    /**
     * Retrieves the active search context for a session.
     */
    @GetMapping("/session")
    public ResponseEntity<ApiResponse<SearchContextStateDto>> getSessionContext(
            @RequestParam(name = "sessionId") String sessionId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        return searchContextService.getActiveContext(sessionId, principal)
                .map(ctx -> ResponseEntity.ok(ApiResponse.success("Active session context retrieved", ctx)))
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.success("No active session context found", null)));
    }

    /**
     * Resets active search context for a session.
     */
    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<SearchContextStateDto>> resetSessionContext(
            @RequestParam(name = "sessionId") String sessionId,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        SearchContextStateDto reset = searchContextService.resetContext(sessionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Session context reset successfully", reset));
    }

    /**
     * Restores search context to an earlier snapshot in session history.
     */
    @PostMapping("/restore")
    public ResponseEntity<ApiResponse<ContextualPreviewDto>> restoreContext(
            @RequestParam(name = "sessionId") String sessionId,
            @RequestParam(name = "targetVersion", required = false) Integer targetVersion,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        ContextualPreviewDto restored = searchContextService.restoreContext(sessionId, targetVersion, principal);
        return ResponseEntity.ok(ApiResponse.success("Session context restored successfully", restored));
    }

    /**
     * Removes an individual condition from the active search context.
     */
    @DeleteMapping("/conditions")
    public ResponseEntity<ApiResponse<ContextualPreviewDto>> removeCondition(
            @RequestParam(name = "sessionId") String sessionId,
            @RequestParam(name = "conditionType") String conditionType,
            @RequestParam(name = "conditionValue") String conditionValue,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        ContextualPreviewDto updated = searchContextService.removeCondition(sessionId, conditionType, conditionValue, principal);
        return ResponseEntity.ok(ApiResponse.success("Condition removed from search context", updated));
    }
}

