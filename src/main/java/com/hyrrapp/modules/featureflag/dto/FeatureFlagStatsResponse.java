package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureFlagStatsResponse {

    private long totalFlags;
    private long enabledFlags;
    private long disabledFlags;
    private long archivedFlags;
}
