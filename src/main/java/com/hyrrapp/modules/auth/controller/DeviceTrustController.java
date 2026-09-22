package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth/device-trust")
@RequiredArgsConstructor
public class DeviceTrustController {

    private final DeviceTrustService deviceTrustService;

    @GetMapping("/info")
    public ResponseEntity<ApiResponse<DeviceInfoResponse>> getDeviceInfo(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        String username = (userPrincipal != null) ? userPrincipal.getUsername() : "default_user";
        DeviceInfoResponse response = deviceTrustService.getDeviceInfo(username, request);
        return ResponseEntity.ok(ApiResponse.success("Device information retrieved successfully", response));
    }

    @PostMapping("/trust")
    public ResponseEntity<ApiResponse<TrustDeviceResponse>> processDeviceTrust(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody TrustDeviceRequest request,
            HttpServletRequest servletRequest) {
        String username = (userPrincipal != null) ? userPrincipal.getUsername() : "default_user";
        TrustDeviceResponse response = deviceTrustService.processDeviceTrust(username, request, servletRequest);
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }
}
