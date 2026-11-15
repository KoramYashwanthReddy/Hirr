package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaClockTransitionDto {

    private String id;
    private String clockId;
    private SlaClockState fromState;
    private SlaClockState toState;
    private String reason;
    private Instant transitionedAt;
    private String actor;
    private long accumulatedBusinessMinutes;
}

