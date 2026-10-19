package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataExportPayload {
    private ExportHeader metadata;
    private Map<String, Object> account;
    private Map<String, Object> personalProfile;
    private List<Map<String, Object>> experiences;
    private List<Map<String, Object>> educations;
    private List<Map<String, Object>> skills;
    private List<Map<String, Object>> projects;
    private List<Map<String, Object>> certifications;
    private List<Map<String, Object>> honorsAndAwards;
    private List<Map<String, Object>> causes;
    private List<Map<String, Object>> documents;
    private Map<String, Object> jobPreferences;
    private Map<String, Object> privacySettings;
    private List<Map<String, Object>> consents;
    private List<String> excludedCategories;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportHeader {
        private String platform;
        private Long userId;
        private String userEmail;
        private LocalDateTime exportedAt;
        private LocalDateTime expiresAt;
        private String version;
    }
}
