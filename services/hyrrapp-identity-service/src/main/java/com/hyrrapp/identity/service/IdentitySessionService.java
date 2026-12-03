package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.identity.dto.UserSessionDto;
import com.hyrrapp.identity.entity.IdentityRefreshToken;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityRefreshTokenRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentitySessionService {

    private final IdentityRefreshTokenRepository refreshTokenRepository;
    private final IdentityUserRepository userRepository;
    private final IdentityRefreshTokenService refreshTokenService;
    private final IdentityJwtTokenProvider tokenProvider;

    @Transactional(readOnly = true)
    public List<UserSessionDto> getActiveSessions(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        List<IdentityRefreshToken> tokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        List<UserSessionDto> sessions = new ArrayList<>();
        Long currentSessionId = getCurrentSessionId(request);

        for (IdentityRefreshToken token : tokens) {
            if (!token.isExpired()) {
                sessions.add(UserSessionDto.builder()
                        .sessionId(String.valueOf(token.getId()))
                        .deviceInfo(token.getUserAgent() != null ? token.getUserAgent() : "Standard Browser Session")
                        .ipAddress(token.getCreatedByIp() != null ? token.getCreatedByIp() : "127.0.0.1")
                        .createdAt(token.getCreatedAt())
                        .lastActiveAt(token.getCreatedAt())
                        .current(token.getId().equals(currentSessionId))
                        .build());
            }
        }
        return sessions;
    }

    @Transactional
    public void revokeSession(String email, String sessionId) {
        final Long id;
        try {
            id = Long.parseLong(sessionId);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Session ID must be a positive integer");
        }
        if (id <= 0) {
            throw new BadRequestException("Session ID must be a positive integer");
        }

        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user != null && refreshTokenService.revokeUserSessionChain(
                user.getId(), id, "USER_SESSION_REVOKED")) {
            log.info("Session revoked for user ID {}", user.getId());
        }
    }

    @Transactional
    public void revokeAllOtherSessions(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user != null) {
            Long currentSessionId = getCurrentSessionId(request);
            refreshTokenService.revokeAllUserTokensExceptSession(
                    user.getId(), currentSessionId, "USER_REVOKED_OTHER_SESSIONS");
            log.info("Other sessions revoked for user: {}", email);
        }
    }

    @Transactional
    public void logout(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        Long currentSessionId = getCurrentSessionId(request);
        if (user != null && currentSessionId != null
                && refreshTokenService.revokeUserSessionChain(user.getId(), currentSessionId, "LOGOUT")) {
            log.info("Current session revoked for user ID {}", user.getId());
        }
    }

    private Long getCurrentSessionId(HttpServletRequest request) {
        if (request == null) return null;
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        try {
            Object sessionId = tokenProvider.getClaimsFromToken(authorization.substring(7)).get("sid");
            return sessionId instanceof Number number ? number.longValue() : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
