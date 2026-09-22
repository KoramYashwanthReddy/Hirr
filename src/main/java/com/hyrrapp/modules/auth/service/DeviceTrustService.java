package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import jakarta.servlet.http.HttpServletRequest;

public interface DeviceTrustService {
    DeviceInfoResponse getDeviceInfo(String username, HttpServletRequest request);
    TrustDeviceResponse processDeviceTrust(String username, TrustDeviceRequest request, HttpServletRequest servletRequest);
}
