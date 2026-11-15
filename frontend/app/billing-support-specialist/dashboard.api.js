// Billing Support Specialist API Client (Zero-Mock Real Spring Boot Backend)
import { storage } from '../../js/core/storage.js';

export function getAuthToken() {
    return storage.getToken() ||
           localStorage.getItem('hyrr_access_token') ||
           localStorage.getItem('hyrr_auth_token') ||
           localStorage.getItem('auth_token') ||
           localStorage.getItem('token') ||
           sessionStorage.getItem('token') || '';
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Accept': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

export async function getBillingTickets(page = 0, size = 50) {
    const res = await fetch(`/api/v1/support/tickets/agent?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to fetch billing ticket queue`);
    }
    const data = await res.json();
    const list = Array.isArray(data) ? data : (data.content || data.tickets || []);
    // Filter for billing, invoice, subscription, refund, payment inquiries
    return list.filter(t => {
        const cat = (t.category || '').toUpperCase();
        const sub = (t.subject || '').toUpperCase();
        return cat.includes('BILL') || cat.includes('INVOICE') || cat.includes('PAY') || cat.includes('SUBSCRIPTION')
            || sub.includes('BILL') || sub.includes('INVOICE') || sub.includes('PAYMENT') || sub.includes('CHARGE')
            || cat === 'GENERAL' || !cat;
    });
}

export async function getTicketDetails(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load ticket details for ${reference}`);
    return await res.json();
}

export async function getTicketHistory(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/ownership-history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function postInternalBillingNote(reference, noteText) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
            content: noteText,
            noteType: 'BILLING_INVESTIGATION',
            isInternal: true
        })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record billing note: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function transitionTicketStatus(reference, targetStatus, reason) {
    const res = await fetch(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(reference)}/transitions`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({
            targetStatus,
            reason: reason || 'Billing specialist lifecycle transition'
        })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to transition ticket: HTTP ${res.status}`);
    }
    return await res.json();
}

// =========================================================================
// Module 68: Refund Requests, Disputes & Authorized Financial Approval Workflows
// =========================================================================

export async function createRefundRequest(data) {
    const res = await fetch('/api/v1/support/billing/refund-requests', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create refund request: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function searchRefundRequests(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/refund-requests?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search refund requests`);
    return await res.json();
}

export async function getRefundRequestById(id) {
    const res = await fetch(`/api/v1/support/billing/refund-requests/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to get refund request #${id}`);
    return await res.json();
}

export async function getRefundRequestByReference(reference) {
    const res = await fetch(`/api/v1/support/billing/refund-requests/reference/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to get refund request ${reference}`);
    return await res.json();
}

export async function assessRefundEligibility(transactionId) {
    const res = await fetch(`/api/v1/support/billing/refund-requests/eligibility/${encodeURIComponent(transactionId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to assess refund eligibility for TXN #${transactionId}`);
    return await res.json();
}

