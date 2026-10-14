package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.IntegrityStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrityVerificationResult {

    private IntegrityStatus status;
    private long totalEventsVerified;
    private Long firstBrokenSequence;
    private String details;
    private Instant verifiedAt;
    private String recommendedAction;
}
