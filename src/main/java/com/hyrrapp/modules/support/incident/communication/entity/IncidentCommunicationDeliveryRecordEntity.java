package com.hyrrapp.modules.support.incident.communication.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_communication_delivery_records", indexes = {
        @Index(name = "idx_icdr_comm_id", columnList = "communication_id"),
        @Index(name = "idx_icdr_status", columnList = "delivery_status"),
        @Index(name = "idx_icdr_channel", columnList = "delivery_channel")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationDeliveryRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "communication_id", nullable = false)
    private Long communicationId;

    @Column(name = "communication_reference", nullable = false, length = 64)
    private String communicationReference;

    @Column(name = "delivery_channel", nullable = false, length = 64)
    private String deliveryChannel;

    @Column(name = "recipient_type", nullable = false, length = 64)
    private String recipientType;

    @Column(name = "recipient_target", nullable = false, length = 255)
    private String recipientTarget;

    @Column(name = "delivery_status", nullable = false, length = 64)
    @Builder.Default
    private String deliveryStatus = "QUEUED";

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 1;

    @Column(name = "provider_message_id", length = 128)
    private String providerMessageId;

    @Column(name = "provider_response_code", length = 64)
    private String providerResponseCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