export async function cancelRefundRequest(id, cancellationReason) {
    const res = await fetch(`/api/v1/support/billing/refund-requests/${encodeURIComponent(id)}/cancel`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ cancellationReason })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to cancel refund request: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getRefundStats() {
    const res = await fetch('/api/v1/support/billing/refund-requests/stats', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch refund stats`);
    return await res.json();
}

export async function getRefundAuditEvents(id) {
    const res = await fetch(`/api/v1/support/billing/refund-requests/${encodeURIComponent(id)}/audit-events`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function submitRefundApproval(refundRequestId, data) {
    const res = await fetch(`/api/v1/support/billing/refund-approvals/${encodeURIComponent(refundRequestId)}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to submit refund approval: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getApprovalsForRequest(refundRequestId) {
    const res = await fetch(`/api/v1/support/billing/refund-approvals/${encodeURIComponent(refundRequestId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getApprovalPolicies() {
    const res = await fetch('/api/v1/support/billing/refund-approvals/policies', {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function executeRefund(refundRequestId, data = {}) {
    const res = await fetch(`/api/v1/support/billing/refund-executions/${encodeURIComponent(refundRequestId)}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to execute refund: HTTP ${res.status}`);
    }
    return await res.json();
}

// Payment Disputes API
export async function createPaymentDispute(data) {
    const res = await fetch('/api/v1/support/billing/disputes', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create payment dispute: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function searchPaymentDisputes(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/disputes?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search payment disputes`);
    return await res.json();
}

export async function getPaymentDisputeById(id) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to get dispute #${id}`);
    return await res.json();
}

export async function getPaymentDisputeByReference(reference) {
    const res = await fetch(`/api/v1/support/billing/disputes/reference/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to get dispute ${reference}`);
    return await res.json();
}

export async function updatePaymentDispute(id, data) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update dispute: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function resolvePaymentDispute(id, data) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/resolve`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to resolve dispute: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function addDisputeEvidence(id, evidenceData) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/evidence`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(evidenceData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to add dispute evidence: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getDisputeEvidence(id) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/evidence`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function addDisputeNote(id, noteData) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(noteData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to add dispute note: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getDisputeNotes(id) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/notes`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getDisputeAuditEvents(id) {
    const res = await fetch(`/api/v1/support/billing/disputes/${encodeURIComponent(id)}/audit-events`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

// =========================================================================
// Module 69: Subscription Entitlements, Plan Changes & Billing Reconciliation
// =========================================================================

export async function inspectSubscription(id) {
    const res = await fetch(`/api/v1/support/billing/subscriptions/${encodeURIComponent(id)}/inspection`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to inspect subscription: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function inspectCompanySubscription(companyId) {
    const res = await fetch(`/api/v1/support/billing/subscriptions/company/${encodeURIComponent(companyId)}/inspection`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to inspect company subscription: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function listSubscriptions(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/subscriptions?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to list subscriptions`);
    return await res.json();
}

export async function previewPlanChange(subscriptionId, targetPlanId) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/preview?subscriptionId=${encodeURIComponent(subscriptionId)}&targetPlanId=${encodeURIComponent(targetPlanId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to preview plan change: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function createPlanChangeRequest(data) {
    const res = await fetch('/api/v1/support/billing/plan-changes', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create plan change request: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function searchPlanChangeRequests(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/plan-changes?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search plan changes`);
    return await res.json();
}

export async function getPlanChangeRequestById(id) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch plan change request`);
    return await res.json();
}

export async function approvePlanChange(id, data) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}/approve`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to approve plan change: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function rejectPlanChange(id, data) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}/reject`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to reject plan change: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function cancelPlanChange(id, data) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}/cancel`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to cancel plan change: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function applyPlanChange(id) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}/apply`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to apply plan change: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getPlanChangeAuditEvents(id) {
    const res = await fetch(`/api/v1/support/billing/plan-changes/${encodeURIComponent(id)}/audit-events`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function triggerReconciliation(data) {
    const res = await fetch('/api/v1/support/billing/reconciliations/run', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to trigger reconciliation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function searchReconciliations(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/reconciliations?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search reconciliations`);
    return await res.json();
}

export async function getReconciliationById(id) {
    const res = await fetch(`/api/v1/support/billing/reconciliations/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch reconciliation`);
    return await res.json();
}

export async function getReconciliationStats() {
    const res = await fetch('/api/v1/support/billing/reconciliations/stats', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch reconciliation stats`);
    return await res.json();
}

export async function searchDiscrepancies(params = {}) {
    const qs = new URLSearchParams(params).toString();
    const res = await fetch(`/api/v1/support/billing/reconciliations/discrepancies?${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search discrepancies`);
    return await res.json();
}

export async function getDiscrepancyById(id) {
    const res = await fetch(`/api/v1/support/billing/reconciliations/discrepancies/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch discrepancy`);
    return await res.json();
}

export async function remediateDiscrepancy(id, data) {
    const res = await fetch(`/api/v1/support/billing/reconciliations/discrepancies/${encodeURIComponent(id)}/remediate`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to remediate discrepancy: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getSubscriptionAuditEvents(id) {
    const res = await fetch(`/api/v1/support/billing/subscriptions/${encodeURIComponent(id)}/audit-events`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getReconciliationAuditEvents(id) {
    const res = await fetch(`/api/v1/support/billing/reconciliations/${encodeURIComponent(id)}/audit-events`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

/**
 * Module 70: Billing Audit Trails, Financial Case Reporting & Resolution Verification
 */
export async function submitCaseResolution(caseId, payload) {
    const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/resolutions/submit`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({ message: res.statusText }));
        throw new Error(error.message || `Failed to submit case resolution (${res.status})`);
    }
    return await res.json();
}

export async function verifyCaseResolution(caseId, verificationId) {
    const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/resolutions/${encodeURIComponent(verificationId)}/verify`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({ message: res.statusText }));
        throw new Error(error.message || `Failed to verify case resolution (${res.status})`);
    }
    return await res.json();
}

export async function requestCaseReverification(caseId, verificationId, payload) {
    const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/resolutions/${encodeURIComponent(verificationId)}/reverify`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({ message: res.statusText }));
        throw new Error(error.message || `Failed to request reverification (${res.status})`);
    }
    return await res.json();
}

export async function reopenCaseAfterVerification(caseId, payload) {
    const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/reopen-after-verification`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({ message: res.statusText }));
        throw new Error(error.message || `Failed to reopen case (${res.status})`);
    }
    return await res.json();
}

export async function getCaseVerification(caseId) {
    const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/verification`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        if (res.status === 404) return null;
        throw new Error(`Failed to load case verification (${res.status})`);
    }
    return await res.json();
}

export async function getVerificationById(verificationId) {
    const res = await fetch(`/api/v1/support/billing/verifications/${encodeURIComponent(verificationId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to load verification (${res.status})`);
    return await res.json();
}

