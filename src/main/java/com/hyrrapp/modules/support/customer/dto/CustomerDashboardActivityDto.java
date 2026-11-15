package com.hyrrapp.modules.support.customer.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDashboardActivityDto {
    private String publicReference;
    private String activityType;
    private String summary;
    private String actorType;
    private String actorName;
    private Instant createdAt;
}

