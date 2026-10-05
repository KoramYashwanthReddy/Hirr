package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.search.dto.GlobalSearchResponse;
import com.hyrrapp.modules.search.service.GlobalSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/search")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class GlobalSearchController {

    private final GlobalSearchService globalSearchService;

    @GetMapping({"/global", "/admin", "/query"})
    public ResponseEntity<ApiResponse<GlobalSearchResponse>> searchGlobal(
            @RequestParam(required = false, defaultValue = "", name = "query") String query,
            @RequestParam(required = false, defaultValue = "", name = "q") String q,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false, defaultValue = "50") int limit) {
        String searchTerm = (query != null && !query.isBlank()) ? query : q;
        GlobalSearchResponse response = globalSearchService.searchGlobal(searchTerm, category, limit);
        return ResponseEntity.ok(ApiResponse.success("Global search results retrieved successfully", response));
    }
}
