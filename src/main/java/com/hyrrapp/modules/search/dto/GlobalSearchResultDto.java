package com.hyrrapp.modules.search.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalSearchResultDto {
    private String id;
    private String title;
    private String subtitle;
    private String type;          // "User", "Application", "Interview", "Company", "Log", "Navigation"
    private String category;      // "USERS", "APPLICATIONS", "INTERVIEWS", "COMPANIES", "LOGS", "SETTINGS"
    private String badge;         // e.g. "Active", "Pending", "Scheduled", "Verified"
    private String badgeColor;    // "green", "blue", "orange", "purple", "gray"
    private String icon;          // "user", "file-text", "calendar", "building", "shield", "settings"
    private String targetView;    // e.g. "users", "applications", "interviews", "companies", "audit-logs", "integrations"
    private String targetId;      // e.g. "102"
}
