package com.hyrrapp.common.orchestration.entity;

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
@Table(name = "support_network_policies")
public class SupportNetworkPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "target_service_id", nullable = false, length = 64)
    private String targetServiceId;

    @Column(name = "policy_type", nullable = false, length = 32)
    private String policyType;

    @Column(name = "allowed_ingress_sources", nullable = false, length = 255)
    private String allowedIngressSources;

    @Column(name = "allowed_egress_destinations", nullable = false, length = 255)
    private String allowedEgressDestinations;

    @Column(name = "allowed_ports", nullable = false, length = 128)
    private String allowedPorts;

    @Column(name = "tls_required", nullable = false)
    private Boolean tlsRequired;

    @Column(name = "is_public_exposure", nullable = false)
    private Boolean isPublicExposure;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
    }
}

