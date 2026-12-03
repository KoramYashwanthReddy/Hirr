package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.RefreshTokenResult;
import com.hyrrapp.modules.auth.entity.User;
import jakarta.servlet.http.HttpServletRequest;

public interface RefreshTokenService {

    RefreshTokenResult createRefreshToken(User user, HttpServletRequest request);

    RefreshTokenResult createRefreshToken(User user, HttpServletRequest request, String sessionId);

    AuthResponse rotateRefreshToken(String rawRefreshToken, HttpServletRequest request);

    void revokeToken(String rawRefreshToken, String reason);

    void revokeAllUserTokens(Long userId, String reason);

    String hashToken(String rawToken);
}
