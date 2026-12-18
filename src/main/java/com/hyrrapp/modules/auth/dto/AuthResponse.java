package com.hyrrapp.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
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

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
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

    /** EMAIL_OTP is a compatibility recovery step; TOTP is an authenticator factor. */
    private String twoFactorMethod;

    /** Short-lived token that links the pending 2FA session. Consumed on verify. */
    private String tempToken;

    /** Server-side snapshot used to reject a 2FA challenge if credentials change during sign-in. */
    @JsonIgnore
    private Long twoFactorCredentialVersion;

    /** Internal account key for challenge orchestration; never serialized. */
    @JsonIgnore
    private Long twoFactorUserId;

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
        return twoFactorRequired(tempToken, maskedEmail, "EMAIL_OTP");
    }

    public static AuthResponse twoFactorRequired(String tempToken, String maskedEmail, String method) {
        return AuthResponse.builder()
                .requiresTwoFactor(true)
                .tempToken(tempToken)
                .twoFactorEmail(maskedEmail)
                .twoFactorMethod(method)
                .build();
    }
}

