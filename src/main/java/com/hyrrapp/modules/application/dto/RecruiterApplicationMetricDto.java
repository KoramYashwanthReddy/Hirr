package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterApplicationMetricDto {
    private Long recruiterId;
    private String recruiterName;
    private String recruiterEmail;
    private long activeCount;
    private long totalAssignedCount;
}

