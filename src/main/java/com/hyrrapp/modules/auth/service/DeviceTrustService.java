package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import com.hyrrapp.modules.auth.dto.TrustedDeviceDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

public interface DeviceTrustService {
    DeviceInfoResponse getDeviceInfo(Long userId, HttpServletRequest request);
    TrustDeviceResponse processDeviceTrust(Long userId, TrustDeviceRequest request,
                                           HttpServletRequest servletRequest, HttpServletResponse servletResponse);
    boolean isTrustedDevice(Long userId, HttpServletRequest request);
    void revokeAllForUser(Long userId);
    List<TrustedDeviceDto> getTrustedDevices(Long userId, HttpServletRequest request);
    void revokeTrustedDevice(Long userId, Long deviceId, HttpServletRequest request, HttpServletResponse response);
    void revokeAllTrustedDevices(Long userId, HttpServletRequest request, HttpServletResponse response);
}
