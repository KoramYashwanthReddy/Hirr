package com.hyrrapp.identity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import com.hyrrapp.identity.service.IdentityTrustedDeviceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hyrrapp.identity", name = "native-auth-persistence-enabled", havingValue = "true")
public class IdentityTrustedDeviceController {
    private final IdentityTrustedDeviceService service;

    @GetMapping({"/device-trust/info", "/device-info"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> info(@AuthenticationPrincipal IdentityUserPrincipal principal,
                                                                  HttpServletRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Device information retrieved successfully", service.deviceInfo(userId(principal), request)));
    }

    @PostMapping({"/device-trust/trust", "/device-trust"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> trust(@AuthenticationPrincipal IdentityUserPrincipal principal,
            @Valid @RequestBody TrustRequest body, HttpServletRequest request, HttpServletResponse response) {
        Map<String, Object> result = service.trust(userId(principal), body.trustChoice(), body.rememberDays(), request, response);
        return ResponseEntity.ok(ApiResponse.success(String.valueOf(result.get("message")), result));
    }

    @GetMapping("/trusted-devices")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(@AuthenticationPrincipal IdentityUserPrincipal principal,
                                                                        HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Trusted devices retrieved successfully", service.list(userId(principal), request)));
    }

    @DeleteMapping("/trusted-devices/{deviceId}")
    public ResponseEntity<ApiResponse<Void>> revoke(@PathVariable @Min(1) Long deviceId,
            @AuthenticationPrincipal IdentityUserPrincipal principal, HttpServletRequest request, HttpServletResponse response) {
        service.revoke(userId(principal), deviceId, request, response);
        return ResponseEntity.ok(ApiResponse.success("Trusted device revoked successfully", null));
    }

    @DeleteMapping("/trusted-devices")
    public ResponseEntity<ApiResponse<Void>> revokeAll(@AuthenticationPrincipal IdentityUserPrincipal principal,
            HttpServletRequest request, HttpServletResponse response) {
        service.revokeAll(userId(principal), request, response);
        return ResponseEntity.ok(ApiResponse.success("All trusted devices revoked successfully", null));
    }

    private Long userId(IdentityUserPrincipal principal) {
        if (principal == null || principal.getId() == null) throw new UnauthorizedException("Authentication is required to manage trusted devices.");
        return principal.getId();
    }

    public record TrustRequest(@NotBlank @Pattern(regexp = "TRUST|DONT_TRUST") String trustChoice,
                               @Min(1) @Max(30) int rememberDays) {}
}
