package com.hyrrapp.modules.integration.entity;

import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_providers",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integration_providers_provider_id", columnNames = {"provider_id"})
        },
        indexes = {
                @Index(name = "idx_integ_prov_category", columnList = "category"),
                @Index(name = "idx_integ_prov_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationProvider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private IntegrationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_type", nullable = false, length = 30)
    private IntegrationAuthType authType;

    /**
     * Comma-separated list of supported scopes: e.g. "PLATFORM,COMPANY,PERSONAL_USER"
     */
    @Column(name = "supported_scopes", nullable = false, length = 150)
    private String supportedScopes;

    @Column(name = "detailed_description", length = 2000)
    private String detailedDescription;

    @Column(name = "provider_type", length = 50)
    @Builder.Default
    private String providerType = "EXTERNAL_SERVICE";

    /**
     * Comma-separated list of supported capabilities: e.g. "VIEW_CATALOG,CONNECT_ACCOUNT,TEST_CONNECTION"
     */
    @Column(name = "supported_capabilities", length = 500)
    private String supportedCapabilities;

    @Column(name = "docs_url", length = 300)
    private String docsUrl;

    @Column(name = "website_url", length = 300)
    private String websiteUrl;

    @Column(name = "icon_key", length = 50)
    private String iconKey;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "ACTIVE"; // DRAFT, ACTIVE, DEPRECATED, DISABLED

    @Column(name = "adapter_implemented", nullable = false)
    @Builder.Default
    private Boolean adapterImplemented = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = "ACTIVE";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
