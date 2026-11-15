package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationCheckDto {

    private Long id;
    private Long verificationId;
    private String checkType;
    private String expectedCondition;
    private String observedCondition;
    private String checkResult;
    private String sourceReference;
    private String details;
    private LocalDateTime createdAt;
}
