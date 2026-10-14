package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolloutPreviewResponse {

    private String subjectId;
    private RolloutUnit rolloutUnit;
    private int bucket;
    private int rolloutPercentage;
    private boolean eligible;
    private String reason;
}
