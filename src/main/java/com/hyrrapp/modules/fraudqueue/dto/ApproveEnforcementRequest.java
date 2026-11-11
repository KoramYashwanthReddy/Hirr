package com.hyrrapp.modules.fraudqueue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveEnforcementRequest {

    private String approvalNotes;

    @Builder.Default
    private Boolean executeImmediately = true;
}

