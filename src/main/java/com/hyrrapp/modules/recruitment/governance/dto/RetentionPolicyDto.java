package com.hyrrapp.modules.recruitment.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionPolicyDto {
    private Long id;
    private String dataCategory;
    private Integer retentionDurationDays;
    private String action;
    private Boolean isActive;
    private LocalDateTime updatedAt;
}

