package com.hyrrapp.modules.support.selfservice.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_troubleshooting_flows",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_stf_flow_id", columnNames = {"flow_id"})
        },
        indexes = {
                @Index(name = "idx_stf_flow_id", columnList = "flow_id"),
                @Index(name = "idx_stf_issue_type", columnList = "issue_type"),
                @Index(name = "idx_stf_context", columnList = "applicable_context"),
                @Index(name = "idx_stf_lifecycle", columnList = "lifecycle_state")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTroubleshootingFlowEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "flow_id", nullable = false, unique = true, length = 64)
    private String flowId;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "issue_type", nullable = false, length = 64)
    private String issueType;

    @Column(name = "applicable_context", nullable = false, length = 64)
    private String applicableContext;

    @Column(name = "target_role", length = 64)
    @Builder.Default
    private String targetRole = "ALL";

    @Column(name = "lifecycle_state", nullable = false, length = 32)
    @Builder.Default
    private String lifecycleState = "DRAFT";

    @Column(name = "entry_node_id", nullable = false, length = 64)
    private String entryNodeId;

    @Column(name = "nodes_json", nullable = false, columnDefinition = "TEXT")
    private String nodesJson;

    @Column(name = "flow_version", nullable = false)
    @Builder.Default
    private int flowVersion = 1;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "opt_lock_version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

