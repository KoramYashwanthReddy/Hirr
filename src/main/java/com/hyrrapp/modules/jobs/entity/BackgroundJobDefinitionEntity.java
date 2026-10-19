package com.hyrrapp.modules.jobs.entity;

import com.hyrrapp.modules.jobs.enums.JobType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "background_job_definitions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_bg_job_definitions_type", columnNames = {"job_type"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackgroundJobDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, unique = true, length = 100)
    private JobType jobType;

    @Column(name = "job_name", nullable = false, length = 200)
    private String jobName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    @Column(name = "fixed_delay_seconds")
    private Long fixedDelaySeconds;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 5;

    @Column(name = "timeout_seconds", nullable = false)
    @Builder.Default
    private Integer timeoutSeconds = 300;

    @Column(name = "last_run_at")
    private LocalDateTime lastRunAt;

    @Column(name = "next_run_at")
    private LocalDateTime nextRunAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.active == null) {
            this.active = true;
        }
        if (this.maxAttempts == null) {
            this.maxAttempts = 5;
        }
        if (this.timeoutSeconds == null) {
            this.timeoutSeconds = 300;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
