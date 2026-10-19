package com.hyrrapp.modules.billing.contract.service;

import com.hyrrapp.modules.billing.contract.dto.ContractPricingBreakdownDto;
import com.hyrrapp.modules.billing.contract.dto.ContractRenewalPreviewDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;

import java.time.LocalDateTime;

public interface EnterpriseContractPricingService {

    ContractPricingBreakdownDto resolveContractPricing(
            Long companyId,
            Long planId,
            Integer seatCount,
            String currency,
            BillingInterval interval,
            LocalDateTime evaluationTime);

    ContractPricingBreakdownDto calculatePricingForContract(
            Long contractId,
            Integer seatCount,
            LocalDateTime evaluationTime);

    ContractRenewalPreviewDto previewRenewal(Long contractId);
}
