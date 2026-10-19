package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_profile_privacies",
        indexes = {
                @Index(name = "idx_user_profile_privacies_user_id", columnList = "user_id", unique = true),
                @Index(name = "idx_user_profile_privacies_mode", columnList = "visibility_mode")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfilePrivacy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility_mode", nullable = false, length = 30)
    @Builder.Default
    private ProfileVisibilityMode visibilityMode = ProfileVisibilityMode.PUBLIC;

    // Contact Information Privacy
    @Column(name = "show_contact_info", nullable = false)
    @Builder.Default
    private boolean showContactInfo = false;

    @Column(name = "show_email", nullable = false)
    @Builder.Default
    private boolean showEmail = false;

    @Column(name = "show_phone", nullable = false)
    @Builder.Default
    private boolean showPhone = false;

    @Column(name = "show_address", nullable = false)
    @Builder.Default
    private boolean showAddress = false;

    @Column(name = "show_birthday", nullable = false)
    @Builder.Default
    private boolean showBirthday = false;

    @Column(name = "show_instant_messaging", nullable = false)
    @Builder.Default
    private boolean showInstantMessaging = false;

    // Section-Level Privacy
    @Column(name = "show_headline", nullable = false)
    @Builder.Default
    private boolean showHeadline = true;

    @Column(name = "show_summary", nullable = false)
    @Builder.Default
    private boolean showSummary = true;

    @Column(name = "show_experience", nullable = false)
    @Builder.Default
    private boolean showExperience = true;

    @Column(name = "show_education", nullable = false)
    @Builder.Default
    private boolean showEducation = true;

    @Column(name = "show_skills", nullable = false)
    @Builder.Default
    private boolean showSkills = true;

    @Column(name = "show_projects", nullable = false)
    @Builder.Default
    private boolean showProjects = true;

    @Column(name = "show_certifications", nullable = false)
    @Builder.Default
    private boolean showCertifications = true;

    @Column(name = "show_honors", nullable = false)
    @Builder.Default
    private boolean showHonors = true;

    @Column(name = "show_publications", nullable = false)
    @Builder.Default
    private boolean showPublications = true;

    @Column(name = "show_patents", nullable = false)
    @Builder.Default
    private boolean showPatents = true;

    @Column(name = "show_courses", nullable = false)
    @Builder.Default
    private boolean showCourses = true;

    @Column(name = "show_volunteer", nullable = false)
    @Builder.Default
    private boolean showVolunteer = true;

    @Column(name = "show_test_scores", nullable = false)
    @Builder.Default
    private boolean showTestScores = true;

    @Column(name = "show_organizations", nullable = false)
    @Builder.Default
    private boolean showOrganizations = true;

    @Column(name = "show_causes", nullable = false)
    @Builder.Default
    private boolean showCauses = true;

    @Column(name = "show_career_breaks", nullable = false)
    @Builder.Default
    private boolean showCareerBreaks = true;

    // Career Preferences & Resumes Privacy
    @Column(name = "show_job_preferences", nullable = false)
    @Builder.Default
    private boolean showJobPreferences = false;

    @Column(name = "show_resumes", nullable = false)
    @Builder.Default
    private boolean showResumes = false;

    @Column(name = "show_network", nullable = false)
    @Builder.Default
    private boolean showNetwork = true;

    // Signals & Updates
    @Column(name = "recruiter_signal", nullable = false)
    @Builder.Default
    private boolean recruiterSignal = true;

    @Column(name = "share_updates", nullable = false)
    @Builder.Default
    private boolean shareUpdates = true;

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

    @Transient
    public Long getUserId() {
        return user != null ? user.getId() : null;
    }
}
