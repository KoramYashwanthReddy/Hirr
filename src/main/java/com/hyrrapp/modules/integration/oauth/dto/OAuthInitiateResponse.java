package com.hyrrapp.modules.integration.oauth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthInitiateResponse {

    private String transactionId;
    private String authorizationUrl;
    private String providerId;
    private String state;
    private LocalDateTime expiresAt;
}
