package com.hyrrapp.modules.application.transparency.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidatePermittedActionsDto {

    private boolean canWithdraw;
    private boolean canViewInterviews;
    private boolean canViewOffer;
    private boolean canDownloadResume;
}

