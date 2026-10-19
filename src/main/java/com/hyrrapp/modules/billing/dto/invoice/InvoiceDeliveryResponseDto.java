package com.hyrrapp.modules.billing.dto.invoice;

import com.hyrrapp.modules.billing.entity.InvoiceDeliveryChannel;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryFailureClassification;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryStatus;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryTriggerType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDeliveryResponseDto {

    private Long id;
    private Long invoiceId;
    private String invoiceNumber;
    private Long documentId;
    private String recipientEmail;
    private String recipientName;
    private InvoiceDeliveryChannel deliveryChannel;
    private InvoiceDeliveryStatus deliveryStatus;
    private Integer attemptCount;
    private Integer maxAttempts;
    private LocalDateTime nextAttemptAt;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime sentAt;
    private LocalDateTime deliveredAt;
    private String failureReason;
    private InvoiceDeliveryFailureClassification failureClassification;
    private String providerMessageId;
    private InvoiceDeliveryTriggerType triggerType;
    private String triggeredBy;
    private LocalDateTime createdAt;

    @Builder.Default
    private List<InvoiceDeliveryAttemptDto> attempts = new ArrayList<>();
}
