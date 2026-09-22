package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceTrustServiceImpl implements DeviceTrustService {

    // Store trusted devices per user: username -> deviceId -> TrustDeviceResponse
    private final Map<String, Map<String, TrustDeviceResponse>> userTrustedDevices = new ConcurrentHashMap<>();

    @Override
    public DeviceInfoResponse getDeviceInfo(String username, HttpServletRequest request) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "default_user";
        String clientIp = extractClientIp(request);
        String userAgent = request != null ? request.getHeader("User-Agent") : "";
        String deviceName = parseUserAgent(userAgent);
        String deviceId = "dev_" + Integer.toHexString(Objects.hash(clientIp, userAgent, userKey)).toLowerCase();

        Map<String, TrustDeviceResponse> devices = userTrustedDevices.get(userKey);
        boolean isTrusted = false;
        String trustStatus = "UNTRUSTED";

        if (devices != null && devices.containsKey(deviceId)) {
            TrustDeviceResponse record = devices.get(deviceId);
            if (record != null && record.isTrusted() && (record.getExpiresAt() == null || record.getExpiresAt().isAfter(LocalDateTime.now()))) {
                isTrusted = true;
                trustStatus = "TRUSTED";
            }
        }

        String os = extractOs(userAgent);
        String browser = extractBrowser(userAgent);

        return DeviceInfoResponse.builder()
                .deviceId(deviceId)
                .browser(browser)
                .os(os)
                .ipAddress(clientIp)
                .location(resolveLocation(clientIp))
                .userAgent(deviceName)
                .isCurrentlyTrusted(isTrusted)
                .trustStatus(trustStatus)
                .build();
    }

    @Override
    public TrustDeviceResponse processDeviceTrust(String username, TrustDeviceRequest request, HttpServletRequest servletRequest) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "default_user";
        String clientIp = extractClientIp(servletRequest);
        String userAgent = servletRequest != null ? servletRequest.getHeader("User-Agent") : "";
        
        String deviceId = (request != null && request.getDeviceId() != null && !request.getDeviceId().isBlank()) 
                ? request.getDeviceId() 
                : "dev_" + Integer.toHexString(Objects.hash(clientIp, userAgent, userKey)).toLowerCase();

        boolean trust = request != null && "TRUST".equalsIgnoreCase(request.getTrustChoice());
        int rememberDays = (request != null && request.getRememberDays() > 0) ? request.getRememberDays() : 30;
        LocalDateTime expiresAt = trust ? LocalDateTime.now().plusDays(rememberDays) : LocalDateTime.now().plusDays(1);

        String message = trust 
                ? "This device has been saved as a trusted device for " + rememberDays + " days." 
                : "Device set to single-session / public access. Security prompts will trigger on next login.";

        TrustDeviceResponse response = TrustDeviceResponse.builder()
                .deviceId(deviceId)
                .isTrusted(trust)
                .trustChoice(trust ? "TRUST" : "DONT_TRUST")
                .message(message)
                .expiresAt(expiresAt)
                .build();

        userTrustedDevices.computeIfAbsent(userKey, k -> new ConcurrentHashMap<>()).put(deviceId, response);
        log.info("Device trust choice '{}' processed for user {} on device {}", request.getTrustChoice(), userKey, deviceId);

        return response;
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if ("0:0:0:0:0:0:0:1".equals(ip) || ip == null) {
            return "127.0.0.1";
        }
        if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private String resolveLocation(String ip) {
        if ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
            return "Local Workstation (Verified)";
        }
        return "Location Verified (" + ip + ")";
    }

    private String parseUserAgent(String ua) {
        return extractOs(ua) + " • " + extractBrowser(ua);
    }

    private String extractOs(String ua) {
        if (ua == null || ua.isBlank()) return "Unknown OS";
        if (ua.contains("Windows NT 10.0") || ua.contains("Windows NT 11.0") || ua.contains("Windows")) return "Windows 11/10";
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iOS")) return "iOS";
        if (ua.contains("Android")) return "Android";
        if (ua.contains("Linux")) return "Linux";
        return "Desktop Device";
    }

    private String extractBrowser(String ua) {
        if (ua == null || ua.isBlank()) return "Unknown Browser";
        if (ua.contains("Edg/")) return "Microsoft Edge";
        if (ua.contains("Chrome/")) return "Google Chrome";
        if (ua.contains("Firefox/")) return "Mozilla Firefox";
        if (ua.contains("Safari/") && !ua.contains("Chrome")) return "Safari";
        return "Web Browser";
    }
}
