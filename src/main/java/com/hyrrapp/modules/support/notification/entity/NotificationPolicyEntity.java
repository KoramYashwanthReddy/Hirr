package com.hyrrapp.modules.support.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_notification_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationPolicyEntity {

    @Id
    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "category", length = 64, nullable = false, unique = true)
    private String category;

    @Column(name = "is_mandatory", nullable = false)
    private Boolean isMandatory;

    @Column(name = "allowed_channels", length = 128, nullable = false)
    private String allowedChannels;

    @Column(name = "enforce_delivery", nullable = false)
    private Boolean enforceDelivery;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (updatedAt == null) updatedAt = Instant.now();
        if (isMandatory == null) isMandatory = false;
        if (enforceDelivery == null) enforceDelivery = false;
        if (allowedChannels == null) allowedChannels = "IN_APP,EMAIL";
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

