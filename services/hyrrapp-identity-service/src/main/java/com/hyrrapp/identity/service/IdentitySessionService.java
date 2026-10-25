package com.hyrrapp.identity.service;

import com.hyrrapp.identity.dto.UserSessionDto;
import com.hyrrapp.identity.entity.IdentityRefreshToken;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityRefreshTokenRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentitySessionService {

    private final IdentityRefreshTokenRepository refreshTokenRepository;
    private final IdentityUserRepository userRepository;
    private final IdentityRefreshTokenService refreshTokenService;

    @Transactional(readOnly = true)
    public List<UserSessionDto> getActiveSessions(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        List<IdentityRefreshToken> tokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        List<UserSessionDto> sessions = new ArrayList<>();

        for (IdentityRefreshToken token : tokens) {
            if (!token.isExpired()) {
                sessions.add(UserSessionDto.builder()
                        .sessionId(String.valueOf(token.getId()))
                        .deviceInfo(token.getUserAgent() != null ? token.getUserAgent() : "Standard Browser Session")
                        .ipAddress(token.getCreatedByIp() != null ? token.getCreatedByIp() : "127.0.0.1")
                        .createdAt(token.getCreatedAt())
                        .lastActiveAt(token.getCreatedAt())
                        .current(false)
                        .build());
            }
        }
        return sessions;
    }

    @Transactional
    public void revokeSession(String email, String sessionId) {
        try {
            Long id = Long.parseLong(sessionId);
            refreshTokenRepository.findById(id).ifPresent(token -> {
                if (token.getUser().getEmail().equalsIgnoreCase(email)) {
                    token.setRevoked(true);
                    token.setRevokedAt(Instant.now());
                    token.setRevokedReason("USER_SESSION_REVOKED");
                    refreshTokenRepository.save(token);
                    log.info("Session {} revoked for user {}", sessionId, email);
                }
            });
        } catch (NumberFormatException e) {
            log.warn("Invalid session id: {}", sessionId);
        }
    }

    @Transactional
    public void revokeAllOtherSessions(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user != null) {
            refreshTokenService.revokeAllUserTokens(user.getId(), "USER_REVOKED_ALL_SESSIONS");
            log.info("All sessions revoked for user: {}", email);
        }
    }

    @Transactional
    public void logout(String email, HttpServletRequest request) {
        IdentityUser user = userRepository.findByEmail(email).orElse(null);
        if (user != null) {
            refreshTokenService.revokeAllUserTokens(user.getId(), "LOGOUT");
            log.info("User {} logged out, refresh tokens invalidated", email);
        }
    }
}
