package com.hyrrapp.modules.identity.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "identity_provider_configurations", indexes = {
        @Index(name = "idx_identity_provider_company", columnList = "company_id"),
        @Index(name = "idx_identity_provider_issuer", columnList = "issuer", unique = true)
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class IdentityProviderConfiguration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "company_id") private Company company;
    @Column(nullable = false, length = 100) private String displayName;
    @Column(nullable = false, length = 500) private String issuer;
    @Column(nullable = false, length = 200) private String clientId;
    @Column(name = "encrypted_client_secret", columnDefinition = "TEXT") @ToString.Exclude private String encryptedClientSecret;
    @Column(nullable = false, length = 1000) private String redirectUri;
    @Column(nullable = false) @Builder.Default private boolean enabled = false;
    @Column(nullable = false) @Builder.Default private boolean allowAccountLinking = true;
    @Column(nullable = false) @Builder.Default private boolean allowJustInTimeProvisioning = false;
    @Column(length = 500) private String allowedEmailDomains;
    @Column(nullable = false, length = 30) @Builder.Default private String status = "DRAFT";
    @Column private LocalDateTime lastSuccessfulAuthentication;
    @Column private LocalDateTime lastFailedAuthentication;
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private LocalDateTime updatedAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }
}
