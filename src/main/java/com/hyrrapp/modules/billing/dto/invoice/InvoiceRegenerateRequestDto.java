package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceRegenerateRequestDto {

    private String reason;
    private String templateVersion;
    private boolean forceRegenerate;
}
