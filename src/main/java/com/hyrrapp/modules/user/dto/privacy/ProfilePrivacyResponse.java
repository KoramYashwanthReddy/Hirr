package com.hyrrapp.modules.user.dto.privacy;

import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfilePrivacyResponse {

    private Long userId;
    private ProfileVisibilityMode visibilityMode;

    // Contact Information Privacy
    private Boolean showContactInfo;
    private Boolean showEmail;
    private Boolean showPhone;
    private Boolean showAddress;
    private Boolean showBirthday;
    private Boolean showInstantMessaging;

    // Section-Level Privacy
    private Boolean showHeadline;
    private Boolean showSummary;
    private Boolean showExperience;
    private Boolean showEducation;
    private Boolean showSkills;
    private Boolean showProjects;
    private Boolean showCertifications;
    private Boolean showHonors;
    private Boolean showPublications;
    private Boolean showPatents;
    private Boolean showCourses;
    private Boolean showVolunteer;
    private Boolean showTestScores;
    private Boolean showOrganizations;
    private Boolean showCauses;
    private Boolean showCareerBreaks;

    // Career Preferences & Resumes Privacy
    private Boolean showJobPreferences;
    private Boolean showResumes;
    private Boolean showNetwork;

    // Signals & Updates
    private Boolean recruiterSignal;
    private Boolean shareUpdates;

    private LocalDateTime updatedAt;
}
