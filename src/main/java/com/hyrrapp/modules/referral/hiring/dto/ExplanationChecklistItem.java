package com.hyrrapp.modules.referral.hiring.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExplanationChecklistItem {
    private String criterion;
    private boolean passed;
    private String details;
}

