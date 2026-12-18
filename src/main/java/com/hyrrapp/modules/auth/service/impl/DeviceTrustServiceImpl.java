package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.DeviceInfoResponse;
import com.hyrrapp.modules.auth.dto.TrustDeviceRequest;
import com.hyrrapp.modules.auth.dto.TrustDeviceResponse;
import com.hyrrapp.modules.auth.dto.TrustedDeviceDto;
import com.hyrrapp.modules.auth.entity.TrustedDevice;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.TrustedDeviceRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DeviceTrustServiceImpl implements DeviceTrustService {
    @org.springframework.beans.factory.annotation.Autowired private com.hyrrapp.mfa.MfaPolicy mfaPolicy;

    static final String COOKIE_NAME = "HYRR_TRUSTED_DEVICE";
    private static final int MAX_REMEMBER_DAYS = 30;
    private static final int DEVICE_NAME_MAX_LENGTH = 120;

    private final TrustedDeviceRepository trustedDeviceRepository;
    private final UserRepository userRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.security.cookies.secure:true}")
    private boolean secureCookies;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    @Override
    @Transactional(readOnly = true)
    public DeviceInfoResponse getDeviceInfo(Long userId, HttpServletRequest request) {
        Optional<TrustedDevice> record = findTrustedDevice(userId, request);
        String userAgent = request == null ? "" : request.getHeader("User-Agent");
        return DeviceInfoResponse.builder()
                .deviceId(record.map(device -> "device-" + device.getId()).orElse("current-device"))
                .browser(extractBrowser(userAgent))
                .os(extractOs(userAgent))
                .ipAddress(request == null ? null : request.getRemoteAddr())
                .location("Network location unavailable")
                .userAgent(deviceName(userAgent))
                .isCurrentlyTrusted(record.isPresent())
                .trustStatus(record.isPresent() ? "TRUSTED" : "UNTRUSTED")
                .build();
    }

    @Override
    @Transactional
    public TrustDeviceResponse processDeviceTrust(Long userId, TrustDeviceRequest request,
                                                   HttpServletRequest servletRequest,
                                                   HttpServletResponse servletResponse) {
        if (userId == null || request == null) {
            throw new IllegalArgumentException("Authenticated user and device trust choice are required.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        revokeCurrentCookie(userId, servletRequest);

        boolean trust = "TRUST".equals(request.getTrustChoice())
                && (mfaPolicy == null || mfaPolicy.allowTrust(userId, user.getRole()));
        if (!trust) {
            clearCookie(servletRequest, servletResponse);
            return TrustDeviceResponse.builder()
                    .isTrusted(false)
                    .trustChoice("DONT_TRUST")
                    .message("This device will require two-factor verification at sign-in.")
                    .build();
        }

        int rememberDays = request.getRememberDays();
        if (rememberDays < 1 || rememberDays > MAX_REMEMBER_DAYS) {
            throw new IllegalArgumentException("Trusted device duration must be between 1 and 30 days.");
        }
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Duration.ofDays(rememberDays));

        TrustedDevice device = new TrustedDevice();
        device.setUser(user);
        device.setTokenHash(hash(rawToken));
        device.setDeviceName(deviceName(servletRequest == null ? null : servletRequest.getHeader("User-Agent")));
        device.setExpiresAt(expiresAt);
        trustedDeviceRepository.save(device);
        setCookie(rawToken, rememberDays, servletRequest, servletResponse);

        return TrustDeviceResponse.builder()
                .deviceId("device-" + device.getId())
                .isTrusted(true)
                .trustChoice("TRUST")
                .message("This device has been trusted for " + rememberDays + " days.")
                .expiresAt(java.time.LocalDateTime.ofInstant(expiresAt, java.time.ZoneOffset.UTC))
                .build();
    }

    @Override
    @Transactional
    public boolean isTrustedDevice(Long userId, HttpServletRequest request) {
        Optional<TrustedDevice> trusted = findTrustedDevice(userId, request);
        trusted.ifPresent(device -> {
            device.setLastUsedAt(Instant.now());
            trustedDeviceRepository.save(device);
        });
        return trusted.isPresent();
    }

    @Override
    @Transactional
    public void revokeAllForUser(Long userId) {
        if (userId != null) trustedDeviceRepository.revokeAllForUser(userId, Instant.now());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrustedDeviceDto> getTrustedDevices(Long userId, HttpServletRequest request) {
        if (userId == null) throw new IllegalArgumentException("Authenticated user is required.");
        String currentToken = readCookie(request);
        String currentHash = StringUtils.hasText(currentToken) ? hash(currentToken) : null;
        return trustedDeviceRepository
                .findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now())
                .stream()
                .map(device -> new TrustedDeviceDto(device.getId(), device.getDeviceName(), device.getCreatedAt(),
                        device.getLastUsedAt(), device.getExpiresAt(), constantTimeEquals(currentHash, device.getTokenHash())))
                .toList();
    }

    @Override
    @Transactional
    public void revokeTrustedDevice(Long userId, Long deviceId, HttpServletRequest request,
                                   HttpServletResponse response) {
        TrustedDevice device = trustedDeviceRepository.findByIdAndUser_IdAndRevokedAtIsNull(deviceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Trusted device", "id", deviceId));
        device.setRevokedAt(Instant.now());
        trustedDeviceRepository.save(device);
        clearCookieIfCurrent(device, request, response);
        auditDeviceRevocation(userId, request, "One remembered browser was revoked");
    }

    @Override
    @Transactional
    public void revokeAllTrustedDevices(Long userId, HttpServletRequest request, HttpServletResponse response) {
        if (userId == null) throw new IllegalArgumentException("Authenticated user is required.");
        trustedDeviceRepository.revokeAllForUser(userId, Instant.now());
        clearCookie(request, response);
        auditDeviceRevocation(userId, request, "All remembered browsers were revoked");
    }

    private void auditDeviceRevocation(Long userId, HttpServletRequest request, String details) {
        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TRUSTED_DEVICE_REVOKED,
                    String.valueOf(userId),
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    details,
                    request);
        }
    }

    private void clearCookieIfCurrent(TrustedDevice device, HttpServletRequest request, HttpServletResponse response) {
        String currentToken = readCookie(request);
        if (StringUtils.hasText(currentToken) && constantTimeEquals(hash(currentToken), device.getTokenHash())) {
            clearCookie(request, response);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        return left != null && right != null && MessageDigest.isEqual(
                left.getBytes(StandardCharsets.US_ASCII), right.getBytes(StandardCharsets.US_ASCII));
    }

    private Optional<TrustedDevice> findTrustedDevice(Long userId, HttpServletRequest request) {
        if (userId == null) return Optional.empty();
        String token = readCookie(request);
        if (!StringUtils.hasText(token)) return Optional.empty();
        return trustedDeviceRepository.findByUser_IdAndTokenHashAndRevokedAtIsNullAndExpiresAtAfter(
                userId, hash(token), Instant.now());
    }

    private void revokeCurrentCookie(Long userId, HttpServletRequest request) {
        String token = readCookie(request);
        if (!StringUtils.hasText(token)) return;
        trustedDeviceRepository.findByUser_IdAndTokenHashAndRevokedAtIsNull(userId, hash(token))
                .ifPresent(device -> {
                    device.setRevokedAt(Instant.now());
                    trustedDeviceRepository.save(device);
                });
    }

    private String readCookie(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (COOKIE_NAME.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }

    private void setCookie(String token, int days, HttpServletRequest request, HttpServletResponse response) {
        if (response == null) throw new IllegalStateException("HTTP response is required to issue a trusted-device cookie.");
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, token)
                .httpOnly(true)
                .secure(secureCookies)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(Duration.ofDays(days))
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private void clearCookie(HttpServletRequest request, HttpServletResponse response) {
        if (response == null) return;
        ResponseCookie cookie = ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secureCookies)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(Duration.ZERO)
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }

    private String deviceName(String userAgent) {
        if (!StringUtils.hasText(userAgent)) return "Unknown browser";
        String value = userAgent.replaceAll("[\\r\\n\\t]", " ").trim();
        return value.substring(0, Math.min(value.length(), DEVICE_NAME_MAX_LENGTH));
    }

    private String extractOs(String userAgent) {
        if (userAgent == null) return "Unknown OS";
        if (userAgent.contains("Windows")) return "Windows";
        if (userAgent.contains("Mac OS X") || userAgent.contains("Macintosh")) return "macOS";
        if (userAgent.contains("iPhone") || userAgent.contains("iPad")) return "iOS";
        if (userAgent.contains("Android")) return "Android";
        if (userAgent.contains("Linux")) return "Linux";
        return "Unknown OS";
    }

    private String extractBrowser(String userAgent) {
        if (userAgent == null) return "Unknown browser";
        if (userAgent.contains("Edg/")) return "Microsoft Edge";
        if (userAgent.contains("Chrome/")) return "Google Chrome";
        if (userAgent.contains("Firefox/")) return "Mozilla Firefox";
        if (userAgent.contains("Safari/") && !userAgent.contains("Chrome")) return "Safari";
        return "Unknown browser";
    }
}
