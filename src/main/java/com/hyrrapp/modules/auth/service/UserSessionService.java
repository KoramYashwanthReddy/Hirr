package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.UserSessionDto;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

public interface UserSessionService {
    List<UserSessionDto> getActiveSessions(String username, HttpServletRequest request);
    void revokeSession(String username, String sessionId);
    void registerSession(String username, HttpServletRequest request);
}
