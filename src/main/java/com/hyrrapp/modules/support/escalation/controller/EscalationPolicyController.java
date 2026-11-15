package com.hyrrapp.modules.support.escalation.controller;

import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;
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
@RequestMapping("/api/v1/support/escalations/policies")
@RequiredArgsConstructor
public class EscalationPolicyController {

    private final EscalationPolicyService escalationPolicyService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalationPolicies()")
    public ResponseEntity<List<EscalationPolicyDto>> listPolicies(
            @RequestParam(required = false) SlaPolicyScope scope,
            @RequestParam(required = false) SlaPolicyStatus status,
            @RequestParam(required = false) String companyId) {
        return ResponseEntity.ok(escalationPolicyService.listPolicies(scope, status, companyId));
    }

    @GetMapping("/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalationPolicies()")
    public ResponseEntity<EscalationPolicyDto> getPolicy(@PathVariable String policyId) {
        return escalationPolicyService.getPolicyById(policyId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageEscalationPolicies()")
    public ResponseEntity<EscalationPolicyDto> createPolicy(
            @Valid @RequestBody CreateEscalationPolicyRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "ADMIN";
        EscalationPolicyDto created = escalationPolicyService.createPolicy(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{policyId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageEscalationPolicies()")
    public ResponseEntity<EscalationPolicyDto> updatePolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateEscalationPolicyRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "ADMIN";
        return ResponseEntity.ok(escalationPolicyService.updatePolicy(policyId, request, actor));
    }

    @PostMapping("/{policyId}/validate")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalationPolicies()")
    public ResponseEntity<EscalationPolicyValidationResultDto> validatePolicy(@PathVariable String policyId) {
        return ResponseEntity.ok(escalationPolicyService.validatePolicy(policyId));
    }

    @PostMapping("/{policyId}/activate")
    @PreAuthorize("@supportSecurityEvaluator.canManageEscalationPolicies()")
    public ResponseEntity<EscalationPolicyDto> activatePolicy(
            @PathVariable String policyId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "ADMIN";
        return ResponseEntity.ok(escalationPolicyService.activatePolicy(policyId, actor));
    }

    @PostMapping("/{policyId}/deactivate")
    @PreAuthorize("@supportSecurityEvaluator.canManageEscalationPolicies()")
    public ResponseEntity<EscalationPolicyDto> deactivatePolicy(
            @PathVariable String policyId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "ADMIN";
        return ResponseEntity.ok(escalationPolicyService.deactivatePolicy(policyId, actor));
    }
}

