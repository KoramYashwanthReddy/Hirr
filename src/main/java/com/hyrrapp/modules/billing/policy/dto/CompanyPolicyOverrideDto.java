package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import lombok.*;

import java.time.LocalDateTime;

/**
 * DTO representing an active or historical company policy override.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyPolicyOverrideDto {

    private Long id;
    private Long companyId;
    private String featureKey;
    private PolicyCategory policyCategory;
    private Boolean enabled;
    private String configJson;
    private Integer version;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

