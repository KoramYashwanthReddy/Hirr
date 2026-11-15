package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_data_retention_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataRetentionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", length = 60, nullable = false, unique = true)
    private String policyId;

    @Column(name = "policy_name", length = 150, nullable = false)
    private String policyName;

    @Column(name = "category_code", length = 60, nullable = false)
    private String categoryCode;

    @Column(name = "company_scope", length = 100, nullable = false)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "retention_duration_days", nullable = false)
    private Integer retentionDurationDays;

    @Column(name = "triggering_event", length = 60, nullable = false)
    private String triggeringEvent; // CREATION_DATE, LAST_ACTIVITY, APPLICATION_CLOSED, USER_INACTIVE, TICKET_RESOLVED

    @Column(name = "post_retention_action", length = 60, nullable = false)
    private String postRetentionAction; // HARD_DELETE, ANONYMIZE, ARCHIVE, FLAG_FOR_REVIEW

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }
}

