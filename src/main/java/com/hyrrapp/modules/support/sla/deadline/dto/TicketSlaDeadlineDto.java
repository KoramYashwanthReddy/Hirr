package com.hyrrapp.modules.support.sla.deadline.dto;

import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class TicketSlaDeadlineDto {

    private String id;
    private String ticketReference;
    private SlaCommitmentType commitmentType;
    private String policyId;
    private int policyVersion;
    private String clockId;
    private String scheduleId;
    private String scheduleTimezone;
    private long targetMinutes;
    private boolean businessHoursOnly;
    private Instant calculatedDeadline;
    private DeadlineStatus status;
    private Instant actualCompletionAt;
    private Instant breachedAt;
    private Instant evaluatedAt;
    private long businessMinutesAccumulated;
    private long remainingBusinessMinutes;
    private long overdueMinutes;
    private int recalculationCount;
    private String lastRecalculationReason;
    private Instant createdAt;
    private Instant updatedAt;
    private long version;
}
