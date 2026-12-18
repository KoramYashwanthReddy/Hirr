package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.identity.entity.IdentityTrustedDevice;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityTrustedDeviceRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class IdentityTrustedDeviceService {
    @org.springframework.beans.factory.annotation.Autowired private com.hyrrapp.mfa.MfaPolicy mfaPolicy;
    static final String COOKIE_NAME = "HYRR_TRUSTED_DEVICE";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final IdentityTrustedDeviceRepository deviceRepository;
    private final IdentityUserRepository userRepository;
    private final IdentityAuditRecorder auditRecorder;

    @Value("${hyrrapp.auth.refresh-cookie-secure:true}")
    private boolean secureCookie;

    @Transactional(readOnly = true)
    public Map<String, Object> deviceInfo(Long userId, HttpServletRequest request) {
        Optional<IdentityTrustedDevice> trusted = current(userId, request, false);
        String ua = request == null ? "" : Optional.ofNullable(request.getHeader("User-Agent")).orElse("");
        boolean isTrusted = trusted.isPresent();
        return Map.of("deviceId", trusted.map(d -> "device-" + d.getId()).orElse("current-device"),
                "browser", browser(ua), "os", os(ua), "ipAddress", request == null ? "" : request.getRemoteAddr(),
                "location", "Network location unavailable", "userAgent", cleanDeviceName(ua),
                "isCurrentlyTrusted", isTrusted, "trustStatus", isTrusted ? "TRUSTED" : "UNTRUSTED");
    }

    @Transactional
    public Map<String, Object> trust(Long userId, String choice, int rememberDays,
                                     HttpServletRequest request, HttpServletResponse response) {
        IdentityUser user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        current(userId, request, true).ifPresent(device -> {
            device.setRevokedAt(Instant.now());
            deviceRepository.save(device);
        });
        if (!"TRUST".equals(choice) || (mfaPolicy != null && !mfaPolicy.allowTrust(userId, user.getRole()))) {
            clearCookie(response);
            return Map.of("trusted", false, "trustChoice", "DONT_TRUST",
                    "message", "This device will require two-factor verification at sign-in.");
        }
        if (rememberDays < 1 || rememberDays > 30) throw new IllegalArgumentException("Trusted device duration must be between 1 and 30 days.");
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant expiry = Instant.now().plus(Duration.ofDays(rememberDays));
        IdentityTrustedDevice device = new IdentityTrustedDevice();
        device.setUserId(userId);
        device.setTokenHash(hash(token));
        device.setDeviceName(cleanDeviceName(request == null ? null : request.getHeader("User-Agent")));
        device.setExpiresAt(expiry);
        device = deviceRepository.save(device);
        setCookie(response, token, rememberDays);
        return Map.of("deviceId", "device-" + device.getId(), "trusted", true, "trustChoice", "TRUST",
                "message", "This device has been trusted for " + rememberDays + " days.", "expiresAt", expiry);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(Long userId, HttpServletRequest request) {
        String currentHash = Optional.ofNullable(readCookie(request)).filter(StringUtils::hasText).map(this::hash).orElse(null);
        Instant now = Instant.now();
        return deviceRepository.findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, now)
                .stream().map(d -> Map.<String, Object>of("id", d.getId(), "deviceName", d.getDeviceName(),
                        "createdAt", d.getCreatedAt(), "lastUsedAt", d.getLastUsedAt() == null ? "" : d.getLastUsedAt(),
                        "expiresAt", d.getExpiresAt(), "currentDevice", constantEquals(currentHash, d.getTokenHash())))
                .toList();
    }

    @Transactional
    public void revoke(Long userId, Long deviceId, HttpServletRequest request, HttpServletResponse response) {
        IdentityTrustedDevice device = deviceRepository.findByIdAndUser_IdAndRevokedAtIsNull(deviceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Trusted device", "id", deviceId));
        device.setRevokedAt(Instant.now());
        deviceRepository.save(device);
        if (constantEquals(hashNullable(readCookie(request)), device.getTokenHash())) clearCookie(response);
        auditRecorder.record("TRUSTED_DEVICE_REVOKED", String.valueOf(userId), "SUCCESS", "One remembered browser was revoked", request == null ? null : request.getRemoteAddr());
    }

    @Transactional
    public void revokeAll(Long userId, HttpServletRequest request, HttpServletResponse response) {
        deviceRepository.revokeAllForUser(userId, Instant.now());
        clearCookie(response);
        auditRecorder.record("TRUSTED_DEVICE_REVOKED", String.valueOf(userId), "SUCCESS", "All remembered browsers were revoked", request == null ? null : request.getRemoteAddr());
    }

    @Transactional
    public boolean isTrusted(Long userId, HttpServletRequest request) {
        Optional<IdentityTrustedDevice> device = current(userId, request, false);
        device.ifPresent(d -> d.setLastUsedAt(Instant.now()));
        return device.isPresent();
    }

    private Optional<IdentityTrustedDevice> current(Long userId, HttpServletRequest request, boolean includeExpired) {
        String token = readCookie(request);
        if (userId == null || !StringUtils.hasText(token)) return Optional.empty();
        if (includeExpired) return deviceRepository.findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, Instant.now())
                .stream().filter(d -> constantEquals(hash(token), d.getTokenHash())).findFirst();
        return deviceRepository.findByUser_IdAndTokenHashAndRevokedAtIsNullAndExpiresAtAfter(userId, hash(token), Instant.now());
    }

    private String readCookie(HttpServletRequest request) {
        if (request == null || request.getCookies() == null) return null;
        for (Cookie c : request.getCookies()) if (COOKIE_NAME.equals(c.getName())) return c.getValue();
        return null;
    }
    private String hashNullable(String value) { return StringUtils.hasText(value) ? hash(value) : null; }
    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); }
    }
    private boolean constantEquals(String a, String b) {
        return a != null && b != null && MessageDigest.isEqual(a.getBytes(StandardCharsets.US_ASCII), b.getBytes(StandardCharsets.US_ASCII));
    }
    private void setCookie(HttpServletResponse response, String token, int days) {
        response.addHeader("Set-Cookie", ResponseCookie.from(COOKIE_NAME, token).httpOnly(true).secure(secureCookie)
                .sameSite("Strict").path("/api/auth").maxAge(Duration.ofDays(days)).build().toString());
    }
    private void clearCookie(HttpServletResponse response) {
        if (response != null) response.addHeader("Set-Cookie", ResponseCookie.from(COOKIE_NAME, "").httpOnly(true)
                .secure(secureCookie).sameSite("Strict").path("/api/auth").maxAge(Duration.ZERO).build().toString());
    }
    private String cleanDeviceName(String ua) {
        if (!StringUtils.hasText(ua)) return "Unknown browser";
        String clean = ua.replaceAll("[\\r\\n\\t]", " ").trim();
        return clean.substring(0, Math.min(120, clean.length()));
    }
    private String os(String ua) {
        if (ua.contains("Windows")) return "Windows"; if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("iPhone") || ua.contains("iPad")) return "iOS"; if (ua.contains("Android")) return "Android";
        if (ua.contains("Linux")) return "Linux"; return "Unknown OS";
    }
    private String browser(String ua) {
        if (ua.contains("Edg/")) return "Microsoft Edge"; if (ua.contains("Chrome/")) return "Google Chrome";
        if (ua.contains("Firefox/")) return "Mozilla Firefox"; if (ua.contains("Safari/") && !ua.contains("Chrome")) return "Safari";
        return "Unknown browser";
    }
}
