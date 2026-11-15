package com.hyrrapp.modules.support.manager.controller;

import com.hyrrapp.modules.support.manager.dto.*;
import com.hyrrapp.modules.support.manager.service.SupportManagerDashboardService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/manager")
@RequiredArgsConstructor
public class SupportManagerDashboardController {

    private final SupportManagerDashboardService managerDashboardService;

    @GetMapping("/dashboard/summary")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<SupportManagerDashboardSummaryDto> getDashboardSummary(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(managerDashboardService.getDashboardSummary(companyScope));
    }

    @GetMapping("/teams/overview")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<List<TeamOperationalSummaryDto>> getTeamsOverview(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(managerDashboardService.getTeamsOverview(departmentId, companyScope));
    }

    @GetMapping("/queues/overview")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<List<QueueOperationalSummaryDto>> getQueuesOverview(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(managerDashboardService.getQueuesOverview(departmentId, companyScope));
    }

    @GetMapping("/attention")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<List<ManagerAttentionItemDto>> getAttentionItems(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) AttentionItemType itemType,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(managerDashboardService.getAttentionItems(departmentId, priority, itemType, companyScope));
    }

    @GetMapping("/activity")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<List<OperationalActivityEventDto>> getRecentOperationalActivity(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(managerDashboardService.getRecentOperationalActivity(limit, companyScope));
    }

    @GetMapping("/thresholds")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<ManagerAlertThresholdDto> getAlertThresholds(
            @RequestParam(defaultValue = "GLOBAL") String scopeType,
            @RequestParam(defaultValue = "GLOBAL") String scopeId) {
        return ResponseEntity.ok(managerDashboardService.getAlertThresholds(scopeType, scopeId));
    }

    @PutMapping("/thresholds")
    @PreAuthorize("@supportSecurity.canManageManagerWorkspace()")
    public ResponseEntity<ManagerAlertThresholdDto> updateAlertThresholds(
            @RequestParam(defaultValue = "GLOBAL") String scopeType,
            @RequestParam(defaultValue = "GLOBAL") String scopeId,
            @Valid @RequestBody UpdateManagerThresholdRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return ResponseEntity.ok(managerDashboardService.updateAlertThresholds(scopeType, scopeId, request, actingAdmin));
    }

    @GetMapping("/views")
    @PreAuthorize("@supportSecurity.canViewManagerDashboard()")
    public ResponseEntity<List<ManagerSavedViewDto>> getSavedViews(Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        return ResponseEntity.ok(managerDashboardService.getSavedViews(managerUserId));
    }

    @PostMapping("/views")
    @PreAuthorize("@supportSecurity.canManageManagerWorkspace()")
    public ResponseEntity<ManagerSavedViewDto> createSavedView(
            @Valid @RequestBody CreateManagerSavedViewRequest request,
            Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        ManagerSavedViewDto created = managerDashboardService.createSavedView(managerUserId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/views/{viewId}")
    @PreAuthorize("@supportSecurity.canManageManagerWorkspace()")
    public ResponseEntity<Void> deleteSavedView(
            @PathVariable String viewId,
            Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        managerDashboardService.deleteSavedView(viewId, managerUserId);
        return ResponseEntity.noContent().build();
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return 1L;
    }
}
