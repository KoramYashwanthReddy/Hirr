package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePlatformSettingsRequest {
    // General Settings
    private String platformName;
    private String platformDescription;
    private String supportEmail;
    private String supportPhone;
    private String logoUrl;

    // Security Settings
    private Boolean require2FAForAdmins;
    private Integer passwordMinLength;
    private Integer maxFailedLogins;
    private Integer sessionTimeoutMinutes;
    private Boolean enforceIpWhitelisting;

    // Registration Settings
    private Boolean allowPublicRegistration;
    private String defaultUserRole;
    private Boolean requireEmailVerification;
    private Boolean allowOAuthSignups;

    // Email Settings
    private String smtpHost;
    private Integer smtpPort;
    private String senderEmail;
    private String senderName;
    private Boolean enableTls;

    // Appearance Settings
    private String primaryColor;
    private Boolean darkModeEnabled;
    private String customCss;

    // System Settings
    private Integer logRetentionDays;
    private Boolean enableAuditLogging;
    private Integer cacheDurationSeconds;

    // Quick Configuration Toggles
    private Boolean maintenanceMode;
    private Boolean emailNotificationsEnabled;
    private Boolean analyticsTrackingEnabled;

    // Extended Preferences & Frontend Aliases
    private Boolean allowRegistrations;
    private Boolean showAnnouncement;
    private String announcementMsg;
    private Integer sessionTimeout;
    private Integer auditRetention;
    private Integer maxLoginAttempts;
    private Integer passwordExpiry;
    private String require2FA;
    private String fromName;
    private String fromEmail;
    private String smtpProvider;
    private Boolean sendSysNotifs;
    private Boolean sendWeeklyReports;
    private String timezone;
    private String language;
    private String dateFormat;
    private Integer itemsPerPage;
    private Boolean enableApiAccess;
    private Boolean enableAdvAnalytics;
}
