package com.hyrrapp.modules.superadmin.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminIncidentTimelineDto {
    private Long id;
    private String incidentId;
    private String actor;
    private String action;
    private String note;
    private LocalDateTime createdAt;
}

