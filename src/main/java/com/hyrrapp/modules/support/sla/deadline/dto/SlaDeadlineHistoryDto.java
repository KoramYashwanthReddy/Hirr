package com.hyrrapp.modules.support.sla.deadline.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaDeadlineHistoryDto {

    private String id;
    private String deadlineId;
    private Instant previousDeadline;
    private Instant newDeadline;
    private String recalculationReason;
    private String triggerEvent;
    private String recalculatedBy;
    private Instant recalculatedAt;
}