export async function searchVerifications(params = {}) {
    const qs = new URLSearchParams();
    if (params.caseCategory) qs.append('caseCategory', params.caseCategory);
    if (params.verificationStatus) qs.append('verificationStatus', params.verificationStatus);
    if (params.query) qs.append('query', params.query);
    if (params.page !== undefined) qs.append('page', params.page);
    if (params.size !== undefined) qs.append('size', params.size);

    const res = await fetch(`/api/v1/support/billing/verifications?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to search verifications (${res.status})`);
    return await res.json();
}

export async function getOperationalCaseSummary(params = {}) {
    const qs = new URLSearchParams();
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);
    if (params.caseCategory) qs.append('caseCategory', params.caseCategory);
    if (params.status) qs.append('status', params.status);

    const res = await fetch(`/api/v1/support/billing/reports/operational-summary?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch operational summary (${res.status})`);
    return await res.json();
}

export async function getResolutionPerformance(params = {}) {
    const qs = new URLSearchParams();
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);

    const res = await fetch(`/api/v1/support/billing/reports/resolution-performance?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch resolution performance (${res.status})`);
    return await res.json();
}

export async function getFinancialCaseOutcomes(params = {}) {
    const qs = new URLSearchParams();
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);

    const res = await fetch(`/api/v1/support/billing/reports/financial-outcomes?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch financial case outcomes (${res.status})`);
    return await res.json();
}

export async function getFinancialAmountSummaries(params = {}) {
    const qs = new URLSearchParams();
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);

    const res = await fetch(`/api/v1/support/billing/reports/financial-amounts?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch financial amounts (${res.status})`);
    return await res.json();
}

export async function exportBillingReportCsv(reportType = 'OPERATIONAL_SUMMARY', params = {}) {
    const qs = new URLSearchParams();
    qs.append('reportType', reportType);
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);

    const res = await fetch(`/api/v1/support/billing/reports/export?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const error = await res.json().catch(() => ({ message: res.statusText }));
        throw new Error(error.message || `Failed to export CSV report (${res.status})`);
    }
    return await res.blob();
}

export async function searchBillingAudits(params = {}) {
    const qs = new URLSearchParams();
    if (params.billingCaseId) qs.append('billingCaseId', params.billingCaseId);
    if (params.eventType) qs.append('eventType', params.eventType);
    if (params.actorId) qs.append('actorId', params.actorId);
    if (params.startDate) qs.append('startDate', params.startDate);
    if (params.endDate) qs.append('endDate', params.endDate);
    if (params.query) qs.append('query', params.query);
    if (params.page !== undefined) qs.append('page', params.page);
    if (params.size !== undefined) qs.append('size', params.size);

    const res = await fetch(`/api/v1/support/billing/audits?${qs.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to search billing audits (${res.status})`);
    return await res.json();
}

export async function getCaseBillingAudits(caseId) {
    const res = await fetch(`/api/v1/support/billing/audits/cases/${encodeURIComponent(caseId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export const billingSupportApi = {
    getBillingTickets,
    getTicketDetails,
    getTicketHistory,
    postInternalBillingNote,
    transitionTicketStatus,
    createRefundRequest,
    searchRefundRequests,
    getRefundRequestById,
    getRefundRequestByReference,
    assessRefundEligibility,
    cancelRefundRequest,
    getRefundStats,
    getRefundAuditEvents,
    submitRefundApproval,
    getApprovalsForRequest,
    getApprovalPolicies,
    executeRefund,
    createPaymentDispute,
    searchPaymentDisputes,
    getPaymentDisputeById,
    getPaymentDisputeByReference,
    updatePaymentDispute,
    resolvePaymentDispute,
    addDisputeEvidence,
    getDisputeEvidence,
    addDisputeNote,
    getDisputeNotes,
    getDisputeAuditEvents,
    inspectSubscription,
    inspectCompanySubscription,
    listSubscriptions,
    previewPlanChange,
    createPlanChangeRequest,
    searchPlanChangeRequests,
    getPlanChangeRequestById,
    approvePlanChange,
    rejectPlanChange,
    cancelPlanChange,
    applyPlanChange,
    getPlanChangeAuditEvents,
    triggerReconciliation,
    searchReconciliations,
    getReconciliationById,
    getReconciliationStats,
    searchDiscrepancies,
    getDiscrepancyById,
    remediateDiscrepancy,
    getSubscriptionAuditEvents,
    getReconciliationAuditEvents,
    submitCaseResolution,
    verifyCaseResolution,
    requestCaseReverification,
    reopenCaseAfterVerification,
    getCaseVerification,
    getVerificationById,
    searchVerifications,
    getOperationalCaseSummary,
    getResolutionPerformance,
    getFinancialCaseOutcomes,
    getFinancialAmountSummaries,
    exportBillingReportCsv,
    searchBillingAudits,
    getCaseBillingAudits
};

export default billingSupportApi;
