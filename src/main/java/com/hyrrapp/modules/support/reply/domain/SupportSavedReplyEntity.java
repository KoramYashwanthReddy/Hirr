package com.hyrrapp.modules.support.reply.domain;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@Table(name = "support_saved_replies")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportSavedReplyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "template_id", nullable = false, unique = true, length = 64)
    private String templateId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "GENERAL";

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "communication_context", nullable = false, length = 32)
    @Builder.Default
    private String communicationContext = "CUSTOMER_REPLY"; // 'CUSTOMER_REPLY', 'INTERNAL_NOTE', 'BOTH'

    @Column(name = "visibility_scope", nullable = false, length = 32)
    @Builder.Default
    private String visibilityScope = "COMPANY"; // 'PERSONAL', 'TEAM', 'COMPANY', 'GLOBAL'

    @Column(name = "company_id", nullable = false, length = 64)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "team_id", length = 64)
    private String teamId;

    @Column(name = "creator_user_id", nullable = false)
    private Long creatorUserId;

    @Column(name = "creator_name", nullable = false, length = 150)
    private String creatorName;

    @Column(name = "creator_email", nullable = false, length = 255)
    private String creatorEmail;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // 'ACTIVE', 'ARCHIVED'

    @Column(name = "usage_count", nullable = false)
    @Builder.Default
    private Integer usageCount = 0;

    @Column(name = "tags", length = 255)
    private String tags;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;
}

