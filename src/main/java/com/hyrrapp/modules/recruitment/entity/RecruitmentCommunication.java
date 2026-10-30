package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.enums.CommunicationDeliveryStatus;
import com.hyrrapp.modules.recruitment.enums.CommunicationSenderType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "recruitment_communications",
        indexes = {
                @Index(name = "idx_rc_company_id", columnList = "company_id"),
                @Index(name = "idx_rc_application_id", columnList = "application_id"),
                @Index(name = "idx_rc_candidate_id", columnList = "candidate_id"),
                @Index(name = "idx_rc_recipient_user_id", columnList = "recipient_user_id"),
                @Index(name = "idx_rc_category", columnList = "category"),
                @Index(name = "idx_rc_status", columnList = "delivery_status"),
                @Index(name = "idx_rc_interview_id", columnList = "related_interview_id"),
                @Index(name = "idx_rc_offer_id", columnList = "related_offer_id"),
                @Index(name = "idx_rc_idempotency_key", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "sender_user_id")
    private Long senderUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, length = 40)
    @Builder.Default
    private CommunicationSenderType senderType = CommunicationSenderType.SYSTEM;

    @Column(name = "sender_name", length = 150)
    private String senderName;

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "recipient_email", nullable = false, length = 150)
    private String recipientEmail;

    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30)
    @Builder.Default
    private CommunicationChannel channel = CommunicationChannel.BOTH;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 60)
    private CommunicationCategory category;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "template_key", length = 100)
    private String templateKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 40)
    @Builder.Default
    private CommunicationDeliveryStatus deliveryStatus = CommunicationDeliveryStatus.SENT;

    @Column(name = "related_interview_id")
    private Long relatedInterviewId;

    @Column(name = "related_offer_id")
    private Long relatedOfferId;

    @Column(name = "related_pre_hire_case_id")
    private Long relatedPreHireCaseId;

    @Column(name = "is_candidate_facing", nullable = false)
    @Builder.Default
    private Boolean isCandidateFacing = true;

    @Column(name = "is_confidential", nullable = false)
    @Builder.Default
    private Boolean isConfidential = false;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "idempotency_key", length = 255, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "communication", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<RecruitmentCommunicationDeliveryAttempt> deliveryAttempts = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.channel == null) this.channel = CommunicationChannel.BOTH;
        if (this.senderType == null) this.senderType = CommunicationSenderType.SYSTEM;
        if (this.deliveryStatus == null) this.deliveryStatus = CommunicationDeliveryStatus.SENT;
        if (this.isCandidateFacing == null) this.isCandidateFacing = true;
        if (this.isConfidential == null) this.isConfidential = false;
        if (this.retryCount == null) this.retryCount = 0;
        if (this.maxRetries == null) this.maxRetries = 3;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

