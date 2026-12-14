package com.hyrrapp.modules.user.entity;

import com.hyrrapp.modules.auth.entity.User;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfile {

    private Long id;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    private Long userId;

    public Long getUserId() {
        if (this.userId != null) return this.userId;
        return this.user != null ? this.user.getId() : null;
    }

    private String firstName;

    private String lastName;

    private String country;

    private String state;

    private String city;

    private UserStatus currentStatus;

    private String headline;

    private String profilePhotoUrl;

    private String phone;

    private String additionalName;

    private String pronouns;

    private String industry;

    private String currentPosition;

    private String aboutSummary;

    private String customUrl;

    @Builder.Default
    private Boolean publicVisibility = true;

    @Builder.Default
    private Boolean shareUpdates = true;

    @Builder.Default
    private Boolean recruiterSignal = true;

    private String websiteUrl;

    private String websiteType;

    private String instantMessaging;

    private String birthdayMonth;

    private String birthdayDay;

    private String phoneType;

    private String address;

    private String coverPhotoUrl;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}

