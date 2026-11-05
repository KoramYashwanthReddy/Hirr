package com.hyrrapp.modules.billing.dto.invoice;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceCreditNoteRequestDto {

    @DecimalMin(value = "0.01", message = "Credit amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "Reason for credit note is required")
    private String reason;
}

