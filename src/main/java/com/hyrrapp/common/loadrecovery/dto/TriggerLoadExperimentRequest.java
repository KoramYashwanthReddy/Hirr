package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerLoadExperimentRequest {
    private String name;
    private String experimentType;
    private String workloadProfile;
    private Integer virtualUsers;
    private Integer durationSeconds;
    private Boolean simulateChaos;
    private String environment;
}

