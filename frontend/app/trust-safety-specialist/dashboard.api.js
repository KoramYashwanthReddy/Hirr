// Trust & Safety Specialist API Client (Zero-Mock Real Spring Boot Backend)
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

// Module 71: Trust and Safety Investigation Management Endpoints

export async function getTrustSafetyDashboardStats() {
    const res = await fetch('/api/v1/support/trust-safety/dashboard', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load Trust & Safety dashboard stats`);
    return await res.json();
}

export async function getQueueInvestigations(queue = 'UNASSIGNED', page = 0, size = 20) {
    const res = await fetch(`/api/v1/support/trust-safety/queues/${encodeURIComponent(queue)}?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load queue ${queue}`);
    return await res.json();
}

export async function searchInvestigations(params = {}) {
    const searchParams = new URLSearchParams();
    if (params.status && params.status !== 'ALL') searchParams.append('status', params.status);
    if (params.severity && params.severity !== 'ALL') searchParams.append('severity', params.severity);
    if (params.category && params.category !== 'ALL') searchParams.append('category', params.category);
    if (params.assignedInvestigatorId) searchParams.append('assignedInvestigatorId', params.assignedInvestigatorId);
    if (params.query) searchParams.append('query', params.query);
    searchParams.append('page', params.page || 0);
    searchParams.append('size', params.size || 20);

    const res = await fetch(`/api/v1/support/trust-safety/investigations?${searchParams.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search investigations`);
    return await res.json();
}

export async function getInvestigationById(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load investigation ${id}`);
    return await res.json();
}

export async function getInvestigationByRef(ref) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/ref/${encodeURIComponent(ref)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load investigation ${ref}`);
    return await res.json();
}

export async function registerInvestigation(payload) {
    const res = await fetch('/api/v1/support/trust-safety/investigations', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Investigation registration failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function assignInvestigator(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/assign`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Investigator assignment failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function transitionInvestigationStatus(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/transition`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Status transition failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function escalateInvestigation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/escalate`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Escalation failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function closeInvestigation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/close`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Investigation closure failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function reopenInvestigation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/reopen`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Investigation reopening failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function overrideConflict(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/conflict-override`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Conflict override failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function addInvestigationNote(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Note addition failed: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getInvestigationNotes(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/notes`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load investigation notes`);
    return await res.json();
}

export async function addRelatedEntity(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/related-entities`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to add related entity: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function removeRelatedEntity(id, entityId) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/related-entities/${encodeURIComponent(entityId)}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to remove related entity`);
}

export async function getRelatedEntities(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/related-entities`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load related entities`);
    return await res.json();
}

export async function addEvidenceReference(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/evidence`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to add evidence: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getEvidenceReferences(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/evidence`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load evidence references`);
    return await res.json();
}

export async function getAssignmentHistory(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/assignments`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getAuditEvents(id) {
    const res = await fetch(`/api/v1/support/trust-safety/investigations/${encodeURIComponent(id)}/audits`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

// Module 72: Fraudulent Jobs, Suspicious Companies & Recruitment Scam Investigations Endpoints

export async function getRecruitmentDashboardStats() {
    const res = await fetch('/api/v1/support/trust-safety/recruitment/investigations/dashboard', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load Recruitment Integrity dashboard stats`);
    return await res.json();
}

export async function getRecruitmentQueueInvestigations(queue = 'UNASSIGNED', page = 0, size = 20) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/queues/${encodeURIComponent(queue)}?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load recruitment queue ${queue}`);
    return await res.json();
}

export async function searchRecruitmentInvestigations(params = {}) {
    const searchParams = new URLSearchParams();
    if (params.subType && params.subType !== 'ALL') searchParams.append('subType', params.subType);
    if (params.finalFinding && params.finalFinding !== 'ALL') searchParams.append('finalFinding', params.finalFinding);
    if (params.companyId) searchParams.append('companyId', params.companyId);
    if (params.jobId) searchParams.append('jobId', params.jobId);
    searchParams.append('page', params.page || 0);
    searchParams.append('size', params.size || 20);

    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations?${searchParams.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search recruitment investigations`);
    return await res.json();
}

export async function getRecruitmentInvestigationById(id) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load recruitment investigation ${id}`);
    return await res.json();
}

export async function getRecruitmentInvestigationByRef(ref) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/ref/${encodeURIComponent(ref)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load recruitment investigation ${ref}`);
    return await res.json();
}

