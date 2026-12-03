package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import com.hyrrapp.modules.featureflag.service.FeatureDependencyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/system-roles/feature-dependencies", "/api/system-admin/feature-dependencies", "/api/super-admin/feature-dependencies"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureDependencyController {

    private final FeatureDependencyService dependencyService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<FeatureDependencyResponse>>> getDependencies(
            @RequestParam(required = false) Long dependentFlagId,
            @RequestParam(required = false) Long requiredFlagId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        DependencyStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = DependencyStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        PageResponse<FeatureDependencyResponse> result = dependencyService.getDependencies(
                dependentFlagId,
                requiredFlagId,
                statusEnum,
                search,
                pageable
        );

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FeatureDependencyResponse>> createDependency(
            @Valid @RequestBody CreateFeatureDependencyRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        FeatureDependencyResponse created = dependencyService.createDependency(request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(created));
    }

    @GetMapping({"/summary", "/stats"})
    public ResponseEntity<ApiResponse<FeatureDependencyStatsResponse>> getStats() {
        FeatureDependencyStatsResponse stats = dependencyService.getDependencyStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @GetMapping("/{dependencyId}")
    public ResponseEntity<ApiResponse<FeatureDependencyResponse>> getDependencyById(
            @PathVariable Long dependencyId
    ) {
        FeatureDependencyResponse response = dependencyService.getDependencyById(dependencyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{dependencyId}")
    public ResponseEntity<ApiResponse<FeatureDependencyResponse>> updateDependency(
            @PathVariable Long dependencyId,
            @Valid @RequestBody UpdateFeatureDependencyRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        FeatureDependencyResponse updated = dependencyService.updateDependency(dependencyId, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @PostMapping("/{dependencyId}/deactivate")
    public ResponseEntity<ApiResponse<FeatureDependencyResponse>> deactivateDependency(
            @PathVariable Long dependencyId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        FeatureDependencyResponse resp = dependencyService.deactivateDependency(dependencyId, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success(resp));
    }

    @DeleteMapping("/{dependencyId}")
    public ResponseEntity<ApiResponse<Void>> deactivateOrDeleteDependency(
            @PathVariable Long dependencyId,
            @RequestParam(defaultValue = "false") boolean permanent,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        if (permanent) {
            dependencyService.deleteDependency(dependencyId, actorId, actorEmail);
        } else {
            dependencyService.deactivateDependency(dependencyId, actorId, actorEmail);
        }
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<DependencyValidationResult>> validateDependency(
            @Valid @RequestBody ValidateDependencyRequest request
    ) {
        DependencyValidationResult result = dependencyService.validateDependency(
                request.getDependentFlagId(),
                request.getRequiredFlagId()
        );
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/features/{featureId}/dependencies")
    public ResponseEntity<ApiResponse<List<FeatureDependencyResponse>>> getDependenciesForFeature(
            @PathVariable Long featureId
    ) {
        List<FeatureDependencyResponse> deps = dependencyService.getDependenciesForFeature(featureId);
        return ResponseEntity.ok(ApiResponse.success(deps));
    }

    @GetMapping("/features/{featureId}/dependents")
    public ResponseEntity<ApiResponse<List<FeatureDependencyResponse>>> getDependentsForFeature(
            @PathVariable Long featureId
    ) {
        List<FeatureDependencyResponse> deps = dependencyService.getDependentsForFeature(featureId);
        return ResponseEntity.ok(ApiResponse.success(deps));
    }

    @GetMapping("/features/{featureId}/preview")
    public ResponseEntity<ApiResponse<DependencyEvaluationPreviewResponse>> previewDependencyEvaluation(
            @PathVariable Long featureId
    ) {
        DependencyEvaluationPreviewResponse preview = dependencyService.previewDependencyEvaluation(featureId);
        return ResponseEntity.ok(ApiResponse.success(preview));
    }

    @GetMapping("/{dependencyId}/history")
    public ResponseEntity<ApiResponse<List<FeatureDependencyHistoryResponse>>> getDependencyHistory(
            @PathVariable Long dependencyId
    ) {
        List<FeatureDependencyHistoryResponse> history = dependencyService.getDependencyHistory(dependencyId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
