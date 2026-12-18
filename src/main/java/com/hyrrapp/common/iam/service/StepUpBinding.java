package com.hyrrapp.common.iam.service;

import com.hyrrapp.mfa.JdbcFactors;
import com.hyrrapp.mfa.Passkeys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StepUpBinding {
    private final JdbcFactors factors;
    private final HttpServletRequest request;

    public void verify(long userId, String scope, JdbcFactors.Proof proof) {
        if (factors.isEnabled()) factors.authorize(userId, request.getHeader("Origin"), "iam:" + scope, proof);
    }

    public String storageKey(String raw) {
        if (!raw.startsWith("STEPUP-VERIFIED-")) throw new AccessDeniedException("Verified step-up required.");
        String bearer = request.getHeader("Authorization");
        if (bearer == null || bearer.isBlank()) throw new AccessDeniedException("Authenticated session required.");
        return Passkeys.digest(raw + "\n" + bearer + "\n" + request.getHeader("X-Company-ID"));
    }
}
