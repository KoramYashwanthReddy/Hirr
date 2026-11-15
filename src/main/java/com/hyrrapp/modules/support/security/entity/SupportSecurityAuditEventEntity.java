package com.hyrrapp.modules.support.security.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "support_security_audit_events")
public class SupportSecurityAuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "severity", nullable = false, length = 16)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 128)
    private String actorEmail;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @Column(name = "target_resource", length = 128)
    private String targetResource;

    @Column(name = "resource_id", length = 128)
    private String resourceId;

    @Column(name = "company_scope", nullable = false, length = 64)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "attempted_scope", length = 64)
    private String attemptedScope;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "user_agent", length = 256)
    private String userAgent;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "BLOCKED";

    @Column(name = "remediation_action", length = 256)
    private String remediationAction;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

