package com.hyrrapp.modules.jobs.postlaunch.entity;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit record for defect state transitions and assignments (Module 50).
 */
@Entity
@Table(
        name = "trusted_job_search_defect_audits",
        indexes = {
                @Index(name = "idx_tjsda_defect_id", columnList = "defect_id, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustedJobSearchDefectAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "defect_id", nullable = false)
    private Long defectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 50)
    private DefectStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 50)
    private DefectStatus toStatus;

    @Column(name = "changed_by", nullable = false, length = 150)
    private String changedBy;

    @Column(name = "action_note", length = 1000)
    private String actionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

