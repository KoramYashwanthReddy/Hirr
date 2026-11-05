package com.hyrrapp.notification.tenantconfig.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTenantConfigurationRequest {

    /**
     * Client's expected revision for optimistic concurrency control.
     * Optional on initial creation, recommended for updates.
     */
    private Long expectedRevision;

    @Pattern(regexp = "^(en|es|fr|de)$", message = "defaultLocale must be one of: en, es, fr, de")
    private String defaultLocale;

    @Min(value = 5, message = "reminderLeadTimeMinutes must be at least 5 minutes")
    @Max(value = 10080, message = "reminderLeadTimeMinutes cannot exceed 10080 minutes (7 days)")
    private Integer reminderLeadTimeMinutes;

    @Size(max = 100, message = "senderDisplayName cannot exceed 100 characters")
    private String senderDisplayName;

    @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "replyToEmail must be a valid email address")
    private String replyToEmail;

    @Size(max = 500, message = "logoUrl cannot exceed 500 characters")
    private String logoUrl;

    @Pattern(regexp = "^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$", message = "primaryBrandColorHex must be a valid hex color code (e.g. #1D4ED8)")
    private String primaryBrandColorHex;

    private Boolean emailChannelEnabled;
    private Boolean inAppChannelEnabled;
    private Boolean smsChannelEnabled;
    private Boolean webhookChannelEnabled;

    private Boolean quietHoursEnabled;

    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursStart must match 24-hour format HH:mm")
    private String quietHoursStart;

    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursEnd must match 24-hour format HH:mm")
    private String quietHoursEnd;

    @Size(max = 60, message = "timezone cannot exceed 60 characters")
    private String timezone;

    @Pattern(regexp = "^(DAILY|WEEKLY|NONE)$", message = "digestFrequency must be DAILY, WEEKLY, or NONE")
    private String digestFrequency;

    @Size(max = 500, message = "permittedCategories cannot exceed 500 characters")
    private String permittedCategories;

    @Size(max = 500, message = "changeReason cannot exceed 500 characters")
    private String changeReason;
}

