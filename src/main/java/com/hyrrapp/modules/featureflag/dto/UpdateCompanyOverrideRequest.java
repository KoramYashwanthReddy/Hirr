package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.CompanyOverrideStatus;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyOverrideRequest {

    private CompanyOverrideType overrideType;

    @Min(value = 0, message = "Rollout percentage cannot be less than 0")
    @Max(value = 100, message = "Rollout percentage cannot exceed 100")
    private Integer rolloutPercentage;

    private Instant startsAt;

    private Instant expiresAt;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    private CompanyOverrideStatus status;
}
