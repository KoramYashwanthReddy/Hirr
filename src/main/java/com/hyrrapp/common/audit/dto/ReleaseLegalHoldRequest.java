package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseLegalHoldRequest {
    private String releaseReason;
}

