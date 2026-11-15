package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_handoffs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelHandoffEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "handoff_id", nullable = false, unique = true, length = 64)
    private String handoffId;

    @Column(name = "conversation_id", nullable = false, length = 64)
    private String conversationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "source_channel", nullable = false, length = 64)
    private String sourceChannel;

    @Column(name = "target_channel", nullable = false, length = 64)
    private String targetChannel;

    @Column(name = "target_endpoint", nullable = false, length = 256)
    private String targetEndpoint;

    @Column(name = "initiated_by_user_id", nullable = false)
    private Long initiatedByUserId;

    @Column(name = "initiated_by_email", nullable = false, length = 256)
    private String initiatedByEmail;

    @Column(name = "assigned_agent_id")
    private Long assignedAgentId;

    @Column(name = "assigned_agent_email", length = 256)
    private String assignedAgentEmail;

    @Column(name = "handoff_reason", nullable = false, columnDefinition = "TEXT")
    private String handoffReason;

    @Column(name = "identity_verified", nullable = false)
    @Builder.Default
    private boolean identityVerified = true;

    @Column(name = "consent_verified", nullable = false)
    @Builder.Default
    private boolean consentVerified = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