export async function createRecruitmentInvestigation(payload) {
    const res = await fetch('/api/v1/support/trust-safety/recruitment/investigations', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create recruitment investigation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getJobInvestigationContext(jobId) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/jobs/${encodeURIComponent(jobId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load job context`);
    return await res.json();
}

export async function getCompanyInvestigationContext(companyId) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/companies/${encodeURIComponent(companyId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load company context`);
    return await res.json();
}

export async function recordInvestigationFinding(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/findings`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record finding: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function linkRelatedInvestigation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/related`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to link related investigation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getRelatedInvestigationLinks(id) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/related`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load related investigation links`);
    return await res.json();
}

export async function removeRelatedInvestigationLink(id, linkId) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/related/${encodeURIComponent(linkId)}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to remove related investigation link`);
}

export async function recordAllegation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/allegations`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record allegation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getAllegationsByInvestigationId(id) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/allegations`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load allegations`);
    return await res.json();
}

export async function updateAllegationStatus(id, allegationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/investigations/${encodeURIComponent(id)}/allegations/${encodeURIComponent(allegationId)}`, {
        method: 'PATCH',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update allegation status: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function generateRiskIndicator(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/indicators/investigations/${encodeURIComponent(id)}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to generate risk indicator: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getIndicatorsByInvestigationId(id) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/indicators/investigations/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load risk indicators`);
    return await res.json();
}

export async function reviewRiskIndicator(id, indicatorId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/indicators/investigations/${encodeURIComponent(id)}/review/${encodeURIComponent(indicatorId)}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to review risk indicator: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function createRecommendation(id, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/recommendations/investigations/${encodeURIComponent(id)}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create recommendation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getRecommendationsByInvestigationId(id) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/recommendations/investigations/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load recommendations`);
    return await res.json();
}

export async function submitRecommendationForReview(id, recommendationId) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/recommendations/investigations/${encodeURIComponent(id)}/${encodeURIComponent(recommendationId)}/submit`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to submit recommendation for review: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function reviewRecommendation(id, recommendationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/recommendations/investigations/${encodeURIComponent(id)}/${encodeURIComponent(recommendationId)}/review`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to review recommendation: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function executeRecommendation(id, recommendationId, payload = {}) {
    const res = await fetch(`/api/v1/support/trust-safety/recruitment/recommendations/investigations/${encodeURIComponent(id)}/${encodeURIComponent(recommendationId)}/execute`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to execute recommendation: HTTP ${res.status}`);
    }
    return await res.json();
}


// =========================================================================
// Module 73: Harassment, Abuse, Impersonation & Misconduct Reporting Endpoints
// =========================================================================

export async function submitMisconductReport(payload) {
    const res = await fetch('/api/v1/support/trust-safety/reports', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to submit misconduct report`);
    }
    return await res.json();
}

export async function fetchMyReports(page = 0, size = 20, sortBy = 'createdAt', direction = 'DESC') {
    const res = await fetch(`/api/v1/support/trust-safety/reports/mine?page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load user reports`);
    return await res.json();
}

export async function fetchMyReportById(reportId) {
    const res = await fetch(`/api/v1/support/trust-safety/reports/${reportId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load report #${reportId}`);
    return await res.json();
}

export async function fetchMyReportByReference(reportReference) {
    const res = await fetch(`/api/v1/support/trust-safety/reports/reference/${encodeURIComponent(reportReference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load report ${reportReference}`);
    return await res.json();
}

export async function respondToReportInfoRequest(reportId, requestId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/reports/${reportId}/additional-information/${requestId}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to submit response to info request`);
    }
    return await res.json();
}

export async function fetchMisconductDashboardStats() {
    const res = await fetch('/api/v1/support/trust-safety/report-triage/dashboard', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load misconduct triage dashboard stats`);
    return await res.json();
}

export async function fetchMisconductQueue(queue = 'ALL_REPORTS', page = 0, size = 20, sortBy = 'createdAt', direction = 'DESC') {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/queue?queue=${encodeURIComponent(queue)}&page=${page}&size=${size}&sortBy=${sortBy}&direction=${direction}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load misconduct queue ${queue}`);
    return await res.json();
}

export async function fetchMisconductReportDetails(reportId) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load misconduct report details for #${reportId}`);
    return await res.json();
}

