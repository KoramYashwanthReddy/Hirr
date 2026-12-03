package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.modules.auth.dto.UserSessionDto;
import com.hyrrapp.modules.auth.entity.RefreshToken;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.auth.service.UserSessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSessionServiceImpl implements UserSessionService {

    private final TokenBlacklistService tokenBlacklistService;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    /** Legacy session display/revocation for access tokens issued before session IDs existed. */
    private final Map<String, Map<String, UserSessionDto>> legacySessions = new ConcurrentHashMap<>();

    @Override
    @Transactional(readOnly = true)
    public List<UserSessionDto> getActiveSessions(String username, HttpServletRequest request) {
        String userKey = requireUsername(username);
        String currentSessionId = sessionIdFromRequest(request);
        Map<String, RefreshToken> sessionsById = new LinkedHashMap<>();
        for (RefreshToken token : refreshTokenRepository
                .findAllByUser_EmailIgnoreCaseAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(userKey, Instant.now())) {
            if (token.getSessionId() != null) sessionsById.putIfAbsent(token.getSessionId(), token);
        }

        List<UserSessionDto> sessions = new ArrayList<>();
        sessionsById.values().forEach(token -> sessions.add(toSession(token,
                token.getSessionId().equals(currentSessionId))));

        Map<String, UserSessionDto> legacy = legacySessions.get(userKey);
        if (legacy != null) {
            legacy.values().stream()
                    .filter(session -> !tokenBlacklistService.isSessionRevoked(userKey, session.getId()))
                    .forEach(sessions::add);
        }
        sessions.sort(Comparator.comparing(UserSessionDto::isCurrent).reversed());
        return sessions;
    }

    @Override
    @Transactional
    public void revokeSession(String username, String sessionId) {
        String userKey = requireUsername(username);
        if (isStableSessionId(sessionId)) {
            int revoked = revokeSessionFamilyUntilStable(userKey, sessionId, "USER_REVOKED_SESSION");
            if (revoked > 0) auditSessionRevocation(userKey, "A session was revoked from account settings");
            return;
        }
        Map<String, UserSessionDto> sessions = legacySessions.get(userKey);
        boolean wasKnown = sessions != null && sessions.remove(sessionId) != null;
        tokenBlacklistService.revokeSession(userKey, sessionId);
        if (wasKnown) auditSessionRevocation(userKey, "A legacy session was revoked from account settings");
    }

    @Override
    @Transactional
    public void revokeAllOtherSessions(String username, HttpServletRequest request) {
        String userKey = requireUsername(username);
        String currentSessionId = sessionIdFromRequest(request);
        if (isStableSessionId(currentSessionId)) {
            int revoked = revokeOtherSessionsUntilStable(userKey, currentSessionId, "USER_REVOKED_OTHER_SESSIONS");
            Map<String, UserSessionDto> legacy = legacySessions.get(userKey);
            if (legacy != null) legacy.clear();
            if (revoked > 0) auditSessionRevocation(userKey, "All other account sessions were revoked");
            return;
        }

        UserSessionDto current = extractLegacySession(request);
        Map<String, UserSessionDto> sessions = legacySessions.get(userKey);
        if (sessions == null) return;
        Set<String> revoked = new HashSet<>(sessions.keySet());
        revoked.remove(current.getId());
        revoked.forEach(id -> {
            sessions.remove(id);
            tokenBlacklistService.revokeSession(userKey, id);
        });
        if (!revoked.isEmpty()) auditSessionRevocation(userKey, "All other legacy account sessions were revoked");
    }

    private void auditSessionRevocation(String username, String details) {
        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TOKEN_REVOKED,
                    username,
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    details,
                    null);
        }
    }

    private int revokeSessionFamilyUntilStable(String username, String sessionId, String reason) {
        int totalRevoked = 0;
        int consecutiveEmptyPasses = 0;
        for (int pass = 0; pass < 10 && consecutiveEmptyPasses < 2; pass++) {
            int revoked = refreshTokenRepository.revokeSession(username, sessionId, Instant.now(), reason);
            totalRevoked += revoked;
            consecutiveEmptyPasses = revoked == 0 ? consecutiveEmptyPasses + 1 : 0;
        }
        return totalRevoked;
    }

    private int revokeOtherSessionsUntilStable(String username, String currentSessionId, String reason) {
        int totalRevoked = 0;
        int consecutiveEmptyPasses = 0;
        for (int pass = 0; pass < 10 && consecutiveEmptyPasses < 2; pass++) {
            int revoked = refreshTokenRepository.revokeOtherSessions(username, currentSessionId, Instant.now(), reason);
            totalRevoked += revoked;
            consecutiveEmptyPasses = revoked == 0 ? consecutiveEmptyPasses + 1 : 0;
        }
        return totalRevoked;
    }

    @Override
    public void registerSession(String username, HttpServletRequest request) {
        if (username == null || request == null || isStableSessionId(sessionIdFromRequest(request))) return;
        UserSessionDto session = extractLegacySession(request);
        legacySessions.computeIfAbsent(requireUsername(username), ignored -> new ConcurrentHashMap<>())
                .put(session.getId(), session);
    }

    @Override
    @Transactional
    public void logout(String username, String jwtToken, HttpServletRequest request) {
        String userKey = requireUsername(username);
        String sessionId = sessionIdFromToken(jwtToken);
        if (isStableSessionId(sessionId)) {
            revokeSessionFamilyUntilStable(userKey, sessionId, "USER_LOGOUT");
        } else if (jwtToken != null && !jwtToken.isBlank()) {
            long remainingLifetime = jwtTokenProvider.getRemainingLifetimeMs(jwtToken);
            if (remainingLifetime > 0) tokenBlacklistService.blacklistToken(jwtToken, remainingLifetime);
        }
        if (request != null) {
            Map<String, UserSessionDto> sessions = legacySessions.get(userKey);
            if (sessions != null) sessions.remove(extractLegacySession(request).getId());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSessionValid(String username, String jwtToken, HttpServletRequest request) {
        if (jwtToken != null && tokenBlacklistService.isTokenBlacklisted(jwtToken)) return false;
        String sessionId = sessionIdFromToken(jwtToken);
        if (isStableSessionId(sessionId)) {
            return refreshTokenRepository.existsByUser_EmailIgnoreCaseAndSessionIdAndRevokedFalseAndExpiresAtAfter(
                    requireUsername(username), sessionId, Instant.now());
        }
        if (username != null && request != null) {
            UserSessionDto current = extractLegacySession(request);
            return !tokenBlacklistService.isSessionRevoked(username, current.getId());
        }
        return true;
    }

    private UserSessionDto toSession(RefreshToken token, boolean current) {
        Instant createdAt = token.getCreatedAt() == null ? Instant.now() : token.getCreatedAt();
        Duration elapsed = Duration.between(createdAt, Instant.now());
        String lastActive = elapsed.toMinutes() < 1 ? "Just now" : elapsed.toHours() < 1
                ? elapsed.toMinutes() + " minutes ago" : elapsed.toDays() < 1
                ? elapsed.toHours() + " hours ago" : elapsed.toDays() + " days ago";
        return UserSessionDto.builder()
                .id(token.getSessionId())
                .device(parseUserAgent(token.getUserAgent()))
                .ip(token.getCreatedByIp())
                .location("Location not verified")
                .lastActive(lastActive)
                .lastActiveIso(createdAt.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                .current(current)
                .status(current ? "Active Now" : "Active")
                .build();
    }

    private UserSessionDto extractLegacySession(HttpServletRequest request) {
        String userAgent = request == null ? "" : request.getHeader("User-Agent");
        String ip = request == null ? "127.0.0.1" : request.getRemoteAddr();
        if (ip == null || ip.isBlank() || "::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) ip = "127.0.0.1";
        String device = parseUserAgent(userAgent);
        String id = "legacy_" + Integer.toHexString(Objects.hash(ip, device)).toLowerCase(java.util.Locale.ROOT);
        return UserSessionDto.builder().id(id).device(device).ip(ip).location("Location not verified")
                .lastActive("Just now").lastActiveIso(DateTimeFormatter.ISO_DATE_TIME.format(java.time.LocalDateTime.now()))
                .current(true).status("Active Now").build();
    }

    private String sessionIdFromRequest(HttpServletRequest request) {
        if (request == null) return null;
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        return sessionIdFromToken(authorization.substring(7).trim());
    }

    private String sessionIdFromToken(String token) {
        if (token == null || token.isBlank()) return null;
        try {
            Object value = jwtTokenProvider.getClaimsFromToken(token).get("sid");
            return value instanceof String sessionId ? sessionId : null;
        } catch (RuntimeException invalidToken) {
            return null;
        }
    }

    private boolean isStableSessionId(String sessionId) {
        if (sessionId == null) return false;
        try {
            UUID.fromString(sessionId);
            return true;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private String requireUsername(String username) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("An authenticated username is required");
        return username.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String parseUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Unknown device";
        String os = userAgent.contains("Windows") ? "Windows" : userAgent.contains("Mac OS") ? "macOS"
                : userAgent.contains("Android") ? "Android" : userAgent.contains("Linux") ? "Linux" : "Unknown OS";
        String browser = userAgent.contains("Edg/") ? "Edge" : userAgent.contains("Chrome/") ? "Chrome"
                : userAgent.contains("Firefox/") ? "Firefox" : userAgent.contains("Safari/") ? "Safari" : "Browser";
        return os + " • " + browser;
    }
}
