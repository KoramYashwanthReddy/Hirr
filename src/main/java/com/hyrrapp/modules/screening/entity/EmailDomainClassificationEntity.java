package com.hyrrapp.modules.screening.entity;

import com.hyrrapp.modules.screening.model.DomainClassification;
import com.hyrrapp.modules.screening.model.DomainIntelligenceSourceType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "email_domain_classifications",
        indexes = {
                @Index(name = "idx_email_domain_class", columnList = "classification"),
                @Index(name = "idx_email_domain_active", columnList = "active"),
                @Index(name = "idx_email_domain_name", columnList = "domain", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailDomainClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "domain", nullable = false, unique = true, length = 255)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification", nullable = false, length = 50)
    @Builder.Default
    private DomainClassification classification = DomainClassification.UNKNOWN;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 50)
    @Builder.Default
    private DomainIntelligenceSourceType sourceType = DomainIntelligenceSourceType.APPROVED_LOCAL_LIST;

    @Column(name = "source_reference", length = 100)
    private String sourceReference;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "effective_at", nullable = false)
    @Builder.Default
    private LocalDateTime effectiveAt = LocalDateTime.now();

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_checked_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastCheckedAt = LocalDateTime.now();

    @Column(name = "version", nullable = false, length = 50)
    @Builder.Default
    private String version = "v1.0.0";

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.effectiveAt == null) {
            this.effectiveAt = LocalDateTime.now();
        }
        if (this.lastCheckedAt == null) {
            this.lastCheckedAt = LocalDateTime.now();
        }
        if (this.domain != null) {
            this.domain = this.domain.trim().toLowerCase();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.domain != null) {
            this.domain = this.domain.trim().toLowerCase();
        }
    }
}

