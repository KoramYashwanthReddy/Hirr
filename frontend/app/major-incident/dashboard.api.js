// Major Incident Management API Client (Module 76)
const BASE_URL = '/api/v1/support/major-incidents';

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };
}

async function handleResponse(response) {
    if (!response.ok) {
        let errorMsg = `HTTP Error ${response.status} ${response.statusText}`;
        try {
            const data = await response.json();
            errorMsg = data.message || data.error || errorMsg;
        } catch {
            // ignore non-json error responses
        }
        throw new Error(errorMsg);
    }
    if (response.status === 204) {
        return null;
    }
    return await response.json();
}

export async function createMajorIncident(data) {
    const res = await fetch(`${BASE_URL}`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function searchMajorIncidents(params = {}) {
    const query = new URLSearchParams();
    if (params.keyword) query.set('keyword', params.keyword);
    if (params.severity && params.severity !== 'ALL') query.set('severity', params.severity);
    if (params.status && params.status !== 'ALL') query.set('status', params.status);
    if (params.category && params.category !== 'ALL') query.set('category', params.category);
    if (params.commanderId) query.set('commanderId', params.commanderId);
    if (params.page !== undefined) query.set('page', params.page);
    if (params.size !== undefined) query.set('size', params.size);

    const res = await fetch(`${BASE_URL}?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchMajorIncidentDashboardOverview() {
    const res = await fetch(`${BASE_URL}/dashboard-overview`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchMajorIncidentById(id) {
    const res = await fetch(`${BASE_URL}/${id}`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchMajorIncidentByReference(ref) {
    const res = await fetch(`${BASE_URL}/reference/${encodeURIComponent(ref)}`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchMajorIncidentDetail(id) {
    const res = await fetch(`${BASE_URL}/${id}/detail`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function updateMajorIncident(id, data) {
    const res = await fetch(`${BASE_URL}/${id}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

// Lifecycle Endpoints
export async function changeIncidentSeverity(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/lifecycle/severity`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function transitionIncidentStatus(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/lifecycle/transition`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function resolveMajorIncident(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/lifecycle/resolve`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function closeMajorIncident(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/lifecycle/close`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function cancelMajorIncident(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/lifecycle/cancel`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

// Coordination Endpoints
export async function assignIncidentCommander(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/commander`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchAssignmentHistory(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/commander/history`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function linkSupportCase(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/case-links`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function unlinkSupportCase(id, caseId, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/case-links/${encodeURIComponent(caseId)}`, {
        method: 'DELETE',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchLinkedCases(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/case-links`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchIncidentTimeline(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/timeline`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function addIncidentNote(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/notes`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchIncidentNotes(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/notes`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function createIncidentTask(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/tasks`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function updateIncidentTask(id, taskId, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/tasks/${taskId}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function completeIncidentTask(id, taskId, data = {}) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/tasks/${taskId}/complete`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchIncidentTasks(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/tasks`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function linkRelatedIncident(id, data) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/relationships`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchIncidentRelationships(id) {
    const res = await fetch(`${BASE_URL}/${id}/coordination/relationships`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

// =========================================================================
// Module 77: Customer Impact Assessment & Cross-Department Incident Response
// =========================================================================

export async function fetchImpactAssessment(incidentId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function createImpactAssessment(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function updateImpactAssessment(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function addImpactDimension(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/dimensions`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function removeImpactDimension(incidentId, dimensionId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/dimensions/${dimensionId}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function associateAffectedCompany(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/companies`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function removeAffectedCompany(incidentId, companyAssociationId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/companies/${companyAssociationId}`, {
        method: 'DELETE',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function attachImpactEvidence(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/evidence`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function verifyImpactAssessment(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/verify`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function reopenImpactAssessment(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/reopen`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchImpactAssessmentHistory(incidentId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/impact-assessments/history`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchImpactDashboardMetrics() {
    const res = await fetch(`/api/v1/support/major-incidents/impact-metrics`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

// Department Response Endpoints
export async function requestDepartmentParticipation(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/participations`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchDepartmentParticipations(incidentId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/participations`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function updateDepartmentParticipation(incidentId, participationId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/participations/${participationId}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function createResponseRequest(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function fetchResponseRequests(incidentId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchResponseRequestById(incidentId, requestId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests/${requestId}`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function assignResponseRequest(incidentId, requestId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests/${requestId}/assign`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function updateResponseRequestStatus(incidentId, requestId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests/${requestId}/status`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function recordResponseRequestBlocker(incidentId, requestId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests/${requestId}/blocker`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function submitResponseRequest(incidentId, requestId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/requests/${requestId}/submit`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function addResponseDependency(incidentId, data) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/dependencies`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    return handleResponse(res);
}

export async function removeResponseDependency(incidentId, dependencyId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/dependencies/${dependencyId}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

export async function fetchIncidentCoordinationSummary(incidentId) {
    const res = await fetch(`${BASE_URL}/${incidentId}/department-response/coordination-summary`, {
        headers: getAuthHeaders()
    });
    return handleResponse(res);
}

// Convenient aliases for UI controllers and tests
export const getMajorIncidentOverview = fetchMajorIncidentDashboardOverview;
export const getMajorIncidentById = fetchMajorIncidentDetail;
export const getLinkedCases = fetchLinkedCases;
export const getIncidentTimeline = fetchIncidentTimeline;
export const getIncidentTasks = fetchIncidentTasks;
export const getIncidentNotes = fetchIncidentNotes;
export const getIncidentRelationships = fetchIncidentRelationships;
export const getAssignmentHistory = fetchAssignmentHistory;
export const getImpactAssessment = fetchImpactAssessment;
export const getImpactAssessmentHistory = fetchImpactAssessmentHistory;
export const getDepartmentParticipations = fetchDepartmentParticipations;
export const getResponseRequests = fetchResponseRequests;
export const getCoordinationSummary = fetchIncidentCoordinationSummary;
export const getImpactDashboardMetrics = fetchImpactDashboardMetrics;


