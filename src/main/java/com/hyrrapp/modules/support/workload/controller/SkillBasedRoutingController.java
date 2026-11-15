package com.hyrrapp.modules.support.workload.controller;

import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.SkillBasedRoutingService;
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
@RequestMapping("/api/v1/support/routing")
@RequiredArgsConstructor
public class SkillBasedRoutingController {

    private final SkillBasedRoutingService routingService;

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<RoutingPolicyDto>> listPolicies(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String queueId,
            @RequestParam(required = false) Boolean activeOnly,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(routingService.listPolicies(departmentId, queueId, activeOnly, companyScope));
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<RoutingPolicyDto> getPolicyById(@PathVariable String policyId) {
        return routingService.getPolicyById(policyId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurity.canManageCapacityAndRouting()")
    public ResponseEntity<RoutingPolicyDto> createPolicy(
            @Valid @RequestBody CreateRoutingPolicyRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        RoutingPolicyDto created = routingService.createPolicy(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurity.canManageCapacityAndRouting()")
    public ResponseEntity<RoutingPolicyDto> updatePolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateRoutingPolicyRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return routingService.updatePolicy(policyId, request, actor)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/policies/{policyId}/status")
    @PreAuthorize("@supportSecurity.canManageCapacityAndRouting()")
    public ResponseEntity<RoutingPolicyDto> updatePolicyStatus(
            @PathVariable String policyId,
            @RequestBody RoutingPolicyStatusRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return routingService.updatePolicyStatus(policyId, request.isActive(), actor)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/skill-coverage")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<SkillCoverageReportDto>> getSkillCoverage(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(routingService.getSkillCoverage(companyScope));
    }

    @PostMapping("/preview")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<RoutingPreviewResultDto> previewRouting(
            @Valid @RequestBody RoutingPreviewRequest request,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(routingService.previewRouting(request, companyScope));
    }

    @PostMapping("/tickets/{ticketReference}/route")
    @PreAuthorize("@supportSecurity.canManageCapacityAndRouting()")
    public ResponseEntity<ExecuteRoutingResultDto> executeRouting(
            @PathVariable String ticketReference,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        ExecuteRoutingResultDto result = routingService.executeRouting(ticketReference, actor, companyScope);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/decisions")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<RoutingDecisionRecordDto>> getRoutingDecisions(
            @RequestParam(required = false) String ticketReference,
            @RequestParam(required = false) String outcome,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(routingService.getRoutingDecisions(ticketReference, outcome, page, size));
    }
}

