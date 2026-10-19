package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "secret_rotation_history", indexes = {
        @Index(name = "idx_secret_rotation_key", columnList = "secret_key, created_at DESC"),
        @Index(name = "idx_secret_rotation_status", columnList = "rotation_status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretRotationHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "secret_key", nullable = false, length = 100)
    private String secretKey;

    @Column(nullable = false, length = 50)
    private String category;

    @Column(name = "key_version", nullable = false, length = 20)
    @Builder.Default
    private String keyVersion = "v1";

    @Column(name = "rotated_by", nullable = false, length = 150)
    private String rotatedBy;

    @Column(name = "rotation_status", nullable = false, length = 30)
    private String rotationStatus;

    @Column(length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
