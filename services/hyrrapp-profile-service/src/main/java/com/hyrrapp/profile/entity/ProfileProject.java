package com.hyrrapp.profile.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_projects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "project_url", length = 255)
    private String projectUrl;

    @Column(name = "start_month", length = 20)
    private String startMonth;

    @Column(name = "start_year")
    private Integer startYear;

    @Column(name = "end_month", length = 20)
    private String endMonth;

    @Column(name = "end_year")
    private Integer endYear;

    @Column(name = "currently_working")
    @Builder.Default
    private Boolean currentlyWorking = false;

    @Column(name = "skills", columnDefinition = "TEXT")
    private String skills;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.currentlyWorking == null) {
            this.currentlyWorking = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
