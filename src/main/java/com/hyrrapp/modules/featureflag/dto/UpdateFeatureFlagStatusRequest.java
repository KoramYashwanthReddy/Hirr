package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateFeatureFlagStatusRequest {

    private Boolean enabled;

    private String status;

    private String reason;

    private Long version;
}
