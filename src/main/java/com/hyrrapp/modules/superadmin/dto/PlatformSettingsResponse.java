package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformSettingsResponse {
    // General Settings
    private String platformName;
    private String platformDescription;
    private String supportEmail;
    private String supportPhone;
    private String logoUrl;

    // Security Settings
    private boolean require2FAForAdmins;
    private int passwordMinLength;
    private int maxFailedLogins;
    private int sessionTimeoutMinutes;
    private boolean enforceIpWhitelisting;

    // Registration Settings
    private boolean allowPublicRegistration;
    private String defaultUserRole;
    private boolean requireEmailVerification;
    private boolean allowOAuthSignups;

    // Email Settings
    private String smtpHost;
    private int smtpPort;
    private String senderEmail;
    private String senderName;
    private boolean enableTls;

    // Appearance Settings
    private String primaryColor;
    private boolean darkModeEnabled;
    private String customCss;

    // System Settings
    private int logRetentionDays;
    private boolean enableAuditLogging;
    private int cacheDurationSeconds;

    // Quick Configuration Toggles
    private boolean maintenanceMode;
    private boolean emailNotificationsEnabled;
    private boolean analyticsTrackingEnabled;

    // Meta Info
    private String platformVersion;
    private String environment;
    private String lastUpdated;
    private String databaseStatus;
}
