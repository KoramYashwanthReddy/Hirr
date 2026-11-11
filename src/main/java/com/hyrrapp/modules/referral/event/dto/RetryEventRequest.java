package com.hyrrapp.modules.referral.event.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryEventRequest {
    private String resolutionNotes;
    private Boolean forceImmediate;
}

