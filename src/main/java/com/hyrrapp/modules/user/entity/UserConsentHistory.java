package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_consent_history",
        indexes = {
                @Index(name = "idx_user_consent_history_user_id", columnList = "user_id"),
                @Index(name = "idx_user_consent_history_created_at", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserConsentHistory {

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

    @Column(name = "action", nullable = false, length = 32)
    private String action; // e.g. "GRANTED", "WITHDRAWN", "RE_GRANTED"

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "1.0";

    @Column(name = "source", length = 64)
    @Builder.Default
    private String source = "WEB_SETTINGS";

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.source == null) {
            this.source = "WEB_SETTINGS";
        }
        if (this.policyVersion == null) {
            this.policyVersion = "1.0";
        }
    }
}
