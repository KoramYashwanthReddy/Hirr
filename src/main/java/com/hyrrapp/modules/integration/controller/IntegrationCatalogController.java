package com.hyrrapp.modules.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.CatalogPageResponse;
import com.hyrrapp.modules.integration.dto.CategoryCountDto;
import com.hyrrapp.modules.integration.dto.ChangeProviderStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateProviderRequest;
import com.hyrrapp.modules.integration.dto.IntegrationProviderDto;
import com.hyrrapp.modules.integration.dto.UpdateProviderRequest;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import com.hyrrapp.modules.integration.service.IntegrationProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * REST controller for Module 05: Integration Catalog and Provider Registry.
 * Provides endpoints for searching, filtering, paginating, and viewing provider definitions,
 * as well as administrative operations for creating, updating, and transitioning lifecycle statuses.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/catalog")
@RequiredArgsConstructor
public class IntegrationCatalogController {

    private final IntegrationProviderService providerService;

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of("name", "providerId", "category", "status", "createdAt", "updatedAt");

    /**
     * Search and filter the integration catalog with server-side pagination.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<CatalogPageResponse<IntegrationProviderDto>>> getCatalog(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) IntegrationCategory category,
            @RequestParam(required = false) String providerType,
            @RequestParam(required = false) ProviderLifecycleStatus lifecycleStatus,
            @RequestParam(required = false) IntegrationAuthType authenticationMethod,
            @RequestParam(required = false) String capability,
            @RequestParam(required = false) IntegrationScope supportedScope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {

        validatePrincipal(principal);

        // Sanitize and bound pagination
        int sanitizedPage = Math.max(0, page);
        int sanitizedSize = Math.min(Math.max(1, size), 50); // Max 50 per page
        String validatedSortBy = ALLOWED_SORT_PROPERTIES.contains(sortBy) ? sortBy : "name";
        Sort.Direction direction = "DESC".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(sanitizedPage, sanitizedSize, Sort.by(direction, validatedSortBy));

        CatalogPageResponse<IntegrationProviderDto> response = providerService.getCatalog(
                principal,
                search,
                category,
                providerType,
                lifecycleStatus,
                authenticationMethod,
                capability,
                supportedScope,
                pageable
        );

        return ResponseEntity.ok(ApiResponse.success("Catalog retrieved successfully", response));
    }

    /**
     * Retrieve provider details by provider key.
     */
    @GetMapping("/{providerKey}")
    public ResponseEntity<ApiResponse<IntegrationProviderDto>> getProviderDetails(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerKey) {

        validatePrincipal(principal);
        IntegrationProviderDto provider = providerService.getProviderDetails(principal, providerKey);
        return ResponseEntity.ok(ApiResponse.success("Provider details retrieved successfully", provider));
    }

    /**
     * Retrieve categories and visible provider counts for faceted discovery.
     */
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryCountDto>>> getCategoriesWithCounts(
            @AuthenticationPrincipal UserPrincipal principal) {

        validatePrincipal(principal);
        List<CategoryCountDto> categories = providerService.getCategoriesWithCounts(principal);
        return ResponseEntity.ok(ApiResponse.success("Catalog categories retrieved successfully", categories));
    }

    /**
     * Create a new provider registry definition (Platform Admins only).
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<IntegrationProviderDto>> createProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateProviderRequest request) {

        validatePrincipal(principal);
        IntegrationProviderDto created = providerService.createProvider(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Integration provider created successfully", created));
    }

    /**
     * Update an existing provider registry definition (Platform Admins only).
     */
    @PutMapping("/{providerKey}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<IntegrationProviderDto>> updateProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerKey,
            @Valid @RequestBody UpdateProviderRequest request) {

        validatePrincipal(principal);
        IntegrationProviderDto updated = providerService.updateProvider(principal, providerKey, request);
        return ResponseEntity.ok(ApiResponse.success("Integration provider updated successfully", updated));
    }

    /**
     * Transition a provider's lifecycle status (Platform Admins only).
     */
    @PostMapping("/{providerKey}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<IntegrationProviderDto>> changeProviderStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String providerKey,
            @Valid @RequestBody ChangeProviderStatusRequest request) {

        validatePrincipal(principal);
        IntegrationProviderDto updated = providerService.changeProviderStatus(principal, providerKey, request);
        return ResponseEntity.ok(ApiResponse.success("Provider lifecycle status updated successfully", updated));
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Full authentication is required to access the integration catalog");
        }
    }
}
