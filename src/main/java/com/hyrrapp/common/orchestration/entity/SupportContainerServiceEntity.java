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
@Table(name = "support_container_services")
public class SupportContainerServiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_id", nullable = false, unique = true, length = 64)
    private String serviceId;

    @Column(name = "cluster_id", nullable = false, length = 64)
    private String clusterId;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(name = "image_reference", nullable = false, length = 255)
    private String imageReference;

    @Column(name = "image_digest", nullable = false, length = 64)
    private String imageDigest;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "container_port", nullable = false)
    private Integer containerPort;

    @Column(name = "host_port")
    private Integer hostPort;

    @Column(name = "run_as_user", nullable = false, length = 64)
    private String runAsUser;

    @Column(name = "cpu_limit", nullable = false, length = 32)
    private String cpuLimit;

    @Column(name = "memory_limit", nullable = false, length = 32)
    private String memoryLimit;

    @Column(name = "replicas", nullable = false)
    private Integer replicas;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "health_status", nullable = false, length = 32)
    private String healthStatus;

    @Column(name = "liveness_probe_path", nullable = false, length = 128)
    private String livenessProbePath;

    @Column(name = "readiness_probe_path", nullable = false, length = 128)
    private String readinessProbePath;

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

