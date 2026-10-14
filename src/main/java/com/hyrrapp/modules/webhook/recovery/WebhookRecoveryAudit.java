package com.hyrrapp.modules.webhook.recovery;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "webhook_recovery_audits", indexes = @Index(name = "idx_webhook_recovery_audit_owner_created", columnList = "owner_user_id,created_at"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WebhookRecoveryAudit {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name="owner_user_id", nullable=false) private Long ownerUserId;
    @Column(name="actor_user_id") private Long actorUserId;
    @Column(name="delivery_id", nullable=false, length=64) private String deliveryId;
    @Column(name="endpoint_id", nullable=false) private Long endpointId;
    @Column(name="action", nullable=false, length=40) private String action;
    @Column(name="outcome", nullable=false, length=30) private String outcome;
    @Column(name="failure_code", length=60) private String failureCode;
    @Column(name="detail", length=500) private String detail;
    @Column(name="created_at", nullable=false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}
