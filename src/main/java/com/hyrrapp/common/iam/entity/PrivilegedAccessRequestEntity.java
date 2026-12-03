package com.hyrrapp.common.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_privileged_access_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivilegedAccessRequestEntity {

    @Id
    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "requester_email", length = 128, nullable = false)
    private String requesterEmail;

    @Column(name = "target_user_id", nullable = false)
    private Long targetUserId;

    @Column(name = "target_user_email", length = 128, nullable = false)
    private String targetUserEmail;

    @Column(name = "requested_role", length = 64, nullable = false)
    private String requestedRole;

    @Column(name = "status", length = 32, nullable = false)
    @Builder.Default
    private String status = "PENDING"; // PENDING, APPROVED, REJECTED, EXPIRED

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approver_email", length = 128)
    private String approverEmail;

    @Column(name = "approval_decision", length = 32)
    private String approvalDecision;

    @Column(name = "purpose", columnDefinition = "TEXT", nullable = false)
    private String purpose;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /** Prevents an approval/revocation race from silently overwriting lifecycle state. */
    @Version
    @Column(nullable = false)
    private long version;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (status == null) status = "PENDING";
    }

    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }
}

