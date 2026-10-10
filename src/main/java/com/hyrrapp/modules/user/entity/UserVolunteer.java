package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_volunteers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserVolunteer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "organization", nullable = false, length = 150)
    private String organization;

    @Column(name = "role", nullable = false, length = 150)
    private String role;

    @Column(name = "cause", length = 100)
    private String cause;

    @Column(name = "currently_volunteering")
    @Builder.Default
    private Boolean currentlyVolunteering = false;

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