export async function recordReportTriageDecision(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/decisions`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to record triage decision`);
    }
    return await res.json();
}

export async function assignMisconductReport(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/assign`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to assign misconduct report`);
    }
    return await res.json();
}

export async function escalateMisconductReport(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/escalate`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to escalate misconduct report`);
    }
    return await res.json();
}

export async function linkReportInvestigation(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/link-investigation`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to link report to investigation`);
    }
    return await res.json();
}

export async function closeMisconductReport(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/close`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to close misconduct report`);
    }
    return await res.json();
}

export async function requestReportInfo(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/request-info`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to request additional info from reporter`);
    }
    return await res.json();
}

export async function addReportInternalNote(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-triage/${reportId}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to add internal report note`);
    }
    return await res.json();
}

export async function createMisconductRecommendation(reportId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-recommendations/reports/${reportId}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to create protective recommendation`);
    }
    return await res.json();
}

export async function fetchMisconductRecommendations(reportId) {
    const res = await fetch(`/api/v1/support/trust-safety/report-recommendations/reports/${reportId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch recommendations for report #${reportId}`);
    return await res.json();
}

export async function reviewMisconductRecommendation(recommendationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/report-recommendations/${recommendationId}/review`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to review protective recommendation`);
    }
    return await res.json();
}

export async function executeMisconductRecommendation(recommendationId, payload = {}) {
    const res = await fetch(`/api/v1/support/trust-safety/report-recommendations/${recommendationId}/execute`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to execute protective recommendation`);
    }
    return await res.json();
}

// =========================================================================
// Module 74: Investigation Evidence, Confidentiality & Authorized Enforcement
// =========================================================================

export async function registerInvestigationEvidence(investigationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/investigations/${investigationId}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to register evidence`);
    }
    return await res.json();
}

export async function fetchInvestigationEvidence(investigationId) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/investigations/${investigationId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load evidence for investigation #${investigationId}`);
    return await res.json();
}

export async function fetchEvidenceById(evidenceId) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/${evidenceId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load evidence item #${evidenceId}`);
    return await res.json();
}

export async function updateEvidenceMetadata(evidenceId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/${evidenceId}`, {
        method: 'PATCH',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to update evidence metadata`);
    }
    return await res.json();
}

export async function changeEvidenceSensitivity(evidenceId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/${evidenceId}/sensitivity`, {
        method: 'PATCH',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to change sensitivity level`);
    }
    return await res.json();
}

export async function fetchEvidenceHistory(evidenceId) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence/${evidenceId}/history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load handling history for evidence #${evidenceId}`);
    return await res.json();
}

export async function verifyEvidenceIntegrity(evidenceId, payload = {}) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence-integrity/${evidenceId}/verify`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to verify evidence integrity`);
    }
    return await res.json();
}

export async function fetchEvidenceIntegrityHistory(evidenceId) {
    const res = await fetch(`/api/v1/support/trust-safety/evidence-integrity/${evidenceId}/history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load integrity history for evidence #${evidenceId}`);
    return await res.json();
}

export async function createInvestigationAccessGrant(investigationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/access-grants/investigations/${investigationId}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to issue access grant`);
    }
    return await res.json();
}

export async function fetchInvestigationAccessGrants(investigationId) {
    const res = await fetch(`/api/v1/support/trust-safety/access-grants/investigations/${investigationId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load access grants for investigation #${investigationId}`);
    return await res.json();
}

export async function revokeInvestigationAccessGrant(grantId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/access-grants/${grantId}/revoke`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to revoke access grant`);
    }
    return await res.json();
}

export async function createEnforcementRecommendation(investigationId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/investigations/${investigationId}/recommendations`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to create enforcement recommendation`);
    }
    return await res.json();
}

export async function fetchEnforcementRecommendations(investigationId) {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/investigations/${investigationId}/recommendations`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load enforcement recommendations for investigation #${investigationId}`);
    return await res.json();
}

export async function fetchEnforcementRecommendationsByStatus(status = 'ALL') {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/recommendations?status=${encodeURIComponent(status)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load enforcement actions for status ${status}`);
    return await res.json();
}

export async function fetchEnforcementRecommendationById(actionId) {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/recommendations/${actionId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load enforcement action #${actionId}`);
    return await res.json();
}

export async function reviewEnforcementRecommendation(actionId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/recommendations/${actionId}/review`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to review enforcement recommendation`);
    }
    return await res.json();
}

