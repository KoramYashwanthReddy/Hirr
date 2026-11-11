package com.hyrrapp.modules.referral.superadmin.killswitch.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyControlsSummaryDto {

    private boolean globalSuspensionActive;
    private int totalControlsConfigured;
    private int totalActiveControls;
    private int globalControlsActive;
    private int campaignSpecificControlsActive;
    private List<EmergencyControlStatusDto> activeControls;
    private Map<String, Boolean> statusByType;
    private LocalDateTime generatedAt;
}

