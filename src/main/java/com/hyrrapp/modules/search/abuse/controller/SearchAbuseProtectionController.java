package com.hyrrapp.modules.search.abuse.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.abuse.dto.SearchAbuseDtos.*;
import com.hyrrapp.modules.search.abuse.service.SearchAbuseProtectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for HUSP Module 84: Search Abuse Detection and Intelligent Query Protection.
 * Provides security operations and governance APIs for search rate limiting,
 * scraping detection, query complexity gating, and administrative restrictions.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/search/abuse", "/api/v1/search/admin/abuse", "/api/v1/search/governance/abuse"})
@RequiredArgsConstructor
public class SearchAbuseProtectionController {

    private final SearchAbuseProtectionService abuseService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<SearchAbuseOverviewDto>> getAbuseOverview(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        log.info("Search abuse overview requested by user [{}]", userPrincipal != null ? userPrincipal.getId() : "anon");
        SearchAbuseOverviewDto overview = abuseService.getAbuseOverview();
        return ResponseEntity.ok(ApiResponse.success("Search abuse overview retrieved successfully", overview));
    }

    @GetMapping("/incidents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<SearchSecurityIncidentDto>>> getIncidents(
            @RequestParam(required = false) SearchAbuseCategory category,
            @RequestParam(required = false) SearchAbuseRiskLevel riskLevel,
            @RequestParam(defaultValue = "50") int limit,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<SearchSecurityIncidentDto> incidents = abuseService.getIncidents(category, riskLevel, limit);
        return ResponseEntity.ok(ApiResponse.success("Search security incidents retrieved successfully", incidents));
    }

    @GetMapping("/restrictions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<SearchRestrictionDto>>> getActiveRestrictions(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        List<SearchRestrictionDto> restrictions = abuseService.getActiveRestrictions();
        return ResponseEntity.ok(ApiResponse.success("Active search restrictions retrieved successfully", restrictions));
    }

    @PostMapping("/restrictions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<SearchRestrictionDto>> createRestriction(
            @RequestBody CreateRestrictionRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        String operator = userPrincipal != null ? userPrincipal.getUsername() : "admin";
        SearchRestrictionDto created = abuseService.createRestriction(request, operator);
        return ResponseEntity.ok(ApiResponse.success("Search restriction created successfully", created));
    }

    @DeleteMapping("/restrictions/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Boolean>> releaseRestriction(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        String operator = userPrincipal != null ? userPrincipal.getUsername() : "admin";
        boolean released = abuseService.releaseRestriction(id, operator);
        return ResponseEntity.ok(ApiResponse.success("Search restriction released successfully", released));
    }

    @PostMapping("/validate-query")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<QuerySecurityValidationResultDto>> validateQuery(
            @RequestBody QuerySecurityValidationRequestDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        if (userPrincipal != null && (request.getActorId() == null || request.getActorId().isBlank())) {
            request.setActorId(String.valueOf(userPrincipal.getId()));
        }
        QuerySecurityValidationResultDto result = abuseService.validateQuerySecurity(request);
        return ResponseEntity.ok(ApiResponse.success("Query security validation completed", result));
    }

    @GetMapping("/config")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<SearchAbuseRuleConfigDto>> getRuleConfig(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchAbuseRuleConfigDto config = abuseService.getRuleConfig();
        return ResponseEntity.ok(ApiResponse.success("Search abuse protection rules retrieved successfully", config));
    }

    @PutMapping("/config")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<SearchAbuseRuleConfigDto>> updateRuleConfig(
            @RequestBody SearchAbuseRuleConfigDto newConfig,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        SearchAbuseRuleConfigDto updated = abuseService.updateRuleConfig(newConfig);
        return ResponseEntity.ok(ApiResponse.success("Search abuse protection rules updated successfully", updated));
    }
}

