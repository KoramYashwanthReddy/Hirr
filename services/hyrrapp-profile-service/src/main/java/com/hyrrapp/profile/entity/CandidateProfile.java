package com.hyrrapp.profile.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(name = "country", nullable = false, length = 100)
    private String country;

    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "current_status", nullable = false, length = 50)
    @Builder.Default
    private String currentStatus = "ACTIVELY_LOOKING";

    @Column(name = "headline", length = 255)
    private String headline;

    @Column(name = "profile_photo_url", columnDefinition = "TEXT")
    private String profilePhotoUrl;

    @Column(name = "cover_photo_url", columnDefinition = "TEXT")
    private String coverPhotoUrl;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "additional_name", length = 50)
    private String additionalName;

    @Column(name = "pronouns", length = 50)
    private String pronouns;

    @Column(name = "industry", length = 100)
    private String industry;

    @Column(name = "current_position", length = 100)
    private String currentPosition;

    @Column(name = "about_summary", columnDefinition = "TEXT")
    private String aboutSummary;

    @Column(name = "custom_url", length = 100)
    private String customUrl;

    @Column(name = "public_visibility")
    @Builder.Default
    private Boolean publicVisibility = true;

    @Column(name = "share_updates")
    @Builder.Default
    private Boolean shareUpdates = true;

    @Column(name = "recruiter_signal")
    @Builder.Default
    private Boolean recruiterSignal = true;

    @Column(name = "website_url", length = 255)
    private String websiteUrl;

    @Column(name = "website_type", length = 50)
    private String websiteType;

    @Column(name = "instant_messaging", length = 100)
    private String instantMessaging;

    @Column(name = "birthday_month", length = 20)
    private String birthdayMonth;

    @Column(name = "birthday_day", length = 10)
    private String birthdayDay;

    @Column(name = "phone_type", length = 20)
    private String phoneType;

    @Column(name = "address", length = 255)
    private String address;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.currentStatus == null) {
            this.currentStatus = "ACTIVELY_LOOKING";
        }
        if (this.publicVisibility == null) {
            this.publicVisibility = true;
        }
        if (this.shareUpdates == null) {
            this.shareUpdates = true;
        }
        if (this.recruiterSignal == null) {
            this.recruiterSignal = true;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
