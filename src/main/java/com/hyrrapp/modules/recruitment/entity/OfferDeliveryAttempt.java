package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.DeliveryAttemptStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "offer_delivery_attempts",
        indexes = {
                @Index(name = "idx_oda_offer_id", columnList = "offer_id"),
                @Index(name = "idx_oda_company_id", columnList = "company_id"),
                @Index(name = "idx_oda_idempotency_key", columnList = "idempotency_key", unique = true),
                @Index(name = "idx_oda_status", columnList = "status"),
                @Index(name = "idx_oda_attempt_timestamp", columnList = "attempt_timestamp")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferDeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "delivery_channel", nullable = false, length = 50)
    @Builder.Default
    private String deliveryChannel = "EMAIL";

    @Column(name = "recipient_email", nullable = false, length = 150)
    private String recipientEmail;

    @Column(name = "idempotency_key", nullable = false, length = 120, unique = true)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private DeliveryAttemptStatus status = DeliveryAttemptStatus.REQUESTED;

    @Column(name = "provider_message_id", length = 100)
    private String providerMessageId;

    @Column(name = "is_resend", nullable = false)
    @Builder.Default
    private Boolean isResend = false;

    @Column(name = "attempt_timestamp", nullable = false)
    private LocalDateTime attemptTimestamp;

    @Column(name = "delivered_timestamp")
    private LocalDateTime deliveredTimestamp;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "initiated_by_user_id", nullable = false)
    private Long initiatedByUserId;

    @PrePersist
    protected void onCreate() {
        if (this.attemptTimestamp == null) {
            this.attemptTimestamp = LocalDateTime.now();
        }
        if (this.deliveryChannel == null) {
            this.deliveryChannel = "EMAIL";
        }
        if (this.status == null) {
            this.status = DeliveryAttemptStatus.REQUESTED;
        }
        if (this.isResend == null) {
            this.isResend = false;
        }
    }
}

