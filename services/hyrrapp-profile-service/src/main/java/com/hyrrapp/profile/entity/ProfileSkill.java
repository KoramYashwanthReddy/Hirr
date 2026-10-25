package com.hyrrapp.profile.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_skills", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_skills_user_skill", columnNames = {"user_id", "skill_name"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private Boolean primary = true;

    @Column(name = "proficiency_level", length = 30)
    @Builder.Default
    private String proficiencyLevel = "INTERMEDIATE";

    @Column(name = "years_of_experience")
    @Builder.Default
    private Double yearsOfExperience = 1.0;

    @Column(name = "verified_status", length = 30)
    @Builder.Default
    private String verifiedStatus = "DECLARED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.primary == null) {
            this.primary = true;
        }
        if (this.proficiencyLevel == null) {
            this.proficiencyLevel = "INTERMEDIATE";
        }
        if (this.yearsOfExperience == null) {
            this.yearsOfExperience = 1.0;
        }
        if (this.verifiedStatus == null) {
            this.verifiedStatus = "DECLARED";
        }
    }
}
