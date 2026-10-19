package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionApprovalDecision;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionApprovalDto {

    private Long id;
    private Long exceptionId;
    private String action;
    private Long actorId;
    private String actorEmail;
    private ExceptionApprovalDecision decision;
    private String comments;
    private LocalDateTime createdAt;
}
