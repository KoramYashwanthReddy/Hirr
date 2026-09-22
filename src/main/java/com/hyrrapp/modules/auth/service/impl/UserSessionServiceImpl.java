package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.modules.auth.dto.UserSessionDto;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.auth.service.UserSessionService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSessionServiceImpl implements UserSessionService {

    private final TokenBlacklistService tokenBlacklistService;
    private final JwtTokenProvider jwtTokenProvider;

    // Store active sessions per user (keyed by username -> sessionId -> session)
    private final Map<String, Map<String, UserSessionDto>> userSessionsMap = new ConcurrentHashMap<>();

    @Override
    public List<UserSessionDto> getActiveSessions(String username, HttpServletRequest request) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "admin@hyrr.io";

        Map<String, UserSessionDto> userSessions = userSessionsMap.computeIfAbsent(userKey, k -> new ConcurrentHashMap<>());

        // Extract real session from current incoming HTTP request
        UserSessionDto currentSession = extractCurrentSession(request);

        // Ensure only the current incoming request session is marked as 'current'
        userSessions.values().forEach(s -> {
            s.setCurrent(false);
            if (!"Active Now".equals(s.getStatus())) {
                s.setStatus("Active");
            }
        });

        // Register/update current real session if not revoked
        if (!tokenBlacklistService.isSessionRevoked(userKey, currentSession.getId())) {
            userSessions.put(currentSession.getId(), currentSession);
        }

        List<UserSessionDto> sessionList = new ArrayList<>();
        for (UserSessionDto s : userSessions.values()) {
            if (!tokenBlacklistService.isSessionRevoked(userKey, s.getId())) {
                sessionList.add(s);
            }
        }

        // Sort current active session to top
        sessionList.sort((a, b) -> Boolean.compare(b.isCurrent(), a.isCurrent()));

        return sessionList;
    }

    @Override
    public void revokeSession(String username, String sessionId) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "admin@hyrr.io";
        Map<String, UserSessionDto> userSessions = userSessionsMap.get(userKey);
        if (userSessions != null) {
            userSessions.remove(sessionId);
        }
        tokenBlacklistService.revokeSession(userKey, sessionId);
        log.info("Active session {} revoked for user {}", sessionId, userKey);
    }

    @Override
    public void revokeAllOtherSessions(String username, HttpServletRequest request) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "admin@hyrr.io";
        UserSessionDto currentSession = extractCurrentSession(request);

        Map<String, UserSessionDto> userSessions = userSessionsMap.get(userKey);
        if (userSessions != null) {
            Set<String> toRemove = new HashSet<>();
            for (String sessId : userSessions.keySet()) {
                if (!sessId.equals(currentSession.getId())) {
                    toRemove.add(sessId);
                }
            }
            for (String sessId : toRemove) {
                userSessions.remove(sessId);
                tokenBlacklistService.revokeSession(userKey, sessId);
            }
        }
        log.info("Revoked all other sessions for user {}", userKey);
    }

    @Override
    public void registerSession(String username, HttpServletRequest request) {
        getActiveSessions(username, request);
    }

    @Override
    public void logout(String username, String jwtToken, HttpServletRequest request) {
        String userKey = (username != null && !username.isBlank()) ? username.toLowerCase() : "unknown";

        if (jwtToken != null && !jwtToken.isBlank()) {
            long duration = jwtTokenProvider != null ? jwtTokenProvider.getExpirationMs() : 86400000L;
            tokenBlacklistService.blacklistToken(jwtToken, duration);
        }

        if (request != null) {
            UserSessionDto currentSession = extractCurrentSession(request);
            revokeSession(userKey, currentSession.getId());
        }

        log.info("Logout completed & token blacklisted for user {}", userKey);
    }

    @Override
    public boolean isSessionValid(String username, String jwtToken, HttpServletRequest request) {
        if (jwtToken != null && tokenBlacklistService.isTokenBlacklisted(jwtToken)) {
            return false;
        }
        if (username != null && request != null) {
            UserSessionDto currentSession = extractCurrentSession(request);
            if (tokenBlacklistService.isSessionRevoked(username, currentSession.getId())) {
                return false;
            }
        }
        return true;
    }

    private UserSessionDto extractCurrentSession(HttpServletRequest request) {
        String userAgent = request != null ? request.getHeader("User-Agent") : "";
        String clientIp = extractClientIp(request);
        String deviceName = parseUserAgent(userAgent);

        String sessionId = "sess_" + Integer.toHexString(Objects.hash(clientIp, deviceName)).toLowerCase();

        return UserSessionDto.builder()
                .id(sessionId)
                .device(deviceName)
                .ip(clientIp)
                .location(resolveLocation(clientIp))
                .lastActive("Just now")
                .lastActiveIso(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                .current(true)
                .status("Active Now")
                .build();
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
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
            return "Local Workstation (Internal)";
        }
        return "Location Verified (" + ip + ")";
    }

    private String parseUserAgent(String ua) {
        if (ua == null || ua.isBlank()) {
            return "Unknown Device / Browser";
        }

        String os = "Unknown OS";
        if (ua.contains("Windows NT 10.0") || ua.contains("Windows NT 11.0") || ua.contains("Windows")) {
            os = "Windows 11/10";
        } else if (ua.contains("Mac OS X") || ua.contains("Macintosh")) {
            os = "macOS";
        } else if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iOS")) {
            os = "iOS";
        } else if (ua.contains("Android")) {
            os = "Android";
        } else if (ua.contains("Linux")) {
            os = "Linux";
        }

        String browser = "Browser";
        if (ua.contains("Edg/")) {
            String version = getVersion(ua, "Edg/");
            browser = "Microsoft Edge" + (version.isEmpty() ? "" : " " + version);
        } else if (ua.contains("Chrome/")) {
            String version = getVersion(ua, "Chrome/");
            browser = "Google Chrome" + (version.isEmpty() ? "" : " " + version);
        } else if (ua.contains("Firefox/")) {
            String version = getVersion(ua, "Firefox/");
            browser = "Mozilla Firefox" + (version.isEmpty() ? "" : " " + version);
        } else if (ua.contains("Safari/") && !ua.contains("Chrome")) {
            String version = getVersion(ua, "Version/");
            browser = "Safari" + (version.isEmpty() ? "" : " " + version);
        }

        return os + " • " + browser;
    }

    private String getVersion(String ua, String key) {
        try {
            int idx = ua.indexOf(key);
            if (idx != -1) {
                String sub = ua.substring(idx + key.length());
                int spaceOrSlash = sub.indexOf(" ");
                if (spaceOrSlash != -1) sub = sub.substring(0, spaceOrSlash);
                int dotIdx = sub.indexOf(".");
                if (dotIdx != -1) return sub.substring(0, dotIdx);
                return sub;
            }
        } catch (Exception e) {}
        return "";
    }
}
