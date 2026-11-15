package com.hyrrapp.common.sso.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoCallbackRequest {
    @NotBlank(message = "Authorization code or ID token is required")
    private String code;

    @NotBlank(message = "State parameter is required for CSRF protection")
    private String state;

    private String idToken; // Optional direct or simulated token
    private List<String> groups; // Optional SAML/OIDC group claims
}

