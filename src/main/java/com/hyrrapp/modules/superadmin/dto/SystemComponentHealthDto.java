package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemComponentHealthDto {
    private String componentName;
    private String serviceType;
    private String status;
    private String statusColor;
    private String latency;
    private String uptimePercentage;
    private String details;
    private String lastChecked;
}
