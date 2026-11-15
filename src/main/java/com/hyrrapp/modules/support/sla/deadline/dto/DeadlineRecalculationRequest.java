package com.hyrrapp.modules.support.sla.deadline.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeadlineRecalculationRequest {

    private String reason;
    private String triggerEvent;
}

