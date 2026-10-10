package com.hyrrapp.modules.user.dto.profile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

public class ProfileRequests {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HeaderIntroRequest {
        private String firstName;
        private String lastName;
        private String additionalName;
        private String pronouns;
        private String headline;
        private String currentPosition;
        private String industry;
        private String country;
        private String state;
        private String city;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AboutRequest {
        private String aboutSummary;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContactInfoRequest {
        private String phone;
        private String phoneType;
        private String address;
        private String birthdayMonth;
        private String birthdayDay;
        private String websiteUrl;
        private String websiteType;
        private String instantMessaging;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreferencesRequest {
        private Boolean publicVisibility;
        private Boolean shareUpdates;
        private Boolean recruiterSignal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OpenWorkRequest {
        private String jobTitles;
        private String locationTypes;
        private String preferredLocations;
        private String startDate;
        private String jobTypes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CustomUrlRequest {
        private String customUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CausesRequest {
        private List<String> causes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhotoRequest {
        private String photoUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoverPhotoRequest {
        private String coverPhotoUrl;
    }
}
