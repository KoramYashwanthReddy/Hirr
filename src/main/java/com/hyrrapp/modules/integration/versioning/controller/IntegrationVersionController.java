package com.hyrrapp.modules.integration.versioning.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.RollbackConfigRequest;
import com.hyrrapp.modules.integration.versioning.dto.ChangeImpactAnalysisDto;
import com.hyrrapp.modules.integration.versioning.dto.CreateVersionRequest;
import com.hyrrapp.modules.integration.versioning.dto.VersionComparisonResultDto;
import com.hyrrapp.modules.integration.versioning.dto.VersionDetailDto;
import com.hyrrapp.modules.integration.versioning.service.IntegrationChangeImpactAnalysisService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionComparisonService;
import com.hyrrapp.modules.integration.versioning.service.IntegrationVersionManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/environments/{envId}/versions")
@RequiredArgsConstructor
public class IntegrationVersionController {

    private final IntegrationVersionManagementService versionService;
    private final IntegrationVersionComparisonService comparisonService;
    private final IntegrationChangeImpactAnalysisService impactAnalysisService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<List<VersionDetailDto>> listVersions(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @RequestParam Long instanceId
    ) {
        return ResponseEntity.ok(versionService.getVersionHistory(principal, envId, instanceId));
    }

    @GetMapping("/{configId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<VersionDetailDto> getVersionDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        return ResponseEntity.ok(versionService.getVersionDetail(principal, envId, configId));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<VersionDetailDto> createVersionRevision(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @Valid @RequestBody CreateVersionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(versionService.createVersionRevision(principal, envId, request));
    }

    @PostMapping("/{configId}/activate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<VersionDetailDto> activateVersion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        return ResponseEntity.ok(versionService.activateVersion(principal, envId, configId));
    }

    @PostMapping("/rollback")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<VersionDetailDto> rollbackVersion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @RequestParam Long instanceId,
            @Valid @RequestBody RollbackConfigRequest request
    ) {
        return ResponseEntity.ok(versionService.rollbackVersion(principal, envId, instanceId, request));
    }

    @GetMapping("/compare")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<VersionComparisonResultDto> compareVersions(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @RequestParam Long sourceConfigId,
            @RequestParam Long targetConfigId
    ) {
        return ResponseEntity.ok(comparisonService.compareVersions(principal, sourceConfigId, targetConfigId));
    }

    @GetMapping("/{configId}/impact-analysis")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
    public ResponseEntity<ChangeImpactAnalysisDto> analyzeImpact(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long envId,
            @PathVariable Long configId
    ) {
        return ResponseEntity.ok(impactAnalysisService.analyzeImpact(principal, envId, configId));
    }
}
