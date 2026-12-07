package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

public interface OAuthService {
    OAuthInitResponse getAuthUrl(OAuthProvider provider);
    OAuthInitResponse getAuthUrl(OAuthProvider provider, String browserBinding);
    AuthResponse processCallback(OAuthProvider provider, String code, String state);

    default AuthResponse processCallback(OAuthProvider provider, String code, String state, HttpServletRequest request) {
        return processCallback(provider, code, state);
    }

    default AuthResponse processCallback(OAuthProvider provider, String code, String state,
                                         HttpServletRequest request, String browserBinding) {
        return processCallback(provider, code, state, request);
    }

    default void linkProvider(Long userId, OAuthProvider provider, String code, String state, String browserBinding) {
        throw new UnsupportedOperationException("OAuth provider linking is not implemented");
    }

    default List<OAuthProvider> getLinkedProviders(Long userId) {
        return List.of();
    }
}
