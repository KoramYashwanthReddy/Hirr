package com.hyrrapp.modules.billing.organization.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnershipTransferRequest {

    @NotNull(message = "Target owner user ID is required")
    private Long targetOwnerUserId;

    @Email(message = "Target owner email must be valid")
    @Size(max = 150, message = "Target owner email cannot exceed 150 characters")
    private String targetOwnerEmail;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
