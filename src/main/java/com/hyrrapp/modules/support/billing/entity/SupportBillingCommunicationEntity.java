package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_billing_communications",
        indexes = {
                @Index(name = "idx_sbcom_case_id", columnList = "case_id"),
                @Index(name = "idx_sbcom_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBillingCommunicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "sender_type", nullable = false, length = 30)
    private String senderType;

    @Column(name = "sender_id", nullable = false, length = 64)
    private String senderId;

    @Column(name = "sender_name", nullable = false, length = 255)
    private String senderName;

    @Column(name = "message_text", nullable = false, columnDefinition = "TEXT")
    private String messageText;

    @Column(name = "is_visible_to_customer")
    @Builder.Default
    private Boolean isVisibleToCustomer = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

