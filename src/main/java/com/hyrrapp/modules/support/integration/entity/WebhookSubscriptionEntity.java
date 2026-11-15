package com.hyrrapp.modules.support.integration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_webhook_subscriptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookSubscriptionEntity {

    @Id
    @Column(name = "subscription_id", length = 64)
    private String subscriptionId;

    @Column(name = "integration_id", length = 64, nullable = false)
    private String integrationId;

    @Column(name = "destination_url", length = 1000, nullable = false)
    private String destinationUrl;

    @Column(name = "selected_event_types", columnDefinition = "TEXT", nullable = false)
    private String selectedEventTypes; // JSON array of string event types

    @Column(name = "contract_version", length = 32, nullable = false)
    private String contractVersion;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // ACTIVE, SUSPENDED, ARCHIVED

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (status == null) status = "ACTIVE";
        if (contractVersion == null) contractVersion = "1.0";
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

