package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UpdateGoogleOauthRequest {
    @NotBlank(message = "Client ID is required")
    private String clientId;

    @NotBlank(message = "Client Secret is required")
    private String clientSecret;

    @NotBlank(message = "Redirect URI is required")
    private String redirectUri;
}
