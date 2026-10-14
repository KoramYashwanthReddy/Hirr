package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOverrideHistoryResponse {

    private Long id;
    private Long overrideId;
    private Long companyId;
    private Long featureFlagId;
    private String action;
    private String previousStatus;
    private String newStatus;
    private String previousType;
    private String newType;
    private String details;
    private String actor;
    private Long actorId;
    private Instant createdAt;
}
