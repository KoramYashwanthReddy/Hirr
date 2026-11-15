package com.hyrrapp.modules.support.sla.deadline.dto;

import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaBreachRecordDto {

    private String id;
    private String ticketReference;
    private SlaCommitmentType commitmentType;
    private String deadlineId;
    private Instant deadline;
    private Instant breachConfirmedAt;
    private Instant actualCompletionAt;
    private String policyId;
    private int policyVersion;
    private String scheduleId;
    private long targetMinutes;
    private long businessMinutesAccumulatedAtBreach;
    private long overdueMinutes;
    private BreachReason breachReason;
    private BreachStatus status;
    private String evaluatedBy;
    private Instant createdAt;
    private Instant updatedAt;
}

