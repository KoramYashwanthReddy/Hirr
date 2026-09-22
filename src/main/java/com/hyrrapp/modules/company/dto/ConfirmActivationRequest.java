package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmActivationRequest {

    @AssertTrue(message = "You must confirm that the information provided is accurate")
    private Boolean confirmationAccepted;
}
