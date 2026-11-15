package com.hyrrapp.modules.support.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationPolicyDto {
    private String policyId;
    private String category;
    private Boolean isMandatory;
    private List<String> allowedChannels;
    private Boolean enforceDelivery;
    private String description;
    private String updatedBy;
    private Instant updatedAt;
}

