package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideStatus;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideType;
import com.hyrrapp.modules.featureflag.service.CompanyOverrideService;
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
@RequestMapping({"/api/v1/system-roles/company-overrides", "/api/system-admin/company-overrides", "/api/super-admin/company-overrides"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminCompanyOverrideController {

    private final CompanyOverrideService companyOverrideService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CompanyOverrideResponse>>> getOverrides(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long featureFlagId,
            @RequestParam(required = false) Long environmentId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String overrideType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        CompanyOverrideStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = CompanyOverrideStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        CompanyOverrideType typeEnum = null;
        if (overrideType != null && !overrideType.isBlank() && !"ALL".equalsIgnoreCase(overrideType)) {
            try {
                typeEnum = CompanyOverrideType.valueOf(overrideType.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        PageResponse<CompanyOverrideResponse> result = companyOverrideService.getOverrides(
                companyId,
                featureFlagId,
                environmentId,
                typeEnum,
                statusEnum,
                search,
                pageable
        );

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyOverrideResponse>> createOverride(
            @Valid @RequestBody CreateCompanyOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        CompanyOverrideResponse created = companyOverrideService.createOverride(request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(created));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<CompanyOverrideStatsResponse>> getStats() {
        CompanyOverrideStatsResponse stats = companyOverrideService.getOverrideStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @GetMapping("/{overrideId}")
    public ResponseEntity<ApiResponse<CompanyOverrideResponse>> getOverrideById(
            @PathVariable Long overrideId
    ) {
        CompanyOverrideResponse response = companyOverrideService.getOverrideById(overrideId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{overrideId}")
    public ResponseEntity<ApiResponse<CompanyOverrideResponse>> updateOverride(
            @PathVariable Long overrideId,
            @Valid @RequestBody UpdateCompanyOverrideRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        CompanyOverrideResponse updated = companyOverrideService.updateOverride(overrideId, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @PostMapping("/{overrideId}/revoke")
    public ResponseEntity<ApiResponse<CompanyOverrideResponse>> revokeOverride(
            @PathVariable Long overrideId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long actorId = (currentUser != null) ? currentUser.getId() : 1L;
        String actorEmail = (currentUser != null) ? currentUser.getEmail() : "admin@hyrrapp.com";
        CompanyOverrideResponse revoked = companyOverrideService.revokeOverride(overrideId, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success(revoked));
    }

    @GetMapping("/{overrideId}/history")
    public ResponseEntity<ApiResponse<List<CompanyOverrideHistoryResponse>>> getHistory(
            @PathVariable Long overrideId
    ) {
        List<CompanyOverrideHistoryResponse> history = companyOverrideService.getOverrideHistory(overrideId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @GetMapping("/companies/{companyId}")
    public ResponseEntity<ApiResponse<List<CompanyOverrideResponse>>> getOverridesByCompany(
            @PathVariable Long companyId
    ) {
        List<CompanyOverrideResponse> overrides = companyOverrideService.getOverridesForCompany(companyId);
        return ResponseEntity.ok(ApiResponse.success(overrides));
    }

    @GetMapping("/companies/{companyId}/features/{featureKey}/effective")
    public ResponseEntity<ApiResponse<CompanyEffectiveFeatureResponse>> getEffectiveFeatureForCompany(
            @PathVariable Long companyId,
            @PathVariable String featureKey
    ) {
        CompanyEffectiveFeatureResponse effective = companyOverrideService.getEffectiveEvaluationForCompany(companyId, featureKey);
        return ResponseEntity.ok(ApiResponse.success(effective));
    }
}
