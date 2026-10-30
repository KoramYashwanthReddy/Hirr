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
public class AuditSearchRequestDto {
    private String eventType;
    private String resourceType;
    private String actorEmail;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
}

