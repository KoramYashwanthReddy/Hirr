package com.hyrrapp.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthResponse {

    private String accessToken;

    private String refreshToken;

    @Builder.Default
    private String tokenType = "Bearer";

    private Long expiresIn;

    private UserResponse user;

    /** True when credentials are correct but 2FA verification is still required. */
    @Builder.Default
    private boolean requiresTwoFactor = false;

    /** Masked email hint shown on the 2FA screen, e.g. "k***@gmail.com" */
    private String twoFactorEmail;

    /** Short-lived token that links the pending 2FA session. Consumed on verify. */
    private String tempToken;

    public static AuthResponse of(String accessToken, long expiresIn, UserResponse user) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(user)
                .build();
    }

    public static AuthResponse of(String accessToken, String refreshToken, long expiresIn, UserResponse user) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(user)
                .build();
    }

    public static AuthResponse twoFactorRequired(String tempToken, String maskedEmail) {
        return AuthResponse.builder()
                .requiresTwoFactor(true)
                .tempToken(tempToken)
                .twoFactorEmail(maskedEmail)
                .build();
    }
}

