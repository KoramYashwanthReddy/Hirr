package com.hyrrapp.modules.calendar.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calendar_privacy_requests",
        indexes = {
                @Index(name = "idx_cal_priv_requests_email", columnList = "target_email"),
                @Index(name = "idx_cal_priv_requests_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalendarPrivacyRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_type", nullable = false, length = 50)
    private String requestType; // SAR_EXPORT, CANDIDATE_ANONYMIZATION, RETENTION_PURGE

    @Column(name = "target_email", nullable = false, length = 255)
    private String targetEmail;

    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "requested_by", nullable = false, length = 255)
    private String requestedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(name = "records_affected", nullable = false)
    @Builder.Default
    private Integer recordsAffected = 0;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.completedAt == null) {
            this.completedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "COMPLETED";
        }
        if (this.recordsAffected == null) {
            this.recordsAffected = 0;
        }
    }
}
