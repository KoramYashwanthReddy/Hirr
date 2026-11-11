package com.hyrrapp.modules.anomaly.dto;

import com.hyrrapp.modules.anomaly.model.ContextClassification;
import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralContextObservationDto {

    private Long id;
    private String observationReference;
    private Long companyId;
    private String subjectType;
    private String subjectId;
    private String browserFamily;
    private String osFamily;
    private DeviceCategory deviceCategory;
    private String networkPrefix;
    private ContextClassification contextClassification;
    private String activityType;
    private LocalDateTime observedAt;
}

