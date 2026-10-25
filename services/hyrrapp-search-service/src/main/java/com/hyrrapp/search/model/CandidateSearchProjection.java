package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_candidate_projections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateSearchProjection {

    @Id
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String headline;

    private String location;

    @Column(columnDefinition = "TEXT")
    private String skills;

    @Builder.Default
    @Column(name = "experience_years")
    private Integer experienceYears = 0;

    @Column(name = "current_company")
    private String currentCompany;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Builder.Default
    @Column(name = "public_profile")
    private Boolean publicProfile = true;

    @Builder.Default
    private Boolean searchable = true;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
