package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_role_permissions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_company_role", columnNames = {"company_id", "role"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyRolePermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 50)
    private CompanyRole role;

    @Column(name = "access_scope_description", length = 255)
    private String accessScopeDescription;

    @Column(name = "permissions", columnDefinition = "TEXT")
    private String permissions; // Comma-separated permission keys

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
    }
}
