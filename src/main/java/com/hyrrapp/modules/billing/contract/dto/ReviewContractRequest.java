package com.hyrrapp.modules.billing.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewContractRequest {
    @NotBlank(message = "Review comments are required")
    private String comments;

    private boolean requestChanges;
}
