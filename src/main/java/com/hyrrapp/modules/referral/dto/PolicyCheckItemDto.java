package com.hyrrapp.modules.referral.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyCheckItemDto {

    private String ruleCode;
    private String ruleName;
    private boolean passed;
    private String details;
    private String reasonCode;
}

