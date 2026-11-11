package com.hyrrapp.modules.referral.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_schema_migrations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralSchemaMigrationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_rank", nullable = false, unique = true)
    private Integer versionRank;

    @Column(name = "version_script", nullable = false, unique = true, length = 150)
    private String versionScript;

    @Column(name = "module_number", nullable = false)
    @Builder.Default
    private Integer moduleNumber = 3;

    @Column(nullable = false, length = 255)
    private String description;

    @Column(nullable = false, length = 64)
    private String checksum;

    @Column(name = "installed_by", nullable = false, length = 100)
    @Builder.Default
    private String installedBy = "SYSTEM";

    @Column(name = "execution_time_ms", nullable = false)
    @Builder.Default
    private Long executionTimeMs = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Boolean success = true;

    @Column(name = "installed_on", nullable = false, updatable = false)
    private LocalDateTime installedOn;

    @PrePersist
    protected void onCreate() {
        if (this.installedOn == null) {
            this.installedOn = LocalDateTime.now();
        }
    }
}

