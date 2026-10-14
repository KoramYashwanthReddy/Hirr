package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyOverrideStatsResponse {

    private long totalOverrides;
    private long activeOverrides;
    private long scheduledOverrides;
    private long expiredOverrides;
    private long revokedOverrides;
}
