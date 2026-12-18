package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {

    private final TwoFactorService twoFactorService;
    private final DeviceTrustService deviceTrustService;
    private final com.hyrrapp.modules.auth.service.AuthenticatorService authenticatorService;

    /**
     * Verify the 6-digit OTP and exchange the tempToken for a real JWT.
     * Public endpoint — authenticated via tempToken, not JWT.
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verify(
            @Valid @RequestBody TwoFactorVerifyRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthResponse response = twoFactorService.verifyAndIssueToken(request.getTempToken(), request.getCode(), httpRequest);
        deviceTrustService.processDeviceTrust(
                response.getUser().getId(),
                TrustDeviceRequest.builder()
                        .trustChoice(request.isRememberDevice() ? "TRUST" : "DONT_TRUST")
                        .rememberDays(request.isRememberDevice() ? 30 : 1)
                        .build(),
                httpRequest,
                httpResponse);
        return ResponseEntity.ok(ApiResponse.success("Two-factor authentication verified successfully", response));
    }

    /**
     * Re-send the OTP for a pending 2FA session.
     * Public endpoint — identified by tempToken.
     */
    @PostMapping("/resend")
    public ResponseEntity<ApiResponse<Void>> resend(
            @Valid @RequestBody TwoFactorResendRequest request) {
        twoFactorService.resend(request.getTempToken());
        return ResponseEntity.ok(ApiResponse.success("Verification code resent successfully", null));
    }

    @PostMapping("/recovery/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyRecovery(
            @Valid @RequestBody RecoveryVerifyRequest request, HttpServletRequest httpRequest) {
        AuthResponse response = twoFactorService.verifyRecoveryAndIssueToken(
                request.tempToken(), request.recoveryCode(), httpRequest);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Recovery code verified", response));
    }

    @GetMapping("/authenticators")
    public ResponseEntity<ApiResponse<java.util.List<com.hyrrapp.modules.auth.service.AuthenticatorService.AuthenticatorSummary>>> authenticators(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(
                "Authenticators retrieved", authenticatorService.list(requirePrincipal(principal).getId())));
    }

    @PostMapping("/authenticators/totp/enroll")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.auth.service.AuthenticatorService.TotpEnrollment>> enrollTotp(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody TotpEnrollmentRequest request) {
        UserPrincipal user = requirePrincipal(principal);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(
                "Scan the authenticator QR URI and confirm a current code to finish enrollment",
                authenticatorService.beginTotp(user.getId(), user.getUsername(), request.displayName(), request.password())));
    }

    @PostMapping("/authenticators/totp/verify")
    public ResponseEntity<ApiResponse<Void>> confirmTotp(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody TotpCodeRequest request) {
        authenticatorService.confirmTotp(requirePrincipal(principal).getId(), request.code());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Authenticator enabled", null));
    }

    @DeleteMapping("/authenticators/{credentialRef}")
    public ResponseEntity<ApiResponse<Void>> revokeAuthenticator(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @jakarta.validation.constraints.Pattern(regexp = "^[0-9a-fA-F-]{36}$") String credentialRef,
            @Valid @RequestBody ReauthRequest request) {
        authenticatorService.revoke(requirePrincipal(principal).getId(), credentialRef, request.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Authenticator revoked", null));
    }

    @PostMapping("/recovery-codes")
    public ResponseEntity<ApiResponse<java.util.List<String>>> regenerateRecoveryCodes(
            @AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody ReauthRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(
                "Store these single-use recovery codes securely. They will not be shown again.",
                authenticatorService.regenerateRecoveryCodes(requirePrincipal(principal).getId(), request.password())));
    }

    /**
     * Get 2FA status for the currently authenticated user.
     */
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> getStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.getStatus(email);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("2FA status retrieved", status));
    }

    /**
     * Enable 2FA for the currently authenticated user.
     */
    @PostMapping("/enable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> enable(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody TwoFactorToggleRequest request) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.enable(email, request.getPassword());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Verification code sent; confirm it to enable two-factor authentication", status));
    }

    @PostMapping("/enable/verify")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> confirmEnable(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody TwoFactorEnrollmentVerifyRequest request) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.confirmEnable(email, request.getCode());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Two-factor authentication has been enabled", status));
    }

    /** Re-authenticate and send a one-time code before disabling 2FA. */
    @PostMapping("/disable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> disable(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody TwoFactorToggleRequest request) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.beginDisable(email, request.getPassword());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Verification code sent; confirm it to disable two-factor authentication", status));
    }

    @PostMapping("/disable/verify")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> confirmDisable(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody TwoFactorEnrollmentVerifyRequest request) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.confirmDisable(email, request.getCode());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Two-factor authentication has been disabled", status));
    }

    private String resolveEmail(UserPrincipal principal) {
        if (principal == null || principal.getUsername() == null || principal.getUsername().isBlank()) {
            throw new UnauthorizedException("Authentication is required to manage two-factor settings.");
        }
        return principal.getUsername();
    }

    private UserPrincipal requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) throw new UnauthorizedException("Authentication is required.");
        return principal;
    }

    public record ReauthRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 512) String password) { }
    public record TotpEnrollmentRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 100) String displayName,
                                        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 512) String password) { }
    public record TotpCodeRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp = "^[0-9]{6}$") String code) { }
    public record RecoveryVerifyRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String tempToken,
                                        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 20, max = 64) String recoveryCode) { }
}
