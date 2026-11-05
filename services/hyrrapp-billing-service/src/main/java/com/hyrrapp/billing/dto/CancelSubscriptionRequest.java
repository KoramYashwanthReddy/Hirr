package com.hyrrapp.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelSubscriptionRequest {
    private Long companyId;
    @Builder.Default
    private boolean immediate = false;
    private String reason;
    private String feedback;
}

