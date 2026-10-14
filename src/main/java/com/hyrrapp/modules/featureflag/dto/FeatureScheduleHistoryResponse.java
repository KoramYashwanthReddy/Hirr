package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureScheduleHistoryResponse {

    private Long id;
    private Long scheduleId;
    private int attemptNumber;
    private ScheduleStatus status;
    private Instant executedAt;
    private String executedAtFormatted;
    private String errorCode;
    private String errorMessage;
    private Long durationMs;
    private String executor;
}
