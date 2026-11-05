package com.hyrrapp.notification.tenantconfig.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantConfigurationDto {

    private Long id;
    private Long tenantId;
    private Long revision;
    private String schemaVersion;

    private String defaultLocale;
    private Integer reminderLeadTimeMinutes;
    private String senderDisplayName;
    private String replyToEmail;
    private String logoUrl;
    private String primaryBrandColorHex;

    private Boolean emailChannelEnabled;
    private Boolean inAppChannelEnabled;
    private Boolean smsChannelEnabled;
    private Boolean webhookChannelEnabled;

    private Boolean quietHoursEnabled;
    private String quietHoursStart;
    private String quietHoursEnd;
    private String timezone;
    private String digestFrequency;
    private String permittedCategories;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private String changeReason;
}

