package com.hyrrapp.common.secrets.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_secrets_metadata")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppSecretMetadataEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "secret_key", length = 120, nullable = false, unique = true)
    private String secretKey;

    @Column(name = "category", length = 60, nullable = false)
    private String category;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "active_version", nullable = false)
    @Builder.Default
    private Integer activeVersion = 1;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "rotation_interval_days", nullable = false)
    @Builder.Default
    private Integer rotationIntervalDays = 90;

    @Column(name = "last_rotated_at")
    private Instant lastRotatedAt;

    @Column(name = "next_rotation_due")
    private Instant nextRotationDue;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = Instant.now();
    }
}

