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
                .maxFailedLogins(getInt(settingsMap, "maxFailedLogins", 5))
                .sessionTimeoutMinutes(getInt(settingsMap, "sessionTimeoutMinutes", 60))
                .enforceIpWhitelisting(getBool(settingsMap, "enforceIpWhitelisting", false))

                // Registration Settings
                .allowPublicRegistration(getBool(settingsMap, "allowPublicRegistration", true))
                .defaultUserRole(getVal(settingsMap, "defaultUserRole", "USER"))
                .requireEmailVerification(getBool(settingsMap, "requireEmailVerification", true))
                .allowOAuthSignups(getBool(settingsMap, "allowOAuthSignups", true))

                // Email Settings
                .smtpHost(getVal(settingsMap, "smtpHost", "smtp.hyrrapp.com"))
                .smtpPort(getInt(settingsMap, "smtpPort", 587))
                .senderEmail(getVal(settingsMap, "senderEmail", "noreply@hyrrapp.com"))
                .senderName(getVal(settingsMap, "senderName", "Hyrr Platform"))
                .enableTls(getBool(settingsMap, "enableTls", true))

                // Appearance Settings
                .primaryColor(getVal(settingsMap, "primaryColor", "#DC2626"))
                .darkModeEnabled(getBool(settingsMap, "darkModeEnabled", false))
                .customCss(getVal(settingsMap, "customCss", ""))

                // System Settings
                .logRetentionDays(getInt(settingsMap, "logRetentionDays", 90))
                .enableAuditLogging(getBool(settingsMap, "enableAuditLogging", true))
                .cacheDurationSeconds(getInt(settingsMap, "cacheDurationSeconds", 3600))

                // Quick Configuration Toggles
                .maintenanceMode(getBool(settingsMap, "maintenanceMode", false))
                .emailNotificationsEnabled(getBool(settingsMap, "emailNotificationsEnabled", true))
                .analyticsTrackingEnabled(getBool(settingsMap, "analyticsTrackingEnabled", true))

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
        if (request.getSessionTimeoutMinutes() != null) saveKey("sessionTimeoutMinutes", String.valueOf(request.getSessionTimeoutMinutes()), now);
        if (request.getEnforceIpWhitelisting() != null) saveKey("enforceIpWhitelisting", String.valueOf(request.getEnforceIpWhitelisting()), now);

        // Registration
        if (request.getAllowPublicRegistration() != null) saveKey("allowPublicRegistration", String.valueOf(request.getAllowPublicRegistration()), now);
        if (request.getDefaultUserRole() != null) saveKey("defaultUserRole", request.getDefaultUserRole(), now);
        if (request.getRequireEmailVerification() != null) saveKey("requireEmailVerification", String.valueOf(request.getRequireEmailVerification()), now);
        if (request.getAllowOAuthSignups() != null) saveKey("allowOAuthSignups", String.valueOf(request.getAllowOAuthSignups()), now);

        // Email
        if (request.getSmtpHost() != null) saveKey("smtpHost", request.getSmtpHost(), now);
        if (request.getSmtpPort() != null) saveKey("smtpPort", String.valueOf(request.getSmtpPort()), now);
        if (request.getSenderEmail() != null) saveKey("senderEmail", request.getSenderEmail(), now);
        if (request.getSenderName() != null) saveKey("senderName", request.getSenderName(), now);
        if (request.getEnableTls() != null) saveKey("enableTls", String.valueOf(request.getEnableTls()), now);

        // Appearance
        if (request.getPrimaryColor() != null) saveKey("primaryColor", request.getPrimaryColor(), now);
        if (request.getDarkModeEnabled() != null) saveKey("darkModeEnabled", String.valueOf(request.getDarkModeEnabled()), now);
        if (request.getCustomCss() != null) saveKey("customCss", request.getCustomCss(), now);

        // System
        if (request.getLogRetentionDays() != null) saveKey("logRetentionDays", String.valueOf(request.getLogRetentionDays()), now);
        if (request.getEnableAuditLogging() != null) saveKey("enableAuditLogging", String.valueOf(request.getEnableAuditLogging()), now);
        if (request.getCacheDurationSeconds() != null) saveKey("cacheDurationSeconds", String.valueOf(request.getCacheDurationSeconds()), now);

        // Quick Config
        if (request.getMaintenanceMode() != null) saveKey("maintenanceMode", String.valueOf(request.getMaintenanceMode()), now);
        if (request.getEmailNotificationsEnabled() != null) saveKey("emailNotificationsEnabled", String.valueOf(request.getEmailNotificationsEnabled()), now);
        if (request.getAnalyticsTrackingEnabled() != null) saveKey("analyticsTrackingEnabled", String.valueOf(request.getAnalyticsTrackingEnabled()), now);

        saveKey("lastUpdated", lastUpdatedStr, now);

        auditLogService.logAction(null, actorEmail, null, null, "UPDATE_PLATFORM_SETTINGS", "Updated global platform settings & security configuration");

        return getPlatformSettings();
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
