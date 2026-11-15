package com.hyrrapp.modules.support.customer.feedback.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportFeedbackEligibilityDto {

    private String publicReference;
    private String ticketStatus;
    private boolean eligible;
    private String ineligibleReason;
    private boolean alreadySubmitted;
    private SupportFeedbackRecordDto existingFeedback;
}

