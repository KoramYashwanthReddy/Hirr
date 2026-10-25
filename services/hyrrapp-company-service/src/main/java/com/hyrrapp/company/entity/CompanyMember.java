package com.hyrrapp.company.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_members",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_company_members_user_company", columnNames = {"user_id", "company_id"})
        },
        indexes = {
                @Index(name = "idx_company_members_company_id", columnList = "company_id"),
                @Index(name = "idx_company_members_user_id", columnList = "user_id"),
                @Index(name = "idx_company_members_role", columnList = "role")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private CompanyRole role;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    private String department;
    private String jobTitle;

    @CreationTimestamp
    @Column(name = "joined_at", updatable = false)
    private LocalDateTime joinedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
