package com.hyrrapp.modules.support.selfservice.portal.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_self_service_session_snapshots")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceSessionSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "flow_id", nullable = false, length = 64)
    private String flowId;

    @Column(name = "flow_version", nullable = false)
    private int flowVersion;

    @Column(name = "nodes_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String nodesSnapshotJson;

    @Column(name = "preconditions_text", columnDefinition = "TEXT")
    private String preconditionsText;

    @Column(name = "completion_criteria_text", columnDefinition = "TEXT")
    private String completionCriteriaText;

    @Column(name = "linked_article_ids_csv", length = 512)
    private String linkedArticleIdsCsv;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

