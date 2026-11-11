package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.RecipientTaxCategory;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationStatus;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecipientTaxProfileDto {

    private Long id;
    private Long userId;
    private Long companyId;
    private RecipientTaxCategory recipientCategory;
    private String taxResidencyCountry;
    private Boolean taxIdProvided;
    private String taxIdMasked;
    private TaxDocumentationStatus documentationStatus;
    private TaxDocumentationType documentationType;
    private String documentationReference;
    private LocalDateTime verifiedAt;
    private Long verifiedByUserId;
    private String verificationNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
