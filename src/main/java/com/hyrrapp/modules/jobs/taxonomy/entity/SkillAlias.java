package com.hyrrapp.modules.jobs.taxonomy.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "skill_aliases",
        indexes = {
                @Index(name = "idx_skill_aliases_norm", columnList = "normalized_alias", unique = true),
                @Index(name = "idx_skill_aliases_skill_id", columnList = "skill_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "skill_id", nullable = false)
    private Long skillId;

    @Column(name = "alias", nullable = false, length = 100)
    private String alias;

    @Column(name = "normalized_alias", nullable = false, unique = true, length = 150)
    private String normalizedAlias;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.normalizedAlias == null && this.alias != null) {
            this.normalizedAlias = this.alias.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        if (this.alias != null) {
            this.normalizedAlias = this.alias.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }
}
