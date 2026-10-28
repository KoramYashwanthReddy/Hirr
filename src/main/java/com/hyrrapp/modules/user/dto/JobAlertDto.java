package com.hyrrapp.modules.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobAlertDto {
    private Long id;
    private String title;
    private String location;
    private String query;
    private String department;
    private String workplace;
    private String employmentType;
    private String experienceLevel;
    private Integer salaryMin;
    private Integer salaryMax;
    private String currency;
    private String skills;
    private String frequency;
    private String notificationType;
    private String status;
    private LocalDateTime lastEvaluatedAt;
    private LocalDateTime lastNotifiedAt;
    private LocalDateTime createdAt;
}
