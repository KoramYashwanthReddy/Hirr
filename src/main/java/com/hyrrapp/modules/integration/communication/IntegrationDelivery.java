package com.hyrrapp.modules.integration.communication;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "integration_deliveries", indexes = {
        @Index(name = "idx_integ_delivery_instance_created", columnList = "integration_id, created_at"),
        @Index(name = "idx_integ_delivery_due", columnList = "status, available_at")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class IntegrationDelivery {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "integration_id", nullable = false) private Long integrationId;
    @Column(name = "provider_id", nullable = false, length = 64) private String providerId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private IntegrationScope scope;
    @Column(name = "company_id") private Long companyId;
    @Column(name = "requested_by", nullable = false, length = 100) private String requestedBy;
    @Column(nullable = false, length = 30) private String channel;
    @Column(nullable = false, length = 320) private String destination;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) @Builder.Default private DeliveryStatus status = DeliveryStatus.QUEUED;
    @Column(name = "attempt_count", nullable = false) @Builder.Default private int attemptCount = 0;
    @Column(name = "max_attempts", nullable = false) @Builder.Default private int maxAttempts = 3;
    @Column(name = "available_at", nullable = false) private LocalDateTime availableAt;
    @Column(name = "provider_reference", length = 255) private String providerReference;
    @Column(name = "failure_summary", length = 500) private String failureSummary;
    @Column(name = "accepted_at") private LocalDateTime acceptedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @Version private Long version;
    @PrePersist void created() { LocalDateTime now = LocalDateTime.now(); if (availableAt == null) availableAt = now; createdAt = now; updatedAt = now; }
    @PreUpdate void updated() { updatedAt = LocalDateTime.now(); }
}
