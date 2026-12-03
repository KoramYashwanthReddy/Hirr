package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import com.hyrrapp.modules.auth.dto.TrustedDeviceDto;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class DeviceTrustController {

    private final DeviceTrustService deviceTrustService;

    @GetMapping({"/device-trust/info", "/device-info"})
    public ResponseEntity<ApiResponse<DeviceInfoResponse>> getDeviceInfo(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        UserPrincipal principal = requirePrincipal(userPrincipal);
        DeviceInfoResponse response = deviceTrustService.getDeviceInfo(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Device information retrieved successfully", response));
    }

    @PostMapping({"/device-trust/trust", "/device-trust"})
    public ResponseEntity<ApiResponse<TrustDeviceResponse>> processDeviceTrust(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody TrustDeviceRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse) {
        UserPrincipal principal = requirePrincipal(userPrincipal);
        TrustDeviceResponse response = deviceTrustService.processDeviceTrust(
                principal.getId(), request, servletRequest, servletResponse);
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @GetMapping("/trusted-devices")
    public ResponseEntity<ApiResponse<List<TrustedDeviceDto>>> getTrustedDevices(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        UserPrincipal principal = requirePrincipal(userPrincipal);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Trusted devices retrieved successfully",
                        deviceTrustService.getTrustedDevices(principal.getId(), request)));
    }

    @DeleteMapping("/trusted-devices/{deviceId}")
    public ResponseEntity<ApiResponse<Void>> revokeTrustedDevice(
            @PathVariable @jakarta.validation.constraints.Positive Long deviceId,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request,
            HttpServletResponse response) {
        UserPrincipal principal = requirePrincipal(userPrincipal);
        deviceTrustService.revokeTrustedDevice(principal.getId(), deviceId, request, response);
        return ResponseEntity.ok(ApiResponse.success("Trusted device revoked successfully", null));
    }

    @DeleteMapping("/trusted-devices")
    public ResponseEntity<ApiResponse<Void>> revokeAllTrustedDevices(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request,
            HttpServletResponse response) {
        UserPrincipal principal = requirePrincipal(userPrincipal);
        deviceTrustService.revokeAllTrustedDevices(principal.getId(), request, response);
        return ResponseEntity.ok(ApiResponse.success("All trusted devices revoked successfully", null));
    }

    private UserPrincipal requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to manage trusted devices.");
        }
        return principal;
    }
}
