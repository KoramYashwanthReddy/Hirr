package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_experiences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserExperience {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "user_id", insertable = false, updatable = false)
    private Long userId;

    public Long getUserId() {
        if (this.userId != null) return this.userId;
        return this.user != null ? this.user.getId() : null;
    }

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "employment_type", length = 50)
    private String employmentType;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "location_type", length = 50)
    private String locationType;

    @Column(name = "currently_working")
    @Builder.Default
    private Boolean currentlyWorking = false;

    @Column(name = "start_month", length = 20)
    private String startMonth;

    @Column(name = "start_year")
    private Integer startYear;

    @Column(name = "end_month", length = 20)
    private String endMonth;

    @Column(name = "end_year")
    private Integer endYear;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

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
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
