package com.hyrrapp.modules.identity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.identity.dto.IdentityProviderDtos;
import com.hyrrapp.modules.identity.service.IdentityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/identity") @RequiredArgsConstructor
public class IdentityController {
    private final IdentityService service;

    @GetMapping("/providers")
    public ResponseEntity<ApiResponse<?>> providers() { return ResponseEntity.ok(ApiResponse.success("Supported OIDC providers", service.publicProviders())); }

    @GetMapping("/companies/{companyId}/providers")
    public ResponseEntity<ApiResponse<?>> companyProviders(@PathVariable Long companyId, @AuthenticationPrincipal UserPrincipal principal) { return ResponseEntity.ok(ApiResponse.success("Company identity providers", service.companyProviders(principal, companyId))); }

    @PutMapping("/providers")
    public ResponseEntity<ApiResponse<?>> save(@Valid @RequestBody IdentityProviderDtos.UpsertRequest request, @AuthenticationPrincipal UserPrincipal principal) { return ResponseEntity.ok(ApiResponse.success("Identity provider saved", service.save(principal, request))); }

    @GetMapping("/providers/{providerId}/authorize")
    public ResponseEntity<ApiResponse<?>> authorize(@PathVariable Long providerId, @RequestParam(defaultValue = "false") boolean link, @AuthenticationPrincipal UserPrincipal principal) { return ResponseEntity.ok(ApiResponse.success("OIDC authorization started", service.beginLogin(providerId, link, principal))); }

    @GetMapping("/providers/{providerId}/callback")
    public ResponseEntity<ApiResponse<?>> callback(@PathVariable Long providerId, @RequestParam String code, @RequestParam String state) { return ResponseEntity.ok(ApiResponse.success("OIDC authentication successful", service.callback(providerId, code, state))); }

    @GetMapping("/linked")
    public ResponseEntity<ApiResponse<?>> linked(@AuthenticationPrincipal UserPrincipal principal) { return ResponseEntity.ok(ApiResponse.success("Linked identities", service.linked(principal))); }

    @DeleteMapping("/linked/{identityId}")
    public ResponseEntity<ApiResponse<?>> unlink(@PathVariable Long identityId, @AuthenticationPrincipal UserPrincipal principal) { service.unlink(principal, identityId); return ResponseEntity.ok(ApiResponse.success("Identity unlinked", null)); }
}
