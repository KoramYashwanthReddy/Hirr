package com.hyrrapp.modules.billing.exception.dto;

import com.hyrrapp.modules.billing.exception.domain.ExceptionAction;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionHistoryDto {

    private Long id;
    private Long exceptionId;
    private ExceptionAction action;
    private Long actorId;
    private String actorEmail;
    private SubscriptionExceptionStatus previousStatus;
    private SubscriptionExceptionStatus newStatus;
    private String reason;
    private String details;
    private LocalDateTime createdAt;
}
