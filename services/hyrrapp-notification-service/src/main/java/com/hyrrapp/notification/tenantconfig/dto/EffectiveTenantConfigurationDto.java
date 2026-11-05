package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EffectiveTenantConfigurationDto {

    private Long tenantId;
    private Long revision;
    private String schemaVersion;

    // Resolved effective values
    private String defaultLocale;
    private Integer reminderLeadTimeMinutes;
    private String senderDisplayName;
    private String replyToEmail;
    private String logoUrl;
    private String primaryBrandColorHex;

    private boolean emailChannelEnabled;
    private boolean inAppChannelEnabled;
    private boolean smsChannelEnabled;
    private boolean webhookChannelEnabled;

    private boolean quietHoursEnabled;
    private String quietHoursStart;
    private String quietHoursEnd;
    private String timezone;
    private String digestFrequency;
    private String permittedCategories;

    private LocalDateTime evaluatedAt;

    @Builder.Default
    private Map<String, EffectiveSettingValue> settingsExplanation = new LinkedHashMap<>();
}

