package com.hyrrapp.modules.support.technical.verification.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolutionReopenResponse {

    private Long id;
    private String reopenReference;
    private Long resolutionId;
    private String triggerType;
    private String reason;
    private String failedCriteriaSummary;
    private String reopenedById;
    private String reopenedByName;
    private LocalDateTime createdAt;
}

