package com.hyrrapp.common.secrets.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_credential_rotation_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppCredentialRotationJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rotation_id", length = 80, nullable = false, unique = true)
    private String rotationId;

    @Column(name = "secret_key", length = 120, nullable = false)
    private String secretKey;

    @Column(name = "from_version", nullable = false)
    private Integer fromVersion;

    @Column(name = "to_version", nullable = false)
    private Integer toVersion;

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "INITIATED"; // INITIATED, IN_PROGRESS, COMPLETED, ROLLED_BACK, FAILED

    @Column(name = "rotated_by", length = 100, nullable = false)
    private String rotatedBy;

    @Column(name = "verification_outcome", length = 255)
    private String verificationOutcome;

    @Column(name = "overlap_window_minutes", nullable = false)
    @Builder.Default
    private Integer overlapWindowMinutes = 1440;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @PrePersist
    public void onPrePersist() {
        if (startedAt == null) startedAt = Instant.now();
    }
}

