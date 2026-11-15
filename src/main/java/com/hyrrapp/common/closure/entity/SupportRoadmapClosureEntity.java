package com.hyrrapp.common.closure.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_roadmap_closure_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportRoadmapClosureEntity {

    @Id
    @Column(name = "closure_id", length = 64)
    private String closureId;

    @Column(name = "roadmap_name", length = 128, nullable = false)
    private String roadmapName;

    @Column(name = "total_phases_completed", nullable = false)
    private Integer totalPhasesCompleted;

    @Column(name = "total_modules_completed", nullable = false)
    private Integer totalModulesCompleted;

    @Column(name = "frozen_status", length = 32, nullable = false)
    private String frozenStatus; // FROZEN_AND_CLOSED

    @Column(name = "no_module_121_certified", nullable = false)
    private Boolean noModule121Certified;

    @Column(name = "lead_architect", length = 64, nullable = false)
    private String leadArchitect;

    @Column(name = "certified_at")
    private Instant certifiedAt;

    @Column(name = "summary", columnDefinition = "TEXT", nullable = false)
    private String summary;

    @PrePersist
    public void onPrePersist() {
        if (certifiedAt == null) {
            certifiedAt = Instant.now();
        }
        if (totalPhasesCompleted == null) {
            totalPhasesCompleted = 24;
        }
        if (totalModulesCompleted == null) {
            totalModulesCompleted = 120;
        }
        if (frozenStatus == null) {
            frozenStatus = "FROZEN_AND_CLOSED";
        }
        if (noModule121Certified == null) {
            noModule121Certified = true;
        }
    }
}

