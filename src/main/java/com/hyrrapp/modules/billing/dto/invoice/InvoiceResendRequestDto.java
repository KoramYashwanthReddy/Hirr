package com.hyrrapp.modules.billing.dto.invoice;

import com.hyrrapp.modules.billing.entity.InvoiceDeliveryChannel;
import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResendRequestDto {

    @Email(message = "recipientEmail must be valid if specified")
    private String recipientEmail;

    private String reason;

    @Builder.Default
    private InvoiceDeliveryChannel deliveryChannel = InvoiceDeliveryChannel.EMAIL_LINK;
}
