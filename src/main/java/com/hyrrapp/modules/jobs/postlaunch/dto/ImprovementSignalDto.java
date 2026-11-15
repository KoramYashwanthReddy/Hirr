package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.SignalSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementSignalDto {

    private String code;
    private String title;
    private String description;
    private SignalSeverity severity;
    private String metricObserved;
    private String threshold;
    private String measurementWindow;
    private String recommendation;
    private Boolean provisional;
    private LocalDateTime detectedAt;
}

