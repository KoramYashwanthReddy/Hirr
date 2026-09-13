package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemAlertSettingsDto {
    private Integer cpuThresholdPct;
    private Integer memoryThresholdPct;
    private String recipientEmail;
    private String slackWebhookUrl;
}
