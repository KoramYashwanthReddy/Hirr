package com.hyrrapp.modules.auth.service;

import com.hyrrapp.modules.auth.entity.OAuthProvider;

public interface OAuthStateService {
    String generateState(OAuthProvider provider, String codeVerifier);
    String generateCodeVerifier();
    String generateCodeChallenge(String codeVerifier);
    String validateAndConsumeState(String state, OAuthProvider expectedProvider);
}