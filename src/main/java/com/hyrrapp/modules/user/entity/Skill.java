package com.hyrrapp.modules.user.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "skills", indexes = {
        @Index(name = "idx_skills_name", columnList = "name", unique = true),
        @Index(name = "idx_skills_search_key", columnList = "search_key"),
        @Index(name = "idx_skills_is_active", columnList = "is_active"),
        @Index(name = "idx_skills_category_id", columnList = "category_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "category", length = 100)
    private String category;

    @Column(name = "search_key", length = 150)
    private String searchKey;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "parent_skill_id")
    private Long parentSkillId;

    @Column(name = "is_deprecated", nullable = false)
    @Builder.Default
    private Boolean isDeprecated = false;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.isDeprecated == null) {
            this.isDeprecated = false;
        }
        if (this.searchKey == null && this.name != null) {
            this.searchKey = this.name.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.isDeprecated == null) {
            this.isDeprecated = false;
        }
        if (this.name != null) {
            this.searchKey = this.name.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }
}
