package com.hyrrapp.recommendation.entity;

import com.hyrrapp.recommendation.enums.BehavioralIntent;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_interest_profiles",
        indexes = {
                @Index(name = "idx_user_int_prof_user", columnList = "user_id", unique = true),
                @Index(name = "idx_user_int_prof_intent", columnList = "primary_intent")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInterestProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_intent", nullable = false, length = 50)
    private BehavioralIntent primaryIntent;

    @Enumerated(EnumType.STRING)
    @Column(name = "secondary_intent", length = 50)
    private BehavioralIntent secondaryIntent;

    @Column(name = "intent_confidence", nullable = false)
    @Builder.Default
    private Integer intentConfidence = 50;

    @Column(name = "intent_explanation", length = 500)
    private String intentExplanation;

    @Column(name = "top_skills", length = 1000)
    private String topSkills;

    @Column(name = "top_job_titles", length = 1000)
    private String topJobTitles;

    @Column(name = "top_industries", length = 1000)
    private String topIndustries;

    @Column(name = "last_calculated_at", nullable = false)
    private LocalDateTime lastCalculatedAt;

    @PrePersist
    @PreUpdate
    public void onSave() {
        this.lastCalculatedAt = LocalDateTime.now();
        if (this.intentConfidence == null) this.intentConfidence = 50;
    }
}
