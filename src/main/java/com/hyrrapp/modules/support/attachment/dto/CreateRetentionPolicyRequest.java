package com.hyrrapp.modules.support.attachment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRetentionPolicyRequest {

    @NotBlank(message = "Policy name is required")
    @Size(min = 2, max = 150, message = "Policy name must be between 2 and 150 characters")
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    private String description;

    @Builder.Default
    private String scope = "GLOBAL"; // 'GLOBAL', 'COMPANY', 'CATEGORY'

    @Builder.Default
    private String companyId = "GLOBAL";

    private String category;

    @Min(value = 1, message = "Retention days must be at least 1 day")
    @Max(value = 3650, message = "Retention days cannot exceed 10 years (3650 days)")
    @Builder.Default
    private Integer retentionDays = 365;

    @Builder.Default
    private String calculationBasis = "CREATION_TIME"; // 'CREATION_TIME', 'RELEASE_TIME'

    @Builder.Default
    private String expiryAction = "SOFT_DELETE"; // 'SOFT_DELETE', 'PERMANENT_DELETE'

    @Builder.Default
    private Boolean allowHoldOverride = true;
}
