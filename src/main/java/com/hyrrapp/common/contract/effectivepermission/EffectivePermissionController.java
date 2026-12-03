package com.hyrrapp.common.contract.effectivepermission;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.hyrrapp.common.contract.effectivepermission.EffectivePermissionModels.*;

@RestController
@RequestMapping("/api/v1/effective-permissions")
@RequiredArgsConstructor
public class EffectivePermissionController {
    private final EffectivePermissionService service;

    @PostMapping("/resolve")
    public ResponseEntity<ApiResponse<Resolution>> resolve(@Valid @RequestBody AuthorizationRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Effective permission contributions resolved", service.resolve(request, actor)));
    }

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<Decision>> evaluate(@Valid @RequestBody AuthorizationRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Authorization decision evaluated", service.evaluate(request, actor)));
    }

    @PostMapping("/shadow-evaluate")
    public ResponseEntity<ApiResponse<Decision>> shadowEvaluate(@Valid @RequestBody AuthorizationRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        AuthorizationRequest shadow = new AuthorizationRequest(request.requestId(), request.principalId(), request.tenantId(), request.permission(), request.scopeType(), request.scopeId(), request.resourceType(), request.resourceId(), request.correlationId(), EvaluationMode.SHADOW_EVALUATION, request.existingDecision(), request.contractVersion());
        return ResponseEntity.ok(ApiResponse.success("Shadow authorization decision evaluated", service.evaluate(shadow, actor)));
    }
}
