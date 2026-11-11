package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.RecipientTaxCategory;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationStatus;
import com.hyrrapp.modules.referral.tax.enums.TaxDocumentationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateRecipientTaxProfileRequest {

    @NotNull(message = "Recipient category is required")
    private RecipientTaxCategory recipientCategory;

    @NotBlank(message = "Tax residency country is required")
    private String taxResidencyCountry;

    private Boolean taxIdProvided;

    private String taxIdMasked;

    private TaxDocumentationStatus documentationStatus;

    private TaxDocumentationType documentationType;

    private String documentationReference;

    private String verificationNotes;
}
