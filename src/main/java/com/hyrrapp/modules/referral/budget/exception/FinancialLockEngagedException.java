package com.hyrrapp.modules.referral.budget.exception;

import org.springframework.security.access.AccessDeniedException;

public class FinancialLockEngagedException extends AccessDeniedException {

    private final Long companyId;
    private final Long campaignId;
    private final String reason;

    public FinancialLockEngagedException(Long companyId, Long campaignId, String reason) {
        super(String.format("Financial operations are locked for company %d%s: %s",
                companyId,
                campaignId != null ? " (campaign " + campaignId + ")" : "",
                reason != null ? reason : "Administrative financial lock engaged"));
        this.companyId = companyId;
        this.campaignId = campaignId;
        this.reason = reason;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getCampaignId() {
        return campaignId;
    }

    public String getReason() {
        return reason;
    }
}

