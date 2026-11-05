package com.hyrrapp.search.ranking.config;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Privileged Administrative Controller for HUSP Search Ranking Configuration and Feature Management (Module 30).
 *
 * <p>Protected by Spring Security: requires {@code ROLE_ADMIN}, {@code ROLE_SUPERADMIN}, or {@code ROLE_SUPER_ADMIN}.
 * All configuration mutations and flag toggles are validated, applied atomically, and audit-logged.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/ranking")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchRankingAdminController {

    private final SearchRankingConfigurationService configurationService;

    /**
     * Inspect current effective ranking configuration and feature flag snapshot.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<RankingConfigurationSnapshotDto>> getConfiguration() {
        RankingConfigurationSnapshotDto snapshot = configurationService.getSnapshot();
        return ResponseEntity.ok(ApiResponse.success("Ranking configuration snapshot retrieved successfully", snapshot));
    }

    /**
     * Update ranking configuration parameters atomically with strict validation and audit logging.
     */
    @PutMapping("/config")
    public ResponseEntity<ApiResponse<RankingConfigurationSnapshotDto>> updateConfiguration(
            @Valid @RequestBody RankingConfigurationUpdateCommand command,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received ranking configuration update request from actor: {}", actor);
        RankingConfigurationSnapshotDto updated = configurationService.updateConfiguration(command, actor);
        return ResponseEntity.ok(ApiResponse.success("Ranking configuration updated successfully", updated));
    }

    /**
     * Inspect all HUSP ranking feature flag states.
     */
    @GetMapping("/feature-flags")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> getFeatureFlags() {
        Map<String, Boolean> flags = configurationService.getFeatureFlags();
        return ResponseEntity.ok(ApiResponse.success("Ranking feature flags retrieved successfully", flags));
    }

    /**
     * Toggle an individual ranking feature flag atomically.
     */
    @PutMapping("/feature-flags/{flagKey}")
    public ResponseEntity<ApiResponse<RankingConfigurationSnapshotDto>> toggleFeatureFlag(
            @PathVariable String flagKey,
            @Valid @RequestBody FeatureFlagToggleCommand command,
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received ranking feature flag toggle request: key={}, enabled={}, actor={}", flagKey, command.getEnabled(), actor);
        RankingConfigurationSnapshotDto updated = configurationService.toggleFeatureFlag(flagKey, command.getEnabled(), actor);
        return ResponseEntity.ok(ApiResponse.success("Ranking feature flag updated successfully", updated));
    }

    /**
     * Reset ranking configuration and feature flags back to Spring environment defaults.
     */
    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<RankingConfigurationSnapshotDto>> resetToDefaults(
            @AuthenticationPrincipal SearchPrincipal principal) {

        String actor = resolveActor(principal);
        log.info("Received ranking configuration reset request from actor: {}", actor);
        RankingConfigurationSnapshotDto reset = configurationService.resetToDefaults(actor);
        return ResponseEntity.ok(ApiResponse.success("Ranking configuration reset to defaults successfully", reset));
    }

    /**
     * Retrieve the recent ranking configuration audit log entries.
     */
    @GetMapping("/audit-log")
    public ResponseEntity<ApiResponse<List<SearchRankingAuditRecord>>> getAuditLog() {
        List<SearchRankingAuditRecord> auditLog = configurationService.getAuditLog();
        return ResponseEntity.ok(ApiResponse.success("Ranking configuration audit log retrieved successfully", auditLog));
    }

    private String resolveActor(SearchPrincipal principal) {
        if (principal != null) {
            if (principal.getEmail() != null && !principal.getEmail().isBlank()) {
                return principal.getEmail();
            }
            if (principal.getId() != null) {
                return "user-" + principal.getId();
            }
        }
        return "admin";
    }
}

