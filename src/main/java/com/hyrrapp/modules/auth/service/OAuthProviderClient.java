package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
import com.hyrrapp.modules.auth.entity.OAuthProvider;

public interface OAuthProviderClient {
    OAuthProvider getProvider();
    boolean isEnabled();
    String buildAuthorizationUrl(String state, String codeChallenge);
    OAuthUserInfo fetchUserInfo(String code, String codeVerifier);
}