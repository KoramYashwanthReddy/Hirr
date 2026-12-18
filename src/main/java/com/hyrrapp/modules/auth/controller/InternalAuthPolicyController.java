package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.sso.service.EnterpriseSsoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Narrow internal policy contract used by the identity writer before OAuth authentication. */
@RestController
@RequestMapping("/internal/v1/auth/policy")
@RequiredArgsConstructor
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
public class InternalAuthPolicyController {
    private final EnterpriseSsoService enterpriseSsoService;

    @PostMapping("/sso-required")
    public ResponseEntity<ApiResponse<Boolean>> ssoRequired(@org.springframework.web.bind.annotation.RequestBody SsoPolicyRequest request) {
        if (request == null || request.email() == null || request.email().isBlank())
            throw new com.hyrrapp.common.exception.BadRequestException("Email is required for SSO policy evaluation");
        return ResponseEntity.ok(ApiResponse.success("Enterprise SSO policy evaluated",
                enterpriseSsoService.isSsoRequiredForEmail(request.email())));
    }
    public record SsoPolicyRequest(String email) {}
}
