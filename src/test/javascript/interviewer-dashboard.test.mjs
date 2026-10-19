import test from 'node:test';
import assert from 'node:assert/strict';

// Mock DOM elements and minimal browser globals
function setupMockDom() {
    const elements = new Map();

    global.window = {
        location: { search: '' },
        history: { pushState: () => {} }
    };
    global.document = {
        getElementById: (id) => elements.get(id) || null,
        querySelector: () => null,
        querySelectorAll: () => [],
        createElement: (tag) => {
            return {
                tagName: tag.toUpperCase(),
                id: '',
                classList: {
                    classes: new Set(),
                    add(c) { this.classes.add(c); },
                    remove(c) { this.classes.delete(c); },
                    contains(c) { return this.classes.has(c); }
                },
                setAttribute(k, v) { this[k] = v; },
                getAttribute(k) { return this[k] || null; },
                appendChild() {},
                innerHTML: '',
                textContent: '',
                style: {},
                addEventListener() {}
            };
        }
    };
    global.localStorage = {
        getItem: () => 'test-bearer-token',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

// Module 34 API Client simulation
const createInterviewerApiClient = (customFetch = fetch) => ({
    async getDashboardMetrics() {
        const res = await customFetch('/api/interviewer/dashboard', {
            method: 'GET',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async getMyInterviews({ page = 0, size = 10, filter = '', status = '', search = '' } = {}) {
        const params = new URLSearchParams();
        params.append('page', String(page));
        params.append('size', String(size));
        if (filter) params.append('filter', filter);
        if (status) params.append('status', status);
        if (search) params.append('search', search);

        const res = await customFetch(`/api/interviewer/interviews?${params.toString()}`, {
            method: 'GET',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async getPreparationDossier(interviewId) {
        const res = await customFetch(`/api/interviewer/interviews/${interviewId}/prep-dossier`, {
            method: 'GET',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async updatePrepChecklist(interviewId, checklistData) {
        const res = await customFetch(`/api/interviewer/interviews/${interviewId}/checklist`, {
            method: 'PATCH',
            headers: {
                'Authorization': 'Bearer test-bearer-token',
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(checklistData)
        });
        return await res.json();
    },

    async submitEvaluation(interviewId, evaluationData) {
        const res = await customFetch(`/api/interviewer/interviews/${interviewId}/evaluation`, {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer test-bearer-token',
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(evaluationData)
        });
        return await res.json();
    },

    async dismissRecommendation(recommendationId, reason = 'Dismissed by interviewer') {
        const res = await customFetch(`/api/v1/recommendations/interview-prep/${encodeURIComponent(recommendationId)}/dismiss?reason=${encodeURIComponent(reason)}`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    }
});

// HTML escaping helper
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

test('Module 34 - Interviewer API Client: getMyInterviews serializes filter and search correctly', async () => {
    let capturedUrl = '';
    const mockFetch = async (url) => {
        capturedUrl = url;
        return {
            ok: true,
            json: async () => ({
                success: true,
                data: { content: [], totalElements: 0, totalPages: 0 }
            })
        };
    };

    const client = createInterviewerApiClient(mockFetch);
    await client.getMyInterviews({ page: 1, size: 20, filter: 'today', search: 'Rahul Java' });

    assert.ok(capturedUrl.includes('/api/interviewer/interviews?'));
    assert.ok(capturedUrl.includes('page=1'));
    assert.ok(capturedUrl.includes('size=20'));
    assert.ok(capturedUrl.includes('filter=today'));
    assert.ok(capturedUrl.includes('search=Rahul+Java') || capturedUrl.includes('search=Rahul%20Java'));
});

test('Module 34 - Interviewer API Client: getPreparationDossier requests prep-dossier endpoint', async () => {
    let capturedUrl = '';
    const mockFetch = async (url) => {
        capturedUrl = url;
        return {
            ok: true,
            json: async () => ({
                success: true,
                data: {
                    interviewId: 401,
                    candidateName: 'Rahul Kumar',
                    candidateSkills: ['Java', 'Spring Boot'],
                    questionPrompts: []
                }
            })
        };
    };

    const client = createInterviewerApiClient(mockFetch);
    const res = await client.getPreparationDossier(401);

    assert.equal(capturedUrl, '/api/interviewer/interviews/401/prep-dossier');
    assert.equal(res.data.candidateName, 'Rahul Kumar');
    assert.deepEqual(res.data.candidateSkills, ['Java', 'Spring Boot']);
});

test('Module 34 - Interviewer API Client: updatePrepChecklist sends PATCH with checklist fields', async () => {
    let capturedUrl = '';
    let capturedMethod = '';
    let capturedBody = null;

    const mockFetch = async (url, options) => {
        capturedUrl = url;
        capturedMethod = options.method;
        capturedBody = JSON.parse(options.body);
        return {
            ok: true,
            json: async () => ({
                success: true,
                data: { ...capturedBody, interviewId: 401 }
            })
        };
    };

    const client = createInterviewerApiClient(mockFetch);
    const payload = {
        reviewedCandidateProfile: true,
        reviewedJobRequirements: true,
        reviewedQuestions: false,
        reviewedRubric: true,
        notes: 'Check concurrency and deadlock understanding'
    };

    const res = await client.updatePrepChecklist(401, payload);

    assert.equal(capturedUrl, '/api/interviewer/interviews/401/checklist');
    assert.equal(capturedMethod, 'PATCH');
    assert.equal(capturedBody.reviewedCandidateProfile, true);
    assert.equal(capturedBody.reviewedQuestions, false);
    assert.equal(capturedBody.notes, 'Check concurrency and deadlock understanding');
    assert.equal(res.success, true);
});

test('Module 34 - Interviewer API Client: submitEvaluation sends POST with scorecard scores and recommendation', async () => {
    let capturedUrl = '';
    let capturedMethod = '';
    let capturedBody = null;

    const mockFetch = async (url, options) => {
        capturedUrl = url;
        capturedMethod = options.method;
        capturedBody = JSON.parse(options.body);
        return {
            ok: true,
            json: async () => ({
                success: true,
                message: 'Evaluation submitted successfully',
                data: { id: 801, overallScore: 4.25, ...capturedBody }
            })
        };
    };

    const client = createInterviewerApiClient(mockFetch);
    const evalData = {
        technicalScore: 4,
        communicationScore: 5,
        problemSolvingScore: 4,
        systemDesignScore: 4,
        recommendation: 'STRONG_HIRE',
        feedback: 'Candidate demonstrated exceptional clarity on microservices resilient patterns and SQL transactions.'
    };

    const res = await client.submitEvaluation(502, evalData);

    assert.equal(capturedUrl, '/api/interviewer/interviews/502/evaluation');
    assert.equal(capturedMethod, 'POST');
    assert.equal(capturedBody.technicalScore, 4);
    assert.equal(capturedBody.recommendation, 'STRONG_HIRE');
    assert.equal(res.success, true);
    assert.equal(res.data.overallScore, 4.25);
});

test('Module 34 - Interviewer API Client: dismissRecommendation sends suppression POST with encoded reason', async () => {
    let capturedUrl = '';
    let capturedMethod = '';

    const mockFetch = async (url, options) => {
        capturedUrl = url;
        capturedMethod = options.method;
        return {
            ok: true,
            json: async () => ({ success: true, message: 'Dismissed' })
        };
    };

    const client = createInterviewerApiClient(mockFetch);
    await client.dismissRecommendation('REC:INTERVIEW_PREP:901', 'Candidate rescheduled by recruiter');

    assert.ok(capturedUrl.includes('/api/v1/recommendations/interview-prep/REC%3AINTERVIEW_PREP%3A901/dismiss'));
    assert.ok(capturedUrl.includes('reason=Candidate%20rescheduled%20by%20recruiter'));
    assert.equal(capturedMethod, 'POST');
});

test('Module 34 - Security: escapeHtml neutralizes script tags and attribute injections', () => {
    const maliciousName = '<script>alert("XSS")</script><b>Candidate</b>';
    const escaped = escapeHtml(maliciousName);

    assert.ok(!escaped.includes('<script>'));
    assert.ok(!escaped.includes('</script>'));
    assert.ok(escaped.includes('&lt;script&gt;'));
    assert.ok(escaped.includes('&lt;b&gt;Candidate&lt;/b&gt;'));

    const maliciousAttr = 'Rahul" onmouseover="alert(1)"';
    const escapedAttr = escapeHtml(maliciousAttr);
    assert.ok(!escapedAttr.includes('" onmouseover'));
    assert.ok(escapedAttr.includes('&quot; onmouseover=&quot;'));
});

test('Module 34 - Data Consistency: Evaluation validation ensures scores within 1..5 and valid recommendation enum', () => {
    const validRecommendations = ['STRONG_HIRE', 'HIRE', 'CONSIDER', 'HOLD', 'NO_HIRE'];

    function validateScorecard(data) {
        const errors = [];
        const scoreFields = ['technicalScore', 'communicationScore', 'problemSolvingScore'];
        for (const field of scoreFields) {
            const val = data[field];
            if (val === undefined || val === null || val < 1 || val > 5) {
                errors.push(`${field} must be an integer between 1 and 5`);
            }
        }
        if (data.systemDesignScore !== undefined && data.systemDesignScore !== null) {
            if (data.systemDesignScore < 1 || data.systemDesignScore > 5) {
                errors.push('systemDesignScore must be between 1 and 5');
            }
        }
        if (!validRecommendations.includes(data.recommendation)) {
            errors.push('Invalid recommendation value');
        }
        if (!data.feedback || data.feedback.trim().length === 0) {
            errors.push('Feedback is required');
        }
        return errors;
    }

    const invalidCard = {
        technicalScore: 6,
        communicationScore: 0,
        problemSolvingScore: 3,
        recommendation: 'MAYBE',
        feedback: ''
    };
    const errors = validateScorecard(invalidCard);
    assert.equal(errors.length, 4);

    const validCard = {
        technicalScore: 4,
        communicationScore: 5,
        problemSolvingScore: 4,
        systemDesignScore: 3,
        recommendation: 'HIRE',
        feedback: 'Good fundamental skills.'
    };
    const validErrors = validateScorecard(validCard);
    assert.equal(validErrors.length, 0);
});
