package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationStatusDistributionDto {

    private VerificationCaseStatus status;
    private String displayName;
    private long count;
    private double percentage;
}
