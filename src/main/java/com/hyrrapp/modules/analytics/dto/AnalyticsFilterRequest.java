package com.hyrrapp.modules.analytics.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsFilterRequest {
    private LocalDate from;
    private LocalDate to;
    private List<ApplicationStatus> statuses;
    private String company;
    private EmploymentType employmentType;
    private String location;
    private String jobTitle;
}
