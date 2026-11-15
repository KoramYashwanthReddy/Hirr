package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBillingCaseRequest {

    @NotBlank(message = "Category is required")
    private String category;

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private String summary;

    private String ticketReference;

    private Long userId;

    private String userEmail;

    private String userName;

    private Long companyId;

    private String companyName;

    private Long subscriptionId;

    private String subscriptionReference;

    private Long invoiceId;

    private String invoiceNumber;

    private Long transactionId;

    private String transactionNo;

    private String priority;

    private String severity;
}

