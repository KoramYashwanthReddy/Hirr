package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBillingCommunicationRequest {

    @NotBlank(message = "Message text is required")
    private String messageText;

    private Boolean isVisibleToCustomer;
}

