package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationCardDto {
    private Long id;
    private String integrationKey;
    private String name;
    private String subtitle;
    private String description;
    private String status;
    private String statusColor;

    // Google OAuth fields
    private String clientId;
    private String clientSecret;
    private String redirectUri;

    // PostgreSQL fields
    private String host;
    private Integer port;
    private String database;
    private String username;
    private String password;
    private String connectionUrl;
    private String connectionSpeed;

    // SMTP fields
    private String smtpHost;
    private Integer smtpPort;
    private String smtpUsername;
    private String smtpPassword;
    private String encryption;

    // REST API fields
    private String baseUrl;
    private String apiKey;
    private String rateLimit;

    // Common info
    private String lastVerified;
    private String lastVerifiedMessage;
}
