package com.hyrrapp.modules.referral.recovery.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeCampaignRequest {

    private String notes;

    private LocalDateTime newEndDate;
}

