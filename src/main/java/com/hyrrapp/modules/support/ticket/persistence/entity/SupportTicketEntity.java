package com.hyrrapp.modules.support.ticket.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_tickets")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "public_reference", nullable = false, unique = true, length = 32)
    private String publicReference;
    @Column(name = "requester_user_id", nullable = false)
    private Long requesterUserId;
    @Column(name = "requester_email", nullable = false, length = 128)
    private String requesterEmail;
    @Column(name = "requester_name", length = 128)
    private String requesterName;
    @Column(name = "company_id", length = 64)
    private String companyId;
    @Column(nullable = false)
    private String subject;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;
    @Column(nullable = false, length = 32)
    private String status;
    @Column(nullable = false, length = 32)
    private String priority;
    @Column(nullable = false, length = 32)
    private String channel;
    @Column(name = "category_id")
    private Long categoryId;
    @Column(name = "category_code", length = 64)
    private String categoryCode;
    @Column(name = "category_name", length = 128)
    private String categoryName;
    @Column(name = "subcategory_id")
    private Long subcategoryId;
    @Column(name = "subcategory_code", length = 64)
    private String subcategoryCode;
    @Column(name = "subcategory_name", length = 128)
    private String subcategoryName;
    @Column(name = "tags_json", columnDefinition = "TEXT")
    private String tagsJson;
    @Column(name = "custom_fields_json", columnDefinition = "TEXT")
    private String customFieldsJson;
    @Column(length = 32)
    private String severity;
    @Column(length = 32)
    private String urgency;
    @Column(name = "customer_impact", length = 32)
    private String customerImpact;
    @Column(name = "customer_reported_urgency", length = 32)
    private String customerReportedUrgency;
    @Column(name = "customer_reported_impact", length = 32)
    private String customerReportedImpact;
    @Column(name = "recommended_priority", length = 32)
    private String recommendedPriority;
    @Column(name = "priority_override_reason", columnDefinition = "TEXT")
    private String priorityOverrideReason;
    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;
    @Column(name = "waiting_reason", columnDefinition = "TEXT")
    private String waitingReason;
    @Column(name = "resolved_at")
    private Instant resolvedAt;
    @Column(name = "closed_at")
    private Instant closedAt;
    @Column(name = "assigned_queue_id", length = 64)
    private String assignedQueueId;
    @Column(name = "assigned_queue_name", length = 128)
    private String assignedQueueName;
    @Column(name = "assigned_team_id", length = 64)
    private String assignedTeamId;
    @Column(name = "assigned_team_name", length = 128)
    private String assignedTeamName;
    @Column(name = "assigned_agent_id")
    private Long assignedAgentId;
    @Column(name = "assigned_agent_name", length = 128)
    private String assignedAgentName;
    @Column(name = "assigned_agent_email", length = 128)
    private String assignedAgentEmail;
    @Column(name = "assigned_at")
    private Instant assignedAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
