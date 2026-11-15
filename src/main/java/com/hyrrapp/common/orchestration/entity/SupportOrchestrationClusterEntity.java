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
@Table(name = "support_orchestration_clusters")
public class SupportOrchestrationClusterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cluster_id", nullable = false, unique = true, length = 64)
    private String clusterId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "orchestration_type", nullable = false, length = 64)
    private String orchestrationType;

    @Column(name = "environment", nullable = false, length = 64)
    private String environment;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "node_count", nullable = false)
    private Integer nodeCount;

    @Column(name = "active_services_count", nullable = false)
    private Integer activeServicesCount;

    @Column(name = "network_mode", nullable = false, length = 64)
    private String networkMode;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

