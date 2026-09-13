package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "moderation_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModerationReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reportCode;

    @Column(nullable = false)
    private String targetType;

    @Column(nullable = false)
    private String targetTitle;

    private String targetEmail;

    private Long targetId;

    @Column(nullable = false)
    private String reporter;

    @Column(length = 1000)
    private String reason;

    @Column(length = 2000)
    private String details;

    @Column(length = 2000)
    private String evidence;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    private String assignedTo;

    private String ipAddress;

    private String userAgent;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
