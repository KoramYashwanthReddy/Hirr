package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.CompanyOverrideStatus;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideType;
import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOverrideResponse {

    private Long id;
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private Long featureFlagId;
    private String featureFlagKey;
    private String featureFlagName;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private CompanyOverrideType overrideType;
    private Integer rolloutPercentage;
    private CompanyOverrideStatus status;
    private Instant startsAt;
    private Instant expiresAt;
    private String reason;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant revokedAt;
    private String revokedBy;
    private boolean active;
}
