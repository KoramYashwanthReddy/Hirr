package com.hyrrapp.modules.communications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateNotificationSettingsRequest {
    private Boolean newApplicationAlerts;
    private Boolean interviewScheduleAlerts;
    private Boolean scorecardReminders;
    private Boolean securityAnomalyAlerts;
    private String digestFrequency;
    private String senderAddress;
}
