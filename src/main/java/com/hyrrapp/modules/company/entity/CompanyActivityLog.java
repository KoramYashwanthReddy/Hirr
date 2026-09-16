package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_activity_logs",
        indexes = {
                @Index(name = "idx_company_activity_company", columnList = "company_id"),
                @Index(name = "idx_company_activity_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "actor_name", length = 100)
    private String actorName;

    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType; // INVITATION_SENT, MEMBER_JOINED, ROLE_CHANGED, MEMBER_REMOVED, MEMBER_RESTORED, ROLE_CONFIGURED

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "target_email", length = 100)
    private String targetEmail;

    @Column(name = "target_role", length = 50)
    private String targetRole;

    @Column(name = "category", length = 50)
    private String category; // SECURITY, VERIFICATION, TEAM, JOBS, SYSTEM

    @Column(name = "status", length = 30)
    private String status; // SUCCESS, INFO, WARNING, FAILED

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
