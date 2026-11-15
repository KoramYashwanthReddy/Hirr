package com.hyrrapp.common.sso.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_sso_configurations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sso_config_company_domain", columnNames = {"company_id", "corporate_domain"})
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoConfigurationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "config_id", nullable = false, unique = true, length = 64)
    private String configId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "idp_type", nullable = false, length = 32)
    private String idpType; // OKTA, MICROSOFT_ENTRA, GOOGLE_WORKSPACE, OIDC_GENERIC

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "issuer_url", nullable = false, length = 500)
    private String issuerUrl;

    @Column(name = "client_id", nullable = false, length = 255)
    private String clientId;

    @Column(name = "client_secret_encrypted", length = 500)
    private String clientSecretEncrypted;

    @Column(name = "authorization_endpoint", nullable = false, length = 500)
    private String authorizationEndpoint;

    @Column(name = "token_endpoint", nullable = false, length = 500)
    private String tokenEndpoint;

    @Column(name = "userinfo_endpoint", length = 500)
    private String userinfoEndpoint;

    @Column(name = "jwks_uri", nullable = false, length = 500)
    private String jwksUri;

    @Column(name = "corporate_domain", nullable = false, length = 120)
    private String corporateDomain;

    @Column(name = "enforcement_mode", nullable = false, length = 32)
    @Builder.Default
    private String enforcementMode = "OPTIONAL"; // OPTIONAL, REQUIRED_FOR_MEMBERS, DISABLED

    @Column(name = "provisioning_mode", nullable = false, length = 32)
    @Builder.Default
    private String provisioningMode = "JIT_AND_SCIM"; // JUST_IN_TIME, SCIM_ONLY, JIT_AND_SCIM, MANUAL

    @Column(name = "default_company_role", nullable = false, length = 32)
    @Builder.Default
    private String defaultCompanyRole = "INTERVIEWER";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, PENDING_VALIDATION, VALIDATED, ACTIVE, DISABLED, VALIDATION_FAILED

    @Column(name = "last_validated_at")
    private Instant lastValidatedAt;

    @Column(name = "last_auth_at")
    private Instant lastAuthAt;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

