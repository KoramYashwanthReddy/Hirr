package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "api_integration_configs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiIntegrationConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "integration_key", unique = true, nullable = false)
    private String integrationKey; // GOOGLE_OAUTH, POSTGRESQL_DB, SMTP_GATEWAY, REST_API_V1

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "subtitle")
    private String subtitle;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "status", nullable = false)
    private String status; // CONNECTED, ACTIVE, DISCONNECTED, INACTIVE, ERROR

    @Column(name = "status_color")
    private String statusColor; // green, purple, red, gray

    // Google OAuth properties
    @Column(name = "client_id")
    private String clientId;

    @Column(name = "client_secret")
    private String clientSecret;

    @Column(name = "redirect_uri")
    private String redirectUri;

    // Database properties
    @Column(name = "db_host")
    private String dbHost;

    @Column(name = "db_port")
    private Integer dbPort;

    @Column(name = "db_name")
    private String dbName;

    @Column(name = "db_username")
    private String dbUsername;

    @Column(name = "db_password")
    private String dbPassword;

    @Column(name = "connection_url", length = 1000)
    private String connectionUrl;

    @Column(name = "connection_speed")
    private String connectionSpeed; // e.g. "Connection successful • 1.2 ms"

    // SMTP properties
    @Column(name = "smtp_host")
    private String smtpHost;

    @Column(name = "smtp_port")
    private Integer smtpPort;

    @Column(name = "smtp_username")
    private String smtpUsername;

    @Column(name = "smtp_password")
    private String smtpPassword;

    @Column(name = "smtp_encryption")
    private String smtpEncryption; // TLS, SSL, NONE

    // REST API properties
    @Column(name = "base_url")
    private String baseUrl;

    @Column(name = "api_key")
    private String apiKey;

    @Column(name = "rate_limit")
    private String rateLimit; // e.g. "1000 requests / hour"

    @Column(name = "last_verified")
    private String lastVerified; // e.g. "Sep 4, 2026 10:42 PM"

    @Column(name = "last_verified_message")
    private String lastVerifiedMessage;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void onSave() {
        this.updatedAt = LocalDateTime.now();
    }
}
