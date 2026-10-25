package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.modules.superadmin.dto.PlatformSettingsResponse;
import com.hyrrapp.modules.superadmin.dto.UpdatePlatformSettingsRequest;
import com.hyrrapp.modules.superadmin.entity.PlatformSetting;
import com.hyrrapp.modules.superadmin.repository.SuperAdminSettingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminSettingsServiceImpl implements SuperAdminSettingsService {

    private final SuperAdminSettingRepository settingRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public PlatformSettingsResponse getPlatformSettings() {
        Map<String, String> settingsMap = loadAllSettingsAsMap();

        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter lastUpdatedFmt = DateTimeFormatter.ofPattern("MMM d, yyyy hh:mm a");

        int sessionTimeout = getInt(settingsMap, "sessionTimeoutMinutes", 60);
        int auditRetention = getInt(settingsMap, "logRetentionDays", 90);
        int maxLoginAttempts = getInt(settingsMap, "maxFailedLogins", 5);
        boolean allowReg = getBool(settingsMap, "allowPublicRegistration", true);
        String senderEmail = getVal(settingsMap, "senderEmail", "noreply@hyrrapp.com");
        String senderName = getVal(settingsMap, "senderName", "Hyrr Platform");
        boolean sysNotifs = getBool(settingsMap, "emailNotificationsEnabled", true);
        boolean advAnalytics = getBool(settingsMap, "analyticsTrackingEnabled", true);

        return PlatformSettingsResponse.builder()
                // General Settings
                .platformName(getVal(settingsMap, "platformName", "Hyrr Recruitment Platform"))
                .platformDescription(getVal(settingsMap, "platformDescription", "A comprehensive recruitment platform connecting talented professionals with great opportunities."))
                .supportEmail(getVal(settingsMap, "supportEmail", "support@hyrrapp.com"))
                .supportPhone(getVal(settingsMap, "supportPhone", "+91 98765 43210"))
                .logoUrl(getVal(settingsMap, "logoUrl", ""))

                // Security Settings
                .require2FAForAdmins(getBool(settingsMap, "require2FAForAdmins", true))
                .passwordMinLength(getInt(settingsMap, "passwordMinLength", 8))
                .maxFailedLogins(maxLoginAttempts)
                .sessionTimeoutMinutes(sessionTimeout)
                .enforceIpWhitelisting(getBool(settingsMap, "enforceIpWhitelisting", false))

                // Registration Settings
                .allowPublicRegistration(allowReg)
                .defaultUserRole(getVal(settingsMap, "defaultUserRole", "USER"))
                .requireEmailVerification(getBool(settingsMap, "requireEmailVerification", true))
                .allowOAuthSignups(getBool(settingsMap, "allowOAuthSignups", true))

                // Email Settings
                .smtpHost(getVal(settingsMap, "smtpHost", "smtp.hyrrapp.com"))
                .smtpPort(getInt(settingsMap, "smtpPort", 587))
                .senderEmail(senderEmail)
                .senderName(senderName)
                .enableTls(getBool(settingsMap, "enableTls", true))

                // Appearance Settings
                .primaryColor(getVal(settingsMap, "primaryColor", "#DC2626"))
                .darkModeEnabled(getBool(settingsMap, "darkModeEnabled", false))
                .customCss(getVal(settingsMap, "customCss", ""))

                // System Settings
                .logRetentionDays(auditRetention)
                .enableAuditLogging(getBool(settingsMap, "enableAuditLogging", true))
                .cacheDurationSeconds(getInt(settingsMap, "cacheDurationSeconds", 3600))

                // Quick Configuration Toggles
                .maintenanceMode(getBool(settingsMap, "maintenanceMode", false))
                .emailNotificationsEnabled(sysNotifs)
                .analyticsTrackingEnabled(advAnalytics)

                // Frontend compatibility aliases and extended preferences
                .allowRegistrations(allowReg)
                .showAnnouncement(getBool(settingsMap, "showAnnouncement", false))
                .announcementMsg(getVal(settingsMap, "announcementMsg", ""))
                .sessionTimeout(sessionTimeout)
                .auditRetention(auditRetention)
                .maxLoginAttempts(maxLoginAttempts)
                .passwordExpiry(getInt(settingsMap, "passwordExpiry", 180))
                .require2FA(getVal(settingsMap, "require2FA", "ADMINS_ONLY"))
                .fromName(senderName)
                .fromEmail(senderEmail)
                .smtpProvider(getVal(settingsMap, "smtpProvider", "SendGrid"))
                .sendSysNotifs(sysNotifs)
                .sendWeeklyReports(getBool(settingsMap, "sendWeeklyReports", false))
                .timezone(getVal(settingsMap, "timezone", "UTC"))
                .language(getVal(settingsMap, "language", "en-US"))
                .dateFormat(getVal(settingsMap, "dateFormat", "DD/MM/YYYY"))
                .itemsPerPage(getInt(settingsMap, "itemsPerPage", 25))
                .enableApiAccess(getBool(settingsMap, "enableApiAccess", true))
                .enableAdvAnalytics(advAnalytics)

                // Meta
                .platformVersion("v1.0.0")
                .environment("Production")
                .lastUpdated(getVal(settingsMap, "lastUpdated", now.format(lastUpdatedFmt)))
                .databaseStatus("Connected")
                .build();
    }

    @Override
    @Transactional
    public PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actorEmail) {
        validateSettings(request);

        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM d, yyyy hh:mm a");
        String lastUpdatedStr = now.format(fmt);

        // General
        if (request.getPlatformName() != null) saveKey("platformName", request.getPlatformName(), now);
        if (request.getPlatformDescription() != null) saveKey("platformDescription", request.getPlatformDescription(), now);
        if (request.getSupportEmail() != null) saveKey("supportEmail", request.getSupportEmail(), now);
        if (request.getSupportPhone() != null) saveKey("supportPhone", request.getSupportPhone(), now);
        if (request.getLogoUrl() != null) saveKey("logoUrl", request.getLogoUrl(), now);

        // Security
        if (request.getRequire2FAForAdmins() != null) saveKey("require2FAForAdmins", String.valueOf(request.getRequire2FAForAdmins()), now);
        if (request.getPasswordMinLength() != null) saveKey("passwordMinLength", String.valueOf(request.getPasswordMinLength()), now);
        if (request.getMaxFailedLogins() != null) saveKey("maxFailedLogins", String.valueOf(request.getMaxFailedLogins()), now);
        if (request.getMaxLoginAttempts() != null) saveKey("maxFailedLogins", String.valueOf(request.getMaxLoginAttempts()), now);
        if (request.getSessionTimeoutMinutes() != null) saveKey("sessionTimeoutMinutes", String.valueOf(request.getSessionTimeoutMinutes()), now);
        if (request.getSessionTimeout() != null) saveKey("sessionTimeoutMinutes", String.valueOf(request.getSessionTimeout()), now);
        if (request.getEnforceIpWhitelisting() != null) saveKey("enforceIpWhitelisting", String.valueOf(request.getEnforceIpWhitelisting()), now);
        if (request.getPasswordExpiry() != null) saveKey("passwordExpiry", String.valueOf(request.getPasswordExpiry()), now);
        if (request.getRequire2FA() != null) saveKey("require2FA", request.getRequire2FA(), now);

        // Registration
        if (request.getAllowPublicRegistration() != null) saveKey("allowPublicRegistration", String.valueOf(request.getAllowPublicRegistration()), now);
        if (request.getAllowRegistrations() != null) saveKey("allowPublicRegistration", String.valueOf(request.getAllowRegistrations()), now);
        if (request.getDefaultUserRole() != null) saveKey("defaultUserRole", request.getDefaultUserRole(), now);
        if (request.getRequireEmailVerification() != null) saveKey("requireEmailVerification", String.valueOf(request.getRequireEmailVerification()), now);
        if (request.getAllowOAuthSignups() != null) saveKey("allowOAuthSignups", String.valueOf(request.getAllowOAuthSignups()), now);

        // Email
        if (request.getSmtpHost() != null) saveKey("smtpHost", request.getSmtpHost(), now);
        if (request.getSmtpPort() != null) saveKey("smtpPort", String.valueOf(request.getSmtpPort()), now);
        if (request.getSenderEmail() != null) saveKey("senderEmail", request.getSenderEmail(), now);
        if (request.getFromEmail() != null) saveKey("senderEmail", request.getFromEmail(), now);
        if (request.getSenderName() != null) saveKey("senderName", request.getSenderName(), now);
        if (request.getFromName() != null) saveKey("senderName", request.getFromName(), now);
        if (request.getEnableTls() != null) saveKey("enableTls", String.valueOf(request.getEnableTls()), now);
        if (request.getSmtpProvider() != null) saveKey("smtpProvider", request.getSmtpProvider(), now);

        // Appearance
        if (request.getPrimaryColor() != null) saveKey("primaryColor", request.getPrimaryColor(), now);
        if (request.getDarkModeEnabled() != null) saveKey("darkModeEnabled", String.valueOf(request.getDarkModeEnabled()), now);
        if (request.getCustomCss() != null) saveKey("customCss", request.getCustomCss(), now);

        // System
        if (request.getLogRetentionDays() != null) saveKey("logRetentionDays", String.valueOf(request.getLogRetentionDays()), now);
        if (request.getAuditRetention() != null) saveKey("logRetentionDays", String.valueOf(request.getAuditRetention()), now);
        if (request.getEnableAuditLogging() != null) saveKey("enableAuditLogging", String.valueOf(request.getEnableAuditLogging()), now);
        if (request.getCacheDurationSeconds() != null) saveKey("cacheDurationSeconds", String.valueOf(request.getCacheDurationSeconds()), now);

        // Quick Config & Announcements
        if (request.getMaintenanceMode() != null) saveKey("maintenanceMode", String.valueOf(request.getMaintenanceMode()), now);
        if (request.getEmailNotificationsEnabled() != null) saveKey("emailNotificationsEnabled", String.valueOf(request.getEmailNotificationsEnabled()), now);
        if (request.getSendSysNotifs() != null) saveKey("emailNotificationsEnabled", String.valueOf(request.getSendSysNotifs()), now);
        if (request.getAnalyticsTrackingEnabled() != null) saveKey("analyticsTrackingEnabled", String.valueOf(request.getAnalyticsTrackingEnabled()), now);
        if (request.getEnableAdvAnalytics() != null) saveKey("analyticsTrackingEnabled", String.valueOf(request.getEnableAdvAnalytics()), now);
        if (request.getShowAnnouncement() != null) saveKey("showAnnouncement", String.valueOf(request.getShowAnnouncement()), now);
        if (request.getAnnouncementMsg() != null) saveKey("announcementMsg", request.getAnnouncementMsg(), now);
        if (request.getSendWeeklyReports() != null) saveKey("sendWeeklyReports", String.valueOf(request.getSendWeeklyReports()), now);
        if (request.getTimezone() != null) saveKey("timezone", request.getTimezone(), now);
        if (request.getLanguage() != null) saveKey("language", request.getLanguage(), now);
        if (request.getDateFormat() != null) saveKey("dateFormat", request.getDateFormat(), now);
        if (request.getItemsPerPage() != null) saveKey("itemsPerPage", String.valueOf(request.getItemsPerPage()), now);
        if (request.getEnableApiAccess() != null) saveKey("enableApiAccess", String.valueOf(request.getEnableApiAccess()), now);

        saveKey("lastUpdated", lastUpdatedStr, now);

        auditLogService.logAction(null, actorEmail, null, null, "UPDATE_PLATFORM_SETTINGS", "Updated global platform settings & security configuration");

        return getPlatformSettings();
    }

    private void validateSettings(UpdatePlatformSettingsRequest req) {
        if (req.getPasswordMinLength() != null) {
            if (req.getPasswordMinLength() < 8 || req.getPasswordMinLength() > 128) {
                throw new IllegalArgumentException("Password minimum length must be between 8 and 128 characters");
            }
        }
        if (req.getMaxFailedLogins() != null) {
            if (req.getMaxFailedLogins() < 1 || req.getMaxFailedLogins() > 50) {
                throw new IllegalArgumentException("Max failed logins must be between 1 and 50");
            }
        }
        if (req.getMaxLoginAttempts() != null) {
            if (req.getMaxLoginAttempts() < 1 || req.getMaxLoginAttempts() > 50) {
                throw new IllegalArgumentException("Max login attempts must be between 1 and 50");
            }
        }
        if (req.getSessionTimeoutMinutes() != null) {
            if (req.getSessionTimeoutMinutes() < 1 || req.getSessionTimeoutMinutes() > 1440) {
                throw new IllegalArgumentException("Session timeout must be between 1 and 1440 minutes");
            }
        }
        if (req.getSessionTimeout() != null) {
            if (req.getSessionTimeout() < 1 || req.getSessionTimeout() > 1440) {
                throw new IllegalArgumentException("Session timeout must be between 1 and 1440 minutes");
            }
        }
        if (req.getSmtpPort() != null) {
            if (req.getSmtpPort() < 1 || req.getSmtpPort() > 65535) {
                throw new IllegalArgumentException("SMTP port must be a valid port number (1-65535)");
            }
        }
    }

    private void saveKey(String key, String val, LocalDateTime now) {
        PlatformSetting setting = settingRepository.findByKey(key)
                .orElse(PlatformSetting.builder().key(key).build());
        setting.setValue(val);
        setting.setUpdatedAt(now);
        settingRepository.save(setting);
    }

    private Map<String, String> loadAllSettingsAsMap() {
        List<PlatformSetting> list = settingRepository.findAll();
        Map<String, String> map = new HashMap<>();
        for (PlatformSetting s : list) {
            map.put(s.getKey(), s.getValue());
        }
        return map;
    }

    private String getVal(Map<String, String> map, String key, String defaultVal) {
        return map.getOrDefault(key, defaultVal);
    }

    private boolean getBool(Map<String, String> map, String key, boolean defaultVal) {
        String val = map.get(key);
        if (val == null) return defaultVal;
        return Boolean.parseBoolean(val);
    }

    private int getInt(Map<String, String> map, String key, int defaultVal) {
        String val = map.get(key);
        if (val == null) return defaultVal;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }
}
