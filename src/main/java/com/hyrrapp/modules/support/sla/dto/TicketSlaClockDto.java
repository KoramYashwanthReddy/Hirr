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
public class TicketSlaClockDto {

    private String id;
    private String ticketReference;
    private SlaCommitmentType commitmentType;
    private long targetMinutes;
    private boolean businessHoursOnly;
    private SlaClockState clockState;
    private String scheduleId;
    private String scheduleName;
    private String policyId;
    private int policyVersion;
    private Instant startedAt;
    private Instant lastTransitionAt;
    private Instant pausedAt;
    private Instant completedAt;
    private long accumulatedBusinessMinutes;
    private long accumulatedCalendarMinutes;
    private Instant deadline;
    private long remainingMinutes;
    private SlaClockStatus slaStatus;
    private double progressPercentage;
}

