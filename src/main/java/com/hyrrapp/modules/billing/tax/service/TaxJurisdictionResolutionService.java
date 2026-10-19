package com.hyrrapp.modules.billing.tax.service;

import com.hyrrapp.modules.billing.entity.TaxJurisdictionEntity;

public interface TaxJurisdictionResolutionService {

    /**
     * Resolves the authoritative tax jurisdiction for a given country, state/region, and postal code.
     */
    TaxJurisdictionEntity resolveJurisdiction(String countryCode, String stateRegionCode, String postalCode);

    /**
     * Resolves the authoritative tax jurisdiction for an existing billing account from its tax profile.
     */
    TaxJurisdictionEntity resolveForBillingAccount(Long billingAccountId);
}
