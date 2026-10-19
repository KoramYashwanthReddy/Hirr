package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.dto.tax.TaxProfileRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxProfileResponseDto;
import org.springframework.security.core.Authentication;

public interface TaxProfileService {

    /**
     * Retrieves the tax profile for an authorized billing account.
     */
    TaxProfileResponseDto getTaxProfile(Long billingAccountId, Authentication auth);

    /**
     * Creates or updates the tax profile for an authorized billing account with server-side validation.
     */
    TaxProfileResponseDto updateTaxProfile(Long billingAccountId, TaxProfileRequestDto request, Authentication auth);

    /**
     * Manually triggers or re-validates tax registration status.
     */
    TaxProfileResponseDto verifyTaxRegistration(Long billingAccountId, Authentication auth);
}
