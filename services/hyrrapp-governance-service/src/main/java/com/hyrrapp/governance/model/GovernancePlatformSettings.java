package com.hyrrapp.governance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "governance_platform_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernancePlatformSettings {

    @Id
    private Long id;

    @Builder.Default
    @Column(name = "platform_name", length = 100)
    private String platformName = "HirrApp";

    @Builder.Default
    @Column(name = "maintenance_mode")
    private Boolean maintenanceMode = false;

    @Column(name = "maintenance_message", length = 500)
    private String maintenanceMessage;

    @Column(name = "allowed_admin_ips", length = 500)
    private String allowedAdminIps;

    @Builder.Default
    @Column(name = "session_timeout_minutes")
    private Integer sessionTimeoutMinutes = 60;

    @Builder.Default
    @Column(name = "max_login_attempts")
    private Integer maxLoginAttempts = 5;

    @Builder.Default
    @Column(name = "mfa_enforced_for_admins")
    private Boolean mfaEnforcedForAdmins = true;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;
}
