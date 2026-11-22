package com.hyrrapp.modules.support.email.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_inbound_email_events", uniqueConstraints = {
        @UniqueConstraint(name = "uk_support_inbound_email_message_id", columnNames = "message_id"),
        @UniqueConstraint(name = "uk_support_inbound_email_provider_event", columnNames = "provider_event_id")
}, indexes = @Index(name = "idx_support_inbound_email_ticket_received", columnList = "ticket_reference, received_at, id"))
@Getter
@Setter
@NoArgsConstructor
public class SupportInboundEmailEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, length = 998, updatable = false)
    private String messageId;

    @Column(name = "provider_event_id", length = 255, updatable = false)
    private String providerEventId;

    @Column(name = "ticket_reference", length = 40)
    private String ticketReference;

    @Column(name = "processing_status", nullable = false, length = 20)
    private String processingStatus;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;
}
