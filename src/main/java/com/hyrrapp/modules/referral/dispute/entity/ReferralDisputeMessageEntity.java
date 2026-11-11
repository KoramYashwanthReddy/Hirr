package com.hyrrapp.modules.referral.dispute.entity;

import com.hyrrapp.modules.referral.dispute.enums.DisputeMessageType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_dispute_messages",
        indexes = {
                @Index(name = "idx_ref_disp_msg_dispute", columnList = "dispute_id"),
                @Index(name = "idx_ref_disp_msg_created", columnList = "created_at ASC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDisputeMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_id", nullable = false)
    private Long disputeId;

    @Column(name = "sender_user_id", nullable = false)
    private Long senderUserId;

    @Column(name = "sender_email", length = 150)
    private String senderEmail;

    @Column(name = "sender_role", length = 64)
    private String senderRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 32)
    @Builder.Default
    private DisputeMessageType messageType = DisputeMessageType.NOTE;

    @Column(name = "message_text", nullable = false, columnDefinition = "TEXT")
    private String messageText;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

