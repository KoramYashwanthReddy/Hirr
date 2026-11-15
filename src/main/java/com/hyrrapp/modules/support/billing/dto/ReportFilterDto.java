package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportFilterDto {

    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String caseCategory;
    private String status;
    private String verificationStatus;
    private Long teamId;
    private String specialistId;
    private String currency;
}