export async function executeEnforcementAction(actionId, payload = {}) {
    const res = await fetch(`/api/v1/support/trust-safety/enforcement/recommendations/${actionId}/execute`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to execute enforcement action`);
    }
    return await res.json();
}

export async function fetchEvidenceDashboardStats() {
    const res = await fetch('/api/v1/support/trust-safety/evidence/dashboard-stats', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load evidence dashboard stats`);
    return await res.json();
}

// =========================================================================
// Module 75: Appeals, Repeat-Offender Analysis & Trust and Safety Audit Reporting
// =========================================================================

export async function submitAppeal(payload) {
    const res = await fetch('/api/v1/support/trust-safety/appeals', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to submit appeal`);
    }
    return await res.json();
}

export async function fetchMyAppeals(page = 0, size = 10) {
    const res = await fetch(`/api/v1/support/trust-safety/appeals/mine?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load my appeals`);
    return await res.json();
}

export async function fetchAppealById(appealId) {
    const res = await fetch(`/api/v1/support/trust-safety/appeals/${appealId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load appeal #${appealId}`);
    return await res.json();
}

export async function withdrawAppeal(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeals/${appealId}/withdraw`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to withdraw appeal`);
    }
    return await res.json();
}

export async function respondToAppealInfo(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeals/${appealId}/respond-info`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to respond to appeal information request`);
    }
    return await res.json();
}

export async function fetchAppealsQueue(params = {}) {
    const status = params.status || 'ALL';
    const category = params.category || 'ALL';
    const reviewerId = params.reviewerId ? `&reviewerId=${encodeURIComponent(params.reviewerId)}` : '';
    const page = params.page || 0;
    const size = params.size || 20;

    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/queue?status=${encodeURIComponent(status)}&category=${encodeURIComponent(category)}${reviewerId}&page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load appeals queue`);
    return await res.json();
}

export async function assignAppealReviewer(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/${appealId}/assign`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to assign appeal reviewer`);
    }
    return await res.json();
}

export async function declareAppealConflict(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/${appealId}/declare-conflict`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to declare conflict of interest`);
    }
    return await res.json();
}

export async function requestAdditionalAppealInfo(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/${appealId}/request-info`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to request additional information`);
    }
    return await res.json();
}

export async function decideAppeal(appealId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/${appealId}/decide`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to record appeal decision`);
    }
    return await res.json();
}

export async function executeAppealFollowUp(appealId, payload = {}) {
    const res = await fetch(`/api/v1/support/trust-safety/appeal-review/${appealId}/execute-follow-up`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to execute appeal follow-up`);
    }
    return await res.json();
}

export async function fetchRepeatAnalysis(targetType, targetId) {
    const res = await fetch(`/api/v1/support/trust-safety/repeat-analysis/${encodeURIComponent(targetType)}/${encodeURIComponent(targetId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to analyze target ${targetType} #${targetId}`);
    return await res.json();
}

export async function fetchUnreviewedRepeatAnalyses(page = 0, size = 20) {
    const res = await fetch(`/api/v1/support/trust-safety/repeat-analysis/unreviewed?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load unreviewed repeat analyses`);
    return await res.json();
}

export async function reviewRepeatAnalysis(analysisId, payload) {
    const res = await fetch(`/api/v1/support/trust-safety/repeat-analysis/${analysisId}/review`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to record repeat-offender review notes`);
    }
    return await res.json();
}

export async function fetchTrustSafetyAuditOverview(startDate = null, endDate = null) {
    let url = '/api/v1/support/trust-safety/audit-reports/overview';
    const params = [];
    if (startDate) params.push(`startDate=${encodeURIComponent(startDate)}`);
    if (endDate) params.push(`endDate=${encodeURIComponent(endDate)}`);
    if (params.length > 0) url += '?' + params.join('&');

    const res = await fetch(url, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load audit overview`);
    return await res.json();
}

export async function generateAuditReportExport(payload) {
    const res = await fetch('/api/v1/support/trust-safety/audit-reports/exports', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to generate audit report export`);
    }
    return await res.json();
}

export async function downloadAuditReportDirect(payload) {
    const res = await fetch('/api/v1/support/trust-safety/audit-reports/exports/download-direct', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `HTTP ${res.status}: Failed to download report`);
    }
    return await res.blob();
}
