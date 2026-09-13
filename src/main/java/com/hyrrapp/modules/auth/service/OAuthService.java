package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.entity.OAuthProvider;

public interface OAuthService {
    OAuthInitResponse getAuthUrl(OAuthProvider provider);
    AuthResponse processCallback(OAuthProvider provider, String code, String state);
}