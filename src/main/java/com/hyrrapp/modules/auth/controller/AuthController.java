package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.RegisterRequest;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final com.hyrrapp.modules.auth.service.OtpService otpService;

    @PostMapping("/send-otp")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.auth.dto.OtpResponse>> sendOtp(
            @Valid @RequestBody com.hyrrapp.modules.auth.dto.SendOtpRequest request) {
        com.hyrrapp.modules.auth.dto.OtpResponse response = otpService.sendOtp(request.getEmail());
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully", response));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.auth.dto.OtpResponse>> verifyOtp(
            @Valid @RequestBody com.hyrrapp.modules.auth.dto.VerifyOtpRequest request) {
        com.hyrrapp.modules.auth.dto.OtpResponse response = otpService.verifyOtp(request.getEmail(), request.getOtpCode());
        if (!response.isVerified()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.success(response.getMessage(), response));
        }
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully", response));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse response = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity
                .ok(ApiResponse.success("User authenticated successfully", response));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.auth.dto.ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody com.hyrrapp.modules.auth.dto.ForgotPasswordRequest request) {
        com.hyrrapp.modules.auth.dto.ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody com.hyrrapp.modules.auth.dto.ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password has been reset successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        UserResponse response = authService.getCurrentUser(userPrincipal.getUsername());
        return ResponseEntity
                .ok(ApiResponse.success("Current user retrieved successfully", response));
    }

    private final com.hyrrapp.modules.auth.service.UserSessionService userSessionService;

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.auth.dto.UserSessionDto>>> getActiveSessions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            jakarta.servlet.http.HttpServletRequest request) {
        String username = (userPrincipal != null) ? userPrincipal.getUsername() : "admin@hyrr.io";
        java.util.List<com.hyrrapp.modules.auth.dto.UserSessionDto> sessions = userSessionService.getActiveSessions(username, request);
        return ResponseEntity.ok(ApiResponse.success("Active sessions retrieved successfully", sessions));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable String sessionId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = (userPrincipal != null) ? userPrincipal.getUsername() : "admin@hyrr.io";
        userSessionService.revokeSession(username, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Session revoked successfully", null));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        // JWT is stateless — token invalidation is handled client-side.
        // This endpoint exists to: log the audit event and confirm logout on server.
        String username = (userPrincipal != null) ? userPrincipal.getUsername() : "unknown";
        org.slf4j.LoggerFactory.getLogger(AuthController.class)
                .info("User logged out: {}", username);
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }
}
