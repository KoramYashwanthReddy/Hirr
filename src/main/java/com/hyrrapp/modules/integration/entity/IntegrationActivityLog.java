package com.hyrrapp.modules.integration.entity;

import com.hyrrapp.modules.integration.model.IntegrationActivityType;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_activity_logs",
        indexes = {
                @Index(name = "idx_integ_act_instance_created", columnList = "instance_id, created_at"),
                @Index(name = "idx_integ_act_performer", columnList = "performed_by"),
                @Index(name = "idx_integ_act_event", columnList = "event_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 50)
    private IntegrationActivityType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private IntegrationLifecycleState previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private IntegrationLifecycleState newStatus;

    @Column(name = "performed_by", nullable = false, length = 100)
    private String performedBy;

    @Column(name = "user_role", nullable = false, length = 50)
    private String userRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private IntegrationScope scope;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
