package com.hyrrapp.identity.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
    @Builder.Default
    private String tokenType = "Bearer";
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String refreshToken;
    private Long expiresIn;
    private UserResponse user;

    private boolean requiresTwoFactor;
    private String tempToken;
    private String twoFactorEmail;
    private String twoFactorMethod;

    public static AuthResponse of(String accessToken, Long expiresIn, UserResponse user) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(user)
                .build();
    }

    public static AuthResponse of(String accessToken, String refreshToken, Long expiresIn, UserResponse user) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .refreshToken(refreshToken)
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
