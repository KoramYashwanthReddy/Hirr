package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionApprovalDecision;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewSubscriptionExceptionRequest {

    @NotNull(message = "Decision is required")
    private ExceptionApprovalDecision decision;

    private String comments;
}
