package com.hyrrapp.modules.billing.exception.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitSubscriptionExceptionRequest {
    private String comments;
}
