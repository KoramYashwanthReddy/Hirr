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
    private String eventId;
    private Long companyId;
    private String actor;
    private String actorName;
    private String action;
    private String actionType;
    private String description;
    private String details;
    private String targetEmail;
    private String targetRole;
    private String category;
    private String status;
    private String ip;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime createdAt;
    private String timestamp;
    private String timestampFormatted;
    private String relativeTime;
    private String iconType;
}
