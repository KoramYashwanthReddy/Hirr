/**
 * Recommendation Governance API Client (Module 32)
 */
window.RecommendationGovernanceApi = {
    async getMetrics(windowStart, windowEnd, companyId) {
        let url = '/api/v1/recommendations/governance/metrics';
        const params = new URLSearchParams();
        if (windowStart) params.append('windowStart', windowStart);
        if (windowEnd) params.append('windowEnd', windowEnd);
        if (companyId) params.append('companyId', companyId);
        if ([...params].length > 0) url += '?' + params.toString();

        const response = await fetch(url, {
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || ''),
                'Content-Type': 'application/json'
            }
        });
        if (!response.ok) throw new Error('Failed to fetch governance metrics');
        return await response.json();
    },

    async triggerEvaluation(scope = 'GLOBAL', companyId = null, notes = '') {
        const response = await fetch('/api/v1/recommendations/governance/evaluations/run', {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || ''),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                scope: scope,
                companyId: companyId,
                notes: notes,
                metricDefinitionsVersion: 'v1.0',
                recommendationRuleVersion: 'v1.0-deterministic'
            })
        });
        if (!response.ok) throw new Error('Failed to trigger evaluation run');
        return await response.json();
    },

    async getEvaluationRuns(page = 0, size = 20) {
        const response = await fetch(`/api/v1/recommendations/governance/evaluations?page=${page}&size=${size}`, {
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || '')
            }
        });
        if (!response.ok) throw new Error('Failed to fetch evaluation runs');
        return await response.json();
    },

    async getFindings(status = null, severity = null, page = 0, size = 20) {
        let url = `/api/v1/recommendations/governance/findings?page=${page}&size=${size}`;
        if (status) url += `&status=${status}`;
        if (severity) url += `&severity=${severity}`;

        const response = await fetch(url, {
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || '')
            }
        });
        if (!response.ok) throw new Error('Failed to fetch governance findings');
        return await response.json();
    },

    async reviewFinding(findingId, status, reviewNotes, recommendedRemediation) {
        const response = await fetch(`/api/v1/recommendations/governance/findings/${findingId}/review`, {
            method: 'PUT',
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || ''),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                status: status,
                reviewNotes: reviewNotes,
                recommendedRemediation: recommendedRemediation
            })
        });
        if (!response.ok) throw new Error('Failed to update finding review status');
        return await response.json();
    },

    async runFairnessAssessment(dimension = 'JOB_FUNCTION', companyId = null) {
        const response = await fetch('/api/v1/recommendations/governance/fairness/assess', {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || ''),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({
                dimension: dimension,
                companyId: companyId
            })
        });
        if (!response.ok) throw new Error('Failed to run operational fairness assessment');
        return await response.json();
    },

    async getFairnessAssessments(dimension = null, page = 0, size = 20) {
        let url = `/api/v1/recommendations/governance/fairness?page=${page}&size=${size}`;
        if (dimension) url += `&dimension=${dimension}`;

        const response = await fetch(url, {
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || '')
            }
        });
        if (!response.ok) throw new Error('Failed to fetch fairness assessments');
        return await response.json();
    },

    async getAuditHistory(page = 0, size = 20) {
        const response = await fetch(`/api/v1/recommendations/governance/audit?page=${page}&size=${size}`, {
            headers: {
                'Authorization': 'Bearer ' + (localStorage.getItem('token') || '')
            }
        });
        if (!response.ok) throw new Error('Failed to fetch governance audit history');
        return await response.json();
    }
};

