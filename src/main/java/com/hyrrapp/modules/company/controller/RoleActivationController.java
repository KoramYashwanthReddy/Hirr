package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.service.RoleActivationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/role-activation")
@RequiredArgsConstructor
public class RoleActivationController {

    private final RoleActivationService roleActivationService;
    private final UserRepository userRepository;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleActivationResponse>> initiateActivation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody InitiateActivationRequest request) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RoleActivationResponse response = roleActivationService.initiateActivation(request.getToken(), currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role activation initiated successfully", response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleActivationResponse>> getActivationProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RoleActivationResponse response = roleActivationService.getActivationProfile(id, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role activation profile retrieved successfully", response));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoleActivationResponse>> updateActivationStep(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody UpdateActivationStepRequest request) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RoleActivationResponse response = roleActivationService.updateActivationStep(id, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role activation step updated successfully", response));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> confirmAndActivateRole(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @Valid @RequestBody ConfirmActivationRequest request) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Map<String, Object> result = roleActivationService.confirmAndActivateRole(id, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role activation completed successfully", result));
    }
}
