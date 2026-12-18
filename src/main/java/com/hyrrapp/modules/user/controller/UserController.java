package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.common.security.CompromisedPasswordChecker compromisedPasswordChecker;

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUserProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        UserResponse response = userService.getCurrentUserProfile(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("User profile retrieved successfully", response));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> updateCurrentUserProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateUserRequest request) {
        UserResponse response = userService.updateCurrentUserProfile(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("User profile updated successfully", response));
    }

    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ChangePasswordRequest request) {
        screenNewPassword(request.getNewPassword());
        userService.changePassword(userPrincipal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully", null));
    }

    private void screenNewPassword(String password) {
        if (compromisedPasswordChecker == null) return;
        try {
            if (compromisedPasswordChecker.isCompromised(password)) {
                throw new com.hyrrapp.common.exception.BadRequestException(
                        "Choose a password that has not appeared in known breach data.");
            }
        } catch (IllegalStateException unavailable) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Password screening is temporarily unavailable.");
        }
    }
}
