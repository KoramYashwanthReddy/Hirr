package com.hyrrapp.modules.support.selfservice.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.service.TroubleshootingService;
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
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/self-service")
@RequiredArgsConstructor
public class TroubleshootingAdminController {

    private final TroubleshootingService troubleshootingService;

    @GetMapping("/flows")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<Page<TroubleshootingFlowDto>> listAdminFlows(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String lifecycleState,
            @RequestParam(required = false) String context,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("updatedAt").descending());
        return ResponseEntity.ok(troubleshootingService.listAdminFlows(query, lifecycleState, context, pageable));
    }

    @GetMapping("/flows/{flowId}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<TroubleshootingFlowDto> getAdminFlow(@PathVariable String flowId) {
        return ResponseEntity.ok(troubleshootingService.getAdminFlow(flowId));
    }

    @PostMapping("/flows")
    @PreAuthorize("@supportSecurity.canManageTroubleshootingFlows()")
    public ResponseEntity<TroubleshootingFlowDto> createFlow(
            @Valid @RequestBody CreateTroubleshootingFlowRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        TroubleshootingFlowDto created = troubleshootingService.createFlow(request, actorName);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/flows/{flowId}")
    @PreAuthorize("@supportSecurity.canManageTroubleshootingFlows()")
    public ResponseEntity<TroubleshootingFlowDto> updateFlow(
            @PathVariable String flowId,
            @Valid @RequestBody UpdateTroubleshootingFlowRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(troubleshootingService.updateFlow(flowId, request, actorName));
    }

    @PostMapping("/flows/{flowId}/validate")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<TroubleshootingValidationResultDto> validateFlow(@PathVariable String flowId) {
        return ResponseEntity.ok(troubleshootingService.validateFlow(flowId));
    }

    @PostMapping("/flows/{flowId}/publish")
    @PreAuthorize("@supportSecurity.canManageTroubleshootingFlows()")
    public ResponseEntity<TroubleshootingFlowDto> publishFlow(
            @PathVariable String flowId,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(troubleshootingService.publishFlow(flowId, actorName));
    }

    @PostMapping("/flows/{flowId}/archive")
    @PreAuthorize("@supportSecurity.canManageTroubleshootingFlows()")
    public ResponseEntity<TroubleshootingFlowDto> archiveFlow(
            @PathVariable String flowId,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(troubleshootingService.archiveFlow(flowId, actorName));
    }

    @GetMapping("/metrics/deflection")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<SupportDeflectionMetricsDto> getDeflectionMetrics() {
        return ResponseEntity.ok(troubleshootingService.getDeflectionMetrics());
    }

    private String resolveActorName(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return up.getEmail() != null ? up.getEmail() : up.getUsername();
        }
        return "admin-user";
    }
}

