/**
 * Module 10: Enterprise Referral Campaign Lifecycle Management — API Client
 */

export const referralCampaignsApi = {
    async createCampaign(payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async listCampaigns({ companyId, status, search, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (status) params.append('status', status);
        if (search) params.append('search', search);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/referrals/campaigns?${params.toString()}`);
        return handleResponse(response);
    },

    async getCampaignById(id, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}${query}`);
        return handleResponse(response);
    },

    async updateCampaign(id, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}${query}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async evaluateActivationReadiness(id, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/activation-readiness${query}`);
        return handleResponse(response);
    },

    async transitionCampaign(id, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/transition${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async activateCampaign(id, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/activate${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async scheduleCampaign(id, { scheduledStartDate, scheduledEndDate }, companyId) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        params.append('scheduledStartDate', scheduledStartDate);
        if (scheduledEndDate) params.append('scheduledEndDate', scheduledEndDate);

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/schedule?${params.toString()}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async pauseCampaign(id, reason, companyId) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (reason) params.append('reason', reason);

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/pause?${params.toString()}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async resumeCampaign(id, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/resume${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async closeCampaign(id, reason, companyId) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (reason) params.append('reason', reason);

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/close?${params.toString()}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async cancelCampaign(id, reason, companyId) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        params.append('reason', reason || '');

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/cancel?${params.toString()}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async archiveCampaign(id, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/archive${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async getCampaignLifecycleHistory(id, { page = 0, size = 20, companyId } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(id)}/history?${params.toString()}`);
        return handleResponse(response);
    },

    async runSchedulerSweep(companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/scheduler/sweep${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    // Module 11: Job-Specific Referral Campaign Configuration
    async getCampaignJobs(campaignId, companyId, status) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (status) params.append('status', status);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/jobs${query}`);
        return handleResponse(response);
    },

    async associateJobToCampaign(campaignId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/jobs${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async updateCampaignJob(campaignId, jobId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/jobs/${encodeURIComponent(jobId)}${query}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async removeCampaignJob(campaignId, jobId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/jobs/${encodeURIComponent(jobId)}${query}`, {
            method: 'DELETE'
        });
        return handleResponse(response);
    },

    async getAvailableJobsForCampaign(campaignId, { companyId, query: searchQuery, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (searchQuery) params.append('query', searchQuery);
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/available-jobs?${params.toString()}`);
        return handleResponse(response);
    },

    // Module 12: Referral Bounty Rules & Reward Eligibility Configuration
    async getBountyRules(campaignId, { companyId, status } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (status) params.append('status', status);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/bounty-rules${query}`);
        return handleResponse(response);
    },

    async createBountyRule(campaignId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/bounty-rules${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getBountyRuleById(ruleId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}${query}`);
        return handleResponse(response);
    },

    async updateBountyRule(ruleId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}${query}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async activateBountyRule(ruleId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}/activate${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async deactivateBountyRule(ruleId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}/deactivate${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async archiveBountyRule(ruleId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}/archive${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async getBountyRuleVersions(ruleId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-rules/${encodeURIComponent(ruleId)}/versions${query}`);
        return handleResponse(response);
    },

    async evaluateRewardEligibility(payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/bounty-evaluations/evaluate${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getEvaluationHistory(referralId, companyId) {
        const params = new URLSearchParams();
        params.append('referralId', referralId);
        if (companyId) params.append('companyId', companyId);
        const response = await fetch(`/api/v1/referrals/bounty-evaluations/history?${params.toString()}`);
        return handleResponse(response);
    },

    // Module 13: Secure Referral Token Generation & Collision Prevention
    async getCampaignTokens(campaignId, { companyId, status } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (status) params.append('status', status);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/tokens${query}`);
        return handleResponse(response);
    },

    async generateReferralToken(campaignId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/tokens${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload || {})
        });
        return handleResponse(response);
    },

    async getTokenById(tokenId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}${query}`);
        return handleResponse(response);
    },

    async resolvePublicToken(tokenValue) {
        const response = await fetch(`/api/v1/referrals/tokens/resolve/${encodeURIComponent(tokenValue)}`);
        return handleResponse(response);
    },

    // Module 14: Referral Link Lifecycle, Expiration & Revocation Management
    async revokeToken(tokenId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}/revoke${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload || {})
        });
        return handleResponse(response);
    },

    async extendTokenExpiration(tokenId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}/expiration${query}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload || {})
        });
        return handleResponse(response);
    },

    async sweepExpiredTokens() {
        const response = await fetch('/api/v1/referrals/tokens/sweep-expired', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' }
        });
        return handleResponse(response);
    },

    // Module 15: Multi-Channel Referral Link Distribution & Sharing Integration
    async getShareableLinks({ companyId, campaignId, jobId } = {}) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (campaignId) params.append('campaignId', campaignId);
        if (jobId) params.append('jobId', jobId);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/shareable-links${query}`);
        return handleResponse(response);
    },

    async getSharingPayload(tokenId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}/sharing-payload${query}`);
        return handleResponse(response);
    },

    async recordShareInteraction(tokenId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}/share-interactions${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getShareInteractionSummary(tokenId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/tokens/${encodeURIComponent(tokenId)}/share-interactions/summary${query}`);
        return handleResponse(response);
    },

    // Module 16: Referral Attribution Persistence & First-Touch Attribution Engine
    async establishAttribution(payload) {
        const response = await fetch('/api/v1/referrals/attributions/establish', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async associateApplication(payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/attributions/associate-application${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getMyAttributions() {
        const response = await fetch('/api/v1/referrals/attributions/me');
        return handleResponse(response);
    },

    async getCompanyAttributions(companyId, filters = {}) {
        const params = new URLSearchParams({ companyId });
        if (filters.campaignId) params.append('campaignId', filters.campaignId);
        if (filters.jobId) params.append('jobId', filters.jobId);
        if (filters.candidateUserId) params.append('candidateUserId', filters.candidateUserId);
        if (filters.status) params.append('status', filters.status);
        const response = await fetch(`/api/v1/referrals/attributions?${params.toString()}`);
        return handleResponse(response);
    },

    async getAttributionById(companyId, attributionId) {
        const response = await fetch(`/api/v1/referrals/attributions/${encodeURIComponent(attributionId)}?companyId=${encodeURIComponent(companyId)}`);
        return handleResponse(response);
    },

    // Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution
    async getAttributionConflicts(companyId, filters = {}) {
        const params = new URLSearchParams({ companyId });
        if (filters.campaignId) params.append('campaignId', filters.campaignId);
        if (filters.jobId) params.append('jobId', filters.jobId);
        if (filters.status) params.append('status', filters.status);
        if (filters.classification) params.append('classification', filters.classification);
        if (filters.page !== undefined) params.append('page', filters.page);
        if (filters.size !== undefined) params.append('size', filters.size);
        const response = await fetch(`/api/v1/referrals/attribution-conflicts?${params.toString()}`);
        return handleResponse(response);
    },

    async getAttributionConflictById(companyId, conflictId) {
        const response = await fetch(`/api/v1/referrals/attribution-conflicts/${encodeURIComponent(conflictId)}?companyId=${encodeURIComponent(companyId)}`);
        return handleResponse(response);
    },

    async resolveAttributionConflict(companyId, conflictId, payload) {
        const response = await fetch(`/api/v1/referrals/attribution-conflicts/${encodeURIComponent(conflictId)}/resolve?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async correctAttribution(companyId, attributionId, payload) {
        const response = await fetch(`/api/v1/referrals/attributions/${encodeURIComponent(attributionId)}/correct?companyId=${encodeURIComponent(companyId)}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getAttributionInteractions(companyId, filters = {}) {
        const params = new URLSearchParams({ companyId });
        if (filters.attributionId) params.append('attributionId', filters.attributionId);
        if (filters.candidateUserId) params.append('candidateUserId', filters.candidateUserId);
        if (filters.tokenId) params.append('tokenId', filters.tokenId);
        if (filters.page !== undefined) params.append('page', filters.page);
        if (filters.size !== undefined) params.append('size', filters.size);
        const response = await fetch(`/api/v1/referrals/attribution-interactions?${params.toString()}`);
        return handleResponse(response);
    },

    // Module 18: Referral Campaign Approval, Eligibility Policies & Policy Versioning
    async submitCampaignForApproval(campaignId, payload = {}, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/submit-approval${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async approveCampaign(campaignId, payload = {}, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/approve${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async rejectCampaign(campaignId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/reject${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getCampaignApprovalHistory(campaignId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/approval-history${query}`);
        return handleResponse(response);
    },

    async evaluateCampaignPolicy(campaignId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/campaigns/${encodeURIComponent(campaignId)}/evaluate-policy${query}`);
        return handleResponse(response);
    },

    async createPolicyVersion(payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies${query}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async updateDraftPolicyVersion(policyId, payload, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies/${encodeURIComponent(policyId)}${query}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async publishPolicyVersion(policyId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies/${encodeURIComponent(policyId)}/publish${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async retirePolicyVersion(policyId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies/${encodeURIComponent(policyId)}/retire${query}`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async getPolicyVersion(policyId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies/${encodeURIComponent(policyId)}${query}`);
        return handleResponse(response);
    },

    async getPolicyVersions(companyId, status) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (status) params.append('status', status);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/policies${query}`);
        return handleResponse(response);
    },

    async getActivePublishedPolicy(companyId, policyCode) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        if (policyCode) params.append('policyCode', policyCode);
        const query = params.toString() ? `?${params.toString()}` : '';
        const response = await fetch(`/api/v1/referrals/policies/active${query}`);
        return handleResponse(response);
    },

    async getPolicyImpact(policyId, companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/referrals/policies/${encodeURIComponent(policyId)}/impact${query}`);
        return handleResponse(response);
    },

    // Module 58: Hirr Credits Referral Integration & Administrative Credit Adjustments
    async getCompanyCreditAwards(companyId) {
        const response = await fetch(`/api/v1/referral-credits-integration/awards/company/${encodeURIComponent(companyId)}`);
        return handleResponse(response);
    },

    async getCompanyCreditTransactions(companyId) {
        const response = await fetch(`/api/v1/referral-credits-integration/transactions/company/${encodeURIComponent(companyId)}`);
        return handleResponse(response);
    },

    async applyAdminCreditAdjustment(payload) {
        const response = await fetch(`/api/v1/referral-credits-integration/admin/adjustments`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    // Module 69: Job Campaigns, Featured Listings & Recruitment Feature Credit Consumption
    async previewCampaignCreditBoost(payload) {
        const response = await fetch('/api/v1/credit-recruitment-features/preview', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async redeemCampaignCreditBoost(payload) {
        const response = await fetch('/api/v1/credit-recruitment-features/redeem', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async listCampaignCreditRedemptions(companyId, targetCampaignId = null, page = 0, size = 20) {
        const params = new URLSearchParams({ page, size });
        if (companyId) params.append('companyId', companyId);
        if (targetCampaignId) params.append('targetCampaignId', targetCampaignId);
        const response = await fetch(`/api/v1/credit-recruitment-features/redemptions?${params.toString()}`);
        return handleResponse(response);
    },

    // Module 70: Credit Redemption Failure Recovery, Idempotency & Reconciliation
    async getCreditRedemptionRecoveryStatus(operationReference) {
        const response = await fetch(`/api/v1/credit-redemption-recovery/operations/${encodeURIComponent(operationReference)}`);
        return handleResponse(response);
    },

    async recoverCreditRedemptionOperation(operationReference) {
        const response = await fetch(`/api/v1/credit-redemption-recovery/operations/${encodeURIComponent(operationReference)}/recover`, {
            method: 'POST'
        });
        return handleResponse(response);
    },

    async executeCreditReconciliationRun(payload = {}) {
        const response = await fetch('/api/v1/credit-redemption-recovery/reconciliation/runs', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async listCreditReconciliationFindings({ companyId = null, category = null, status = null, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams({ page, size });
        if (companyId) params.append('companyId', companyId);
        if (category) params.append('category', category);
        if (status) params.append('status', status);
        const response = await fetch(`/api/v1/credit-redemption-recovery/reconciliation/findings?${params.toString()}`);
        return handleResponse(response);
    },

    async resolveCreditReconciliationFinding(findingReference, payload) {
        const response = await fetch(`/api/v1/credit-redemption-recovery/reconciliation/findings/${encodeURIComponent(findingReference)}/resolve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async getCreditRecoveryOperationalSummary(companyId = null) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        const response = await fetch(`/api/v1/credit-redemption-recovery/summary${query}`);
        return handleResponse(response);
    },

    // Module 71: Credit Refunds, Cancellations & Spent-Credit Reversal Policies
    async listActiveCreditRefundPolicies() {
        const response = await fetch('/api/v1/credit-refunds/policies');
        return handleResponse(response);
    },

    async evaluateCreditRefundEligibility(payload) {
        const response = await fetch('/api/v1/credit-refunds/evaluate-eligibility', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async submitCreditRefundOrReversalRequest(payload) {
        const response = await fetch('/api/v1/credit-refunds/requests', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async reviewCreditRefundRequest(requestReference, payload) {
        const response = await fetch(`/api/v1/credit-refunds/requests/${encodeURIComponent(requestReference)}/review`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async cancelCreditRedemptionAndRefund(operationReference, { requestedRefundAmount = null, reasonType = null, reasonNotes = null, idempotencyKey } = {}) {
        const params = new URLSearchParams();
        if (requestedRefundAmount) params.append('requestedRefundAmount', requestedRefundAmount);
        if (reasonType) params.append('reasonType', reasonType);
        if (reasonNotes) params.append('reasonNotes', reasonNotes);

        const response = await fetch(`/api/v1/credit-refunds/cancellations/${encodeURIComponent(operationReference)}?${params.toString()}`, {
            method: 'POST',
            headers: { 'X-Idempotency-Key': idempotencyKey || `CANCEL-${Date.now()}` }
        });
        return handleResponse(response);
    },

    async listCreditRefundRequests({ accountPositionId = null, companyId = null, ownerUserId = null, status = null, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams({ page, size });
        if (accountPositionId) params.append('accountPositionId', accountPositionId);
        if (companyId) params.append('companyId', companyId);
        if (ownerUserId) params.append('ownerUserId', ownerUserId);
        if (status) params.append('status', status);
        const response = await fetch(`/api/v1/credit-refunds/requests?${params.toString()}`);
        return handleResponse(response);
    },

    // Module 72: Credit Transaction History, Statements & Audit Evidence
    async getCreditTransactionHistory({ walletReference = null, companyId = null, displayCategory = null, transactionType = null, direction = null, fromDate = null, toDate = null, searchKeyword = null, page = 0, size = 20 } = {}) {
        const params = new URLSearchParams({ page, size });
        if (walletReference) params.append('walletReference', walletReference);
        if (companyId) params.append('companyId', companyId);
        if (displayCategory) params.append('displayCategory', displayCategory);
        if (transactionType) params.append('transactionType', transactionType);
        if (direction) params.append('direction', direction);
        if (fromDate) params.append('fromDate', fromDate);
        if (toDate) params.append('toDate', toDate);
        if (searchKeyword) params.append('searchKeyword', searchKeyword);

        const response = await fetch(`/api/v1/credit-history/transactions?${params.toString()}`);
        return handleResponse(response);
    },

    async getCreditTransactionDetail(transactionReference) {
        const response = await fetch(`/api/v1/credit-history/transactions/${encodeURIComponent(transactionReference)}`);
        return handleResponse(response);
    },

    async generateCreditWalletStatement(payload) {
        const response = await fetch('/api/v1/credit-history/statements', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        return handleResponse(response);
    },

    async downloadCreditStatementCsv(payload) {
        const response = await fetch('/api/v1/credit-history/statements/export', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            throw new Error(`Failed to export statement: HTTP ${response.status}`);
        }
        return response.blob();
    }
};

async function handleResponse(response) {
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        const error = new Error(data.message || `HTTP ${response.status}`);
        error.status = response.status;
        error.code = data.code || 'UNKNOWN_ERROR';
        error.details = data.details || {};
        throw error;
    }
    return data.data;
}

