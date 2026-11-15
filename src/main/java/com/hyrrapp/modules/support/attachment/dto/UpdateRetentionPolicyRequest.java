package com.hyrrapp.modules.support.attachment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRetentionPolicyRequest {

    @Size(min = 2, max = 150, message = "Policy name must be between 2 and 150 characters")
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    private String description;

    @Min(value = 1, message = "Retention days must be at least 1 day")
    @Max(value = 3650, message = "Retention days cannot exceed 10 years (3650 days)")
    private Integer retentionDays;

    private String calculationBasis;

    private String expiryAction;

    private Boolean allowHoldOverride;

    private String status; // 'ACTIVE', 'INACTIVE'
}
