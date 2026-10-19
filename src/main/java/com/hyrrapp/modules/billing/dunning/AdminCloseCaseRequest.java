package com.hyrrapp.modules.billing.dunning;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminCloseCaseRequest {

    @NotBlank(message = "Reason is required to close a recovery case")
    private String reason;
}
