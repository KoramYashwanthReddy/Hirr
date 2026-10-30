package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferDeadlineExtensionRequest {

    @NotNull(message = "newExpirationDate is required")
    private LocalDateTime newExpirationDate;

    @NotBlank(message = "reason is required")
    private String reason;
}

