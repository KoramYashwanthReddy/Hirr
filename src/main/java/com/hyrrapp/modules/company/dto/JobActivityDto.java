package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobActivityDto {
    private Long id;
    private Long jobId;
    private String jobTitle;
    private String action;
    private String actor;
    private LocalDateTime timestamp;
    private String details;
}
