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
public class CompanyActivityLogResponse {
    private Long id;
    private Long companyId;
    private String actorName;
    private String actionType;
    private String description;
    private String details;
    private String targetEmail;
    private String targetRole;
    private LocalDateTime createdAt;
    private String timestampFormatted;
    private String relativeTime;
    private String iconType;
}
