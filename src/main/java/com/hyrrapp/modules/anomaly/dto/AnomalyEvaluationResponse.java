package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.ContextClassification;
import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnomalyEvaluationResponse {

    private String subjectId;
    private ContextClassification contextClassification;
    private DeviceCategory deviceCategory;
    private String browserFamily;
    private String osFamily;
    private String networkPrefix;

    @Builder.Default
    private List<ReferralAnomalyFindingDto> findings = new ArrayList<>();

    private boolean elevatedConcern;
    private String summary;
}

