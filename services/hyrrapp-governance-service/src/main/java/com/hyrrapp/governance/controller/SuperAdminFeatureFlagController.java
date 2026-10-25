package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.*;
import com.hyrrapp.governance.service.FeatureFlagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/feature-flags")
@RequiredArgsConstructor
public class SuperAdminFeatureFlagController {

    private final FeatureFlagService featureFlagService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<Page<FeatureFlagDto>> listFeatureFlags(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String environment,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(featureFlagService.listFeatureFlags(category, status, environment, pageable));
    }

    @GetMapping("/{flagKey}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> getFeatureFlagByKey(@PathVariable String flagKey) {
        return ResponseEntity.ok(featureFlagService.getFeatureFlagByKey(flagKey));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> createFeatureFlag(
            @Valid @RequestBody CreateFeatureFlagRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "admin";
        FeatureFlagDto created = featureFlagService.createFeatureFlag(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{flagKey}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> updateFeatureFlag(
            @PathVariable String flagKey,
            @RequestBody UpdateFeatureFlagRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "admin";
        return ResponseEntity.ok(featureFlagService.updateFeatureFlag(flagKey, request, actor));
    }

    @PatchMapping("/{flagKey}/toggle")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> toggleFeatureFlag(
            @PathVariable String flagKey,
            @RequestParam boolean enabled,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "admin";
        return ResponseEntity.ok(featureFlagService.toggleFeatureFlag(flagKey, enabled, actor));
    }

    @PatchMapping("/{flagKey}/rollout")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> updateRolloutPercentage(
            @PathVariable String flagKey,
            @RequestParam int percentage,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "admin";
        return ResponseEntity.ok(featureFlagService.updateRolloutPercentage(flagKey, percentage, actor));
    }

    @DeleteMapping("/{flagKey}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<FeatureFlagDto> archiveFeatureFlag(
            @PathVariable String flagKey,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String actor = principal != null ? principal.getUsername() : "admin";
        return ResponseEntity.ok(featureFlagService.archiveFeatureFlag(flagKey, actor));
    }
}
