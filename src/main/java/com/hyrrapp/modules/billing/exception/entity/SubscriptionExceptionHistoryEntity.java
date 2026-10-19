package com.hyrrapp.modules.billing.exception.entity;

import com.hyrrapp.modules.billing.exception.domain.ExceptionAction;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_exception_history", indexes = {
        @Index(name = "idx_sub_exception_hist_exc", columnList = "exception_id, created_at DESC"),
        @Index(name = "idx_sub_exception_hist_action", columnList = "action")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_id", nullable = false)
    private Long exceptionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ExceptionAction action;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private SubscriptionExceptionStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private SubscriptionExceptionStatus newStatus;

    @Column(length = 500)
    private String reason;

    @Column(length = 2000)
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
