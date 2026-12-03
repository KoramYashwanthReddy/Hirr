package com.hyrrapp.common.iam.accessrequest;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;

@Entity
@Table(name = "iam_access_approval_tasks", uniqueConstraints = @UniqueConstraint(name = "uk_iam_access_approval_task", columnNames = {"request_id", "approver_id"}), indexes = @Index(name = "idx_iam_access_approval_inbox", columnList = "approver_id,status,due_at"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ApprovalTaskEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "request_id", nullable = false) private Long requestId;
    @Column(name = "approver_id", nullable = false) private Long approverId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private TaskStatus status;
    @Column(name = "request_digest", nullable = false, length = 64) private String requestDigest;
    @Column(name = "due_at", nullable = false) private Instant dueAt;
    @Column(name = "decision_justification", length = 2000) private String decisionJustification;
    @Column(name = "decided_at") private Instant decidedAt;
    @Version @Column(nullable = false) private long version;
}
