package com.hyrrapp.modules.billing.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardUsageAlertDto {
    private String alertType;
    private String severity;
    private String title;
    private String message;
    private String actionUrl;
    private String actionLabel;
}
