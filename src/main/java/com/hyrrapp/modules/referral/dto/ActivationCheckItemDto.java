package com.hyrrapp.modules.referral.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ActivationCheckItemDto {

    private String checkName;
    private boolean passed;
    private String details;
}

