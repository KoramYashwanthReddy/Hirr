package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_skills", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_skills_user_skill", columnNames = {"user_id", "skill_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Column(name = "user_id", insertable = false, updatable = false)
    private Long userId;

    public Long getUserId() {
        if (this.userId != null) return this.userId;
        return this.user != null ? this.user.getId() : null;
    }

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private boolean primary = true;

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
