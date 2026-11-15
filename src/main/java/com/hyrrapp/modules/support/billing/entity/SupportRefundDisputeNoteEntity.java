package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_refund_dispute_notes", indexes = {
        @Index(name = "idx_srdn_dispute_id", columnList = "dispute_id"),
        @Index(name = "idx_srdn_request_id", columnList = "refund_request_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRefundDisputeNoteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dispute_id")
    private Long disputeId;

    @Column(name = "refund_request_id")
    private Long refundRequestId;

    @Column(name = "author_id", nullable = false, length = 100)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 150)
    private String authorName;

    @Column(name = "author_role", nullable = false, length = 100)
    private String authorRole;

    @Column(name = "note_type", nullable = false, length = 40)
    @Builder.Default
    private String noteType = "INVESTIGATION";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "customer_visible", nullable = false)
    @Builder.Default
    private Boolean customerVisible = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
