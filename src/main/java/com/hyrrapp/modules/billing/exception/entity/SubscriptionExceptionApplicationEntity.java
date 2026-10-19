package com.hyrrapp.modules.billing.exception.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_exception_applications", indexes = {
        @Index(name = "idx_sub_exception_app_exc", columnList = "exception_id"),
        @Index(name = "idx_sub_exception_app_target", columnList = "target_system")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_id", nullable = false)
    private Long exceptionId;

    @Column(name = "target_system", nullable = false, length = 50)
    private String targetSystem;

    @Column(name = "application_status", nullable = false, length = 30)
    private String applicationStatus;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    @Column(name = "reverted_at")
    private LocalDateTime revertedAt;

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
