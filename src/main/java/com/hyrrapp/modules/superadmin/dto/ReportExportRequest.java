package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportExportRequest {

    private String dateRange;
    private String startDate;
    private String endDate;
    private Boolean includeUsers;
    private Boolean includeAdmins;
    private Boolean includeSuspended;
    private Boolean includeSystemActivities;
    private Boolean includePlatformStats;
    private String reportType;
    private String format;
}
