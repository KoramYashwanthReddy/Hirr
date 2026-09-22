package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.UserSessionDto;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

public interface UserSessionService {
    List<UserSessionDto> getActiveSessions(String username, HttpServletRequest request);
    void revokeSession(String username, String sessionId);
    void revokeAllOtherSessions(String username, HttpServletRequest request);
    void registerSession(String username, HttpServletRequest request);
    void logout(String username, String jwtToken, HttpServletRequest request);
    boolean isSessionValid(String username, String jwtToken, HttpServletRequest request);
}
