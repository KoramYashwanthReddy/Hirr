package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standardized Canonical Response DTO for Job Promotions (Module 18).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobPromotionResponse {

    private Long id;
    private Long jobId;
    private String jobTitle;
    private String accountType;
    private Long userId;
    private Long companyId;
    private String promotionTier;
    private String promotionTierDisplayName;
    private String status;
    private LocalDateTime scheduledStartAt;
    private LocalDateTime activatedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime cancelledAt;
    private String cancelledBy;
    private String cancelReason;
    private Integer impressionsCount;
    private Integer clicksCount;
    private Integer applicationsCount;
    private Boolean isActive;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}
