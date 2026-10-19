package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxCustomerClassification;
import com.hyrrapp.modules.billing.entity.TaxRegistrationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxProfileResponseDto {

    private Long id;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private String legalName;
    private String countryCode;
    private String stateRegionCode;
    private String city;
    private String postalCode;
    private String addressLine1;
    private String addressLine2;
    private String maskedTaxId;
    private String taxIdType;
    private TaxRegistrationStatus taxRegistrationStatus;
    private TaxCustomerClassification customerClassification;
    private String exemptionCertificateNumber;
    private String exemptionReason;
    private LocalDateTime exemptionExpiresAt;
    private String verificationNotes;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
