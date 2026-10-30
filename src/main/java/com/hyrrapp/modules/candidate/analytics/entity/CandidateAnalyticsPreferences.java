package com.hyrrapp.modules.candidate.analytics.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "candidate_analytics_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateAnalyticsPreferences {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "default_period", nullable = false, length = 30)
    @Builder.Default
    private String defaultPeriod = "LAST_90_DAYS";

    @Column(name = "target_applications_monthly", nullable = false)
    @Builder.Default
    private Integer targetApplicationsMonthly = 10;

    @Column(name = "target_interviews_monthly", nullable = false)
    @Builder.Default
    private Integer targetInterviewsMonthly = 3;

    @Column(name = "benchmark_visibility", nullable = false)
    @Builder.Default
    private Boolean benchmarkVisibility = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

