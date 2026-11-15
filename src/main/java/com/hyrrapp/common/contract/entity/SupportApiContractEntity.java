package com.hyrrapp.common.contract.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_api_contracts")
public class SupportApiContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false, unique = true, length = 64)
    private String contractId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "api_path", nullable = false, length = 255)
    private String apiPath;

    @Column(name = "http_method", nullable = false, length = 16)
    private String httpMethod;

    @Column(name = "contract_version", nullable = false, length = 32)
    private String contractVersion;

    @Column(name = "provider_service", nullable = false, length = 128)
    private String providerService;

    @Column(name = "consumer_services", columnDefinition = "TEXT")
    private String consumerServices;

    @Column(name = "classification", nullable = false, length = 64)
    private String classification;

    @Column(name = "schema_definition", nullable = false, columnDefinition = "TEXT")
    private String schemaDefinition;

    @Column(name = "request_schema", columnDefinition = "TEXT")
    private String requestSchema;

    @Column(name = "response_schema", columnDefinition = "TEXT")
    private String responseSchema;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "auth_requirement", nullable = false, length = 64)
    private String authRequirement;

    @Column(name = "required_roles", length = 255)
    private String requiredRoles;

    @Column(name = "tenant_isolation_required", nullable = false)
    private Boolean tenantIsolationRequired;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
        if (status == null) {
            status = "ACTIVE";
        }
        if (authRequirement == null) {
            authRequirement = "AUTHENTICATED";
        }
        if (tenantIsolationRequired == null) {
            tenantIsolationRequired = true;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

