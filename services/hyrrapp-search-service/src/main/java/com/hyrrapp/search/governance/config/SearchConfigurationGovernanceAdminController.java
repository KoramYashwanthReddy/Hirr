package com.hyrrapp.search.governance.config;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Privileged administrative controller for HUSP search configuration and relevance governance (Module 57).
 * <p>
 * Accessible strictly to platform administrators (ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN).
 * All tenant-level users, recruiters, interviewers, and public callers are denied.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/configuration")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchConfigurationGovernanceAdminController {

    private final SearchConfigurationGovernanceService governanceService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<List<SearchConfigItemDto>>> getCatalog() {
        List<SearchConfigItemDto> catalog = governanceService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Search configuration catalog retrieved successfully", catalog));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<SearchCentralizedConfigSnapshot>> getActiveSnapshot() {
        SearchCentralizedConfigSnapshot snapshot = governanceService.getActiveSnapshot();
        return ResponseEntity.ok(ApiResponse.success("Active search configuration snapshot retrieved successfully", snapshot));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<SearchConfigValidationResult>> validateUpdate(
            @RequestBody UpdateSearchConfigRequest request) {
        SearchConfigValidationResult result = governanceService.validateConfiguration(request);
        return ResponseEntity.ok(ApiResponse.success("Configuration validation completed", result));
    }

    @PutMapping("/update")
    public ResponseEntity<ApiResponse<SearchCentralizedConfigSnapshot>> updateConfiguration(
            @AuthenticationPrincipal SearchPrincipal principal,
            @RequestBody UpdateSearchConfigRequest request) {
        String actor = principal != null && principal.getEmail() != null ? principal.getEmail() : "admin@hyrrapp.internal";
        SearchCentralizedConfigSnapshot updated = governanceService.updateConfiguration(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Search configuration updated successfully", updated));
    }

    @PostMapping("/rollback/{targetVersion}")
    public ResponseEntity<ApiResponse<SearchCentralizedConfigSnapshot>> rollbackConfiguration(
            @AuthenticationPrincipal SearchPrincipal principal,
            @PathVariable long targetVersion) {
        String actor = principal != null && principal.getEmail() != null ? principal.getEmail() : "admin@hyrrapp.internal";
        SearchCentralizedConfigSnapshot restored = governanceService.rollbackConfiguration(targetVersion, actor);
        return ResponseEntity.ok(ApiResponse.success("Search configuration rolled back successfully", restored));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<SearchConfigVersionRecord>>> getHistory() {
        List<SearchConfigVersionRecord> history = governanceService.getVersionHistory();
        return ResponseEntity.ok(ApiResponse.success("Search configuration version history retrieved successfully", history));
    }
}

