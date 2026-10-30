package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.enums.CommunicationDeliveryStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruitment_communication_delivery_attempts",
        indexes = {
                @Index(name = "idx_rcda_comm_id", columnList = "communication_id"),
                @Index(name = "idx_rcda_company_id", columnList = "company_id"),
                @Index(name = "idx_rcda_status", columnList = "delivery_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunicationDeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "communication_id", nullable = false)
    private RecruitmentCommunication communication;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "attempt_number", nullable = false)
    @Builder.Default
    private Integer attemptNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30)
    private CommunicationChannel channel;

    @Column(name = "attempted_at", nullable = false)
    private LocalDateTime attemptedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 40)
    private CommunicationDeliveryStatus deliveryStatus;

    @Column(name = "provider_message_id", length = 255)
    private String providerMessageId;

    @Column(name = "provider_response", length = 1000)
    private String providerResponse;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "is_resend", nullable = false)
    @Builder.Default
    private Boolean isResend = false;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.attemptedAt == null) {
            this.attemptedAt = LocalDateTime.now();
        }
        if (this.attemptNumber == null) {
            this.attemptNumber = 1;
        }
        if (this.isResend == null) {
            this.isResend = false;
        }
    }
}

