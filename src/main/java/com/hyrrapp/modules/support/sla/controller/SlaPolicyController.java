package com.hyrrapp.modules.support.sla.controller;

import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.service.SlaPolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/sla")
@RequiredArgsConstructor
public class SlaPolicyController {

    private final SlaPolicyService slaPolicyService;

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<List<SlaPolicyDto>> listPolicies(
            @RequestParam(required = false) SlaPolicyStatus status,
            @RequestParam(required = false) SlaPolicyScope scope,
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(slaPolicyService.listPolicies(status, scope, tenantId, page, size));
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<SlaPolicyDto> getPolicyById(@PathVariable String policyId) {
        return slaPolicyService.getPolicyById(policyId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")
    public ResponseEntity<SlaPolicyDto> createPolicy(
            @RequestBody CreateSlaPolicyRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_ADMIN";
        SlaPolicyDto created = slaPolicyService.createPolicy(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/policies/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")
    public ResponseEntity<SlaPolicyDto> updatePolicy(
            @PathVariable String policyId,
            @RequestBody UpdateSlaPolicyRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_ADMIN";
        return ResponseEntity.ok(slaPolicyService.updatePolicy(policyId, request, actor));
    }

    @PostMapping("/policies/{policyId}/validate")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<SlaPolicyValidationResultDto> validatePolicy(@PathVariable String policyId) {
        return ResponseEntity.ok(slaPolicyService.validatePolicy(policyId));
    }

    @PostMapping("/policies/{policyId}/activate")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")
    public ResponseEntity<SlaPolicyDto> activatePolicy(
            @PathVariable String policyId,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_ADMIN";
        return ResponseEntity.ok(slaPolicyService.activatePolicy(policyId, actor));
    }

    @PostMapping("/policies/{policyId}/deactivate")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")
    public ResponseEntity<SlaPolicyDto> deactivatePolicy(
            @PathVariable String policyId,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_ADMIN";
        return ResponseEntity.ok(slaPolicyService.deactivatePolicy(policyId, actor));
    }

    @GetMapping("/policies/{policyId}/versions")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<List<SlaPolicyVersionDto>> getPolicyVersions(@PathVariable String policyId) {
        return ResponseEntity.ok(slaPolicyService.getPolicyVersions(policyId));
    }

    @PostMapping("/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<SlaPolicyResolutionResultDto> resolvePolicy(
            @RequestBody SlaPolicyResolutionRequest request) {
        return ResponseEntity.ok(slaPolicyService.resolvePolicy(request));
    }

    @GetMapping("/tickets/{ticketReference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<TicketSlaAssignmentDto> getTicketSlaAssignment(@PathVariable String ticketReference) {
        return slaPolicyService.getTicketSlaAssignment(ticketReference)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/tickets/{ticketReference}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaPolicies()")
    public ResponseEntity<TicketSlaAssignmentDto> assignSlaToTicket(
            @PathVariable String ticketReference,
            @RequestBody(required = false) SlaPolicyResolutionRequest context) {
        return ResponseEntity.ok(slaPolicyService.assignSlaToTicket(ticketReference, context));
    }
}

