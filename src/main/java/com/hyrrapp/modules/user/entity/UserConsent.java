package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_consents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_user_consents_user_type", columnNames = {"user_id", "consent_type"})
        },
        indexes = {
                @Index(name = "idx_user_consents_user_id", columnList = "user_id"),
                @Index(name = "idx_user_consents_type", columnList = "consent_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserConsent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_type", nullable = false, length = 64)
    private ConsentType consentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ConsentStatus status = ConsentStatus.GRANTED;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "1.0";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ConsentStatus.GRANTED;
        }
        if (this.policyVersion == null) {
            this.policyVersion = "1.0";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
