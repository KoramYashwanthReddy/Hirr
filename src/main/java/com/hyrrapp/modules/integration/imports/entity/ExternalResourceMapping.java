package com.hyrrapp.modules.integration.imports.entity;

import com.hyrrapp.modules.integration.imports.model.ImportResourceType;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "integration_external_resource_mappings",
        uniqueConstraints = @UniqueConstraint(name = "uk_external_mapping_identity",
                columnNames = {"instance_id", "resource_type", "external_resource_id"}),
        indexes = @Index(name = "idx_external_mapping_internal", columnList = "internal_resource_type, internal_resource_id"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ExternalResourceMapping {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "provider_id", nullable = false, length = 64) private String providerId;
    @Column(name = "instance_id", nullable = false) private Long instanceId;
    @Enumerated(EnumType.STRING) @Column(name = "resource_type", nullable = false, length = 30) private ImportResourceType resourceType;
    @Column(name = "external_resource_id", nullable = false, length = 200) private String externalResourceId;
    @Column(name = "internal_resource_type", nullable = false, length = 40) private String internalResourceType;
    @Column(name = "internal_resource_id", nullable = false) private Long internalResourceId;
    @Column(name = "company_id") private Long companyId;
    @Column(name = "last_imported_at") private LocalDateTime lastImportedAt;
    @Column(name = "last_external_updated_at") private LocalDateTime lastExternalUpdatedAt;
    @Column(name = "status", nullable = false, length = 30) @Builder.Default private String status = "ACTIVE";
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @Version private Long version;
    @PrePersist void onCreate() { var now = LocalDateTime.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }
}
