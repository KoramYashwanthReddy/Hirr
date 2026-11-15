package com.hyrrapp.common.sso.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_sso_federated_identities",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sso_fed_config_subject", columnNames = {"config_id", "external_subject"})
        },
        indexes = {
                @Index(name = "idx_sso_fed_user_id", columnList = "user_id"),
                @Index(name = "idx_sso_fed_company_id", columnList = "company_id"),
                @Index(name = "idx_sso_fed_email", columnList = "email")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoFederatedIdentityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "federated_identity_id", nullable = false, unique = true, length = 64)
    private String federatedIdentityId;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "external_issuer", nullable = false, length = 500)
    private String externalIssuer;

    @Column(name = "external_subject", nullable = false, length = 255)
    private String externalSubject;

    @Column(name = "email", nullable = false, length = 120)
    private String email;

    @Column(name = "first_name", length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, SUSPENDED, UNLINKED

    @Column(name = "first_authenticated_at", nullable = false)
    @Builder.Default
    private Instant firstAuthenticatedAt = Instant.now();

    @Column(name = "last_authenticated_at", nullable = false)
    @Builder.Default
    private Instant lastAuthenticatedAt = Instant.now();

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

