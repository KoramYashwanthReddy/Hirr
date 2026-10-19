package com.hyrrapp.modules.billing.dto.invoice;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceVoidRequestDto {
    @NotBlank(message = "Void reason is mandatory")
    private String reason;
}
