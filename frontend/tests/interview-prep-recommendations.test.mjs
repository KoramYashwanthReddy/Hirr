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

// Module 20 Client API Simulation
const createModule20ApiClient = (customFetch = fetch) => ({
    async getInterviewPrepRecommendations(params = {}) {
        const query = new URLSearchParams(params).toString();
        const res = await customFetch(`/api/v1/recommendations/interview-prep${query ? '?' + query : ''}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getInterviewPrepOverview() {
        const res = await customFetch(`/api/v1/recommendations/interview-prep/overview`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getPreparationDossier(interviewId) {
        const res = await customFetch(`/api/v1/recommendations/interview-prep/interviews/${interviewId}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async updateChecklist(interviewId, body) {
        const res = await customFetch(`/api/v1/recommendations/interview-prep/interviews/${interviewId}/checklist`, {
            method: 'PATCH',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': 'Bearer test-bearer-token'
            },
            body: JSON.stringify(body)
        });
        const json = await res.json();
        return json.data || json;
    },

    async dismissRecommendation(recommendationId, reason = 'Dismissed by user') {
        const res = await customFetch(`/api/v1/recommendations/interview-prep/${encodeURIComponent(recommendationId)}/dismiss?reason=${encodeURIComponent(reason)}`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    }
});

test('Module 20: Interview Preparation Recommendations feed returns prioritized actions with INTERVIEW_PREPARATION_PRIORITY score type', async () => {
    setupMockDom();

    const mockResponse = {
        success: true,
        data: {
            content: [
                {
                    recommendationId: 'prep:interview:701',
                    prepCategory: 'UPCOMING_INTERVIEW_PREPARATION',
                    priority: 'CRITICAL',
                    score: 100.0,
                    scoreType: 'INTERVIEW_PREPARATION_PRIORITY',
                    title: 'Prepare for Technical Interview: Alex Engineer',
                    explanation: 'Urgent: Interview with Alex Engineer is scheduled in 3 hours. Complete candidate briefing and review rubric.',
                    candidateName: 'Alex Engineer',
                    roundType: 'TECHNICAL',
                    actionUrl: '/app/interviewer/interview-details/?id=701',
                    actionButtonText: 'Open Preparation Dossier'
                },
                {
                    recommendationId: 'eval:interview:702',
                    prepCategory: 'INTERVIEW_FEEDBACK_DEADLINE',
                    priority: 'CRITICAL',
                    score: 100.0,
                    scoreType: 'INTERVIEW_PREPARATION_PRIORITY',
                    title: 'Submit Evaluation: Priya Sharma',
                    explanation: 'Overdue: Evaluation for completed interview with Priya Sharma is 52 hours overdue (exceeds SLA).',
                    candidateName: 'Priya Sharma',
                    roundType: 'TECHNICAL',
                    actionUrl: '/app/interviewer/evaluation-form/?id=702',
                    actionButtonText: 'Submit Evaluation'
                }
            ],
            totalElements: 2,
            totalPages: 1
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/interview-prep'));
        return {
            ok: true,
            status: 200,
            json: async () => mockResponse
        };
    };

    const client = createModule20ApiClient(mockFetch);
    const feed = await client.getInterviewPrepRecommendations({ page: 0, size: 10 });

    assert.equal(feed.content.length, 2);
    assert.equal(feed.content[0].scoreType, 'INTERVIEW_PREPARATION_PRIORITY');
    assert.equal(feed.content[0].priority, 'CRITICAL');
    assert.equal(feed.content[0].prepCategory, 'UPCOMING_INTERVIEW_PREPARATION');
    assert.ok(feed.content[0].explanation.includes('Alex Engineer'));
    assert.equal(feed.content[1].prepCategory, 'INTERVIEW_FEEDBACK_DEADLINE');
});

test('Module 20: Interview Preparation Dossier returns candidate briefing, tailored questions, rubric, and checklist', async () => {
    setupMockDom();

    const mockDossier = {
        success: true,
        data: {
            interviewId: 701,
            candidateName: 'Alex Engineer',
            jobTitle: 'Senior Java Architect',
            roundType: 'TECHNICAL',
            scheduledAt: '2026-10-18T10:30:00',
            durationMinutes: 60,
            meetingLink: 'https://meet.hirrapp.com/iv-701',
            candidateSkills: ['Java', 'Spring Boot', 'PostgreSQL', 'Docker'],
            questionPrompts: [
                {
                    category: 'Architecture & Concurrency',
                    competency: 'Thread Safety & Distributed State',
                    question: 'How would you design a thread-safe caching mechanism in Spring Boot?',
                    whatToLookFor: 'ConcurrentHashMap, Redis distributed locks, TTL strategies',
                    difficulty: 'ADVANCED'
                }
            ],
            rubricDimensions: [
                { name: 'Technical Knowledge & Engineering Rigor', maxScore: 5 },
                { name: 'Problem Solving & Analytical Thinking', maxScore: 5 }
            ],
            checklistCompleted: false,
            reviewedCandidateProfile: true,
            reviewedJobRequirements: true,
            reviewedQuestions: false,
            reviewedRubric: false
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/interview-prep/interviews/701'));
        return {
            ok: true,
            status: 200,
            json: async () => mockDossier
        };
    };

    const client = createModule20ApiClient(mockFetch);
    const dossier = await client.getPreparationDossier(701);

    assert.equal(dossier.interviewId, 701);
    assert.equal(dossier.candidateName, 'Alex Engineer');
    assert.equal(dossier.candidateSkills.length, 4);
    assert.equal(dossier.questionPrompts.length, 1);
    assert.equal(dossier.rubricDimensions.length, 2);
    assert.equal(dossier.checklistCompleted, false);
    assert.equal(dossier.reviewedCandidateProfile, true);
});

test('Module 20: Preparation Checklist PATCH endpoint toggles checklist items and marks completion', async () => {
    setupMockDom();

    let capturedBody = null;
    const mockUpdatedDossier = {
        success: true,
        data: {
            interviewId: 701,
            candidateName: 'Alex Engineer',
            checklistCompleted: true,
            reviewedCandidateProfile: true,
            reviewedJobRequirements: true,
            reviewedQuestions: true,
            reviewedRubric: true,
            checklistNotes: 'Candidate demonstrates strong microservices design patterns.'
        }
    };

    const mockFetch = async (url, options) => {
        assert.ok(url.includes('/api/v1/recommendations/interview-prep/interviews/701/checklist'));
        assert.equal(options.method, 'PATCH');
        capturedBody = JSON.parse(options.body);
        return {
            ok: true,
            status: 200,
            json: async () => mockUpdatedDossier
        };
    };

    const client = createModule20ApiClient(mockFetch);
    const updated = await client.updateChecklist(701, {
        reviewedCandidateProfile: true,
        reviewedJobRequirements: true,
        reviewedQuestions: true,
        reviewedRubric: true,
        notes: 'Candidate demonstrates strong microservices design patterns.',
        markCompleted: true
    });

    assert.equal(capturedBody.markCompleted, true);
    assert.equal(capturedBody.reviewedRubric, true);
    assert.equal(updated.checklistCompleted, true);
    assert.equal(updated.reviewedRubric, true);
});

test('Module 20: Interview Prep Overview returns operational metrics and next spotlight interview', async () => {
    setupMockDom();

    const mockOverview = {
        success: true,
        data: {
            upcomingInterviews: 5,
            todayInterviews: 2,
            pendingEvaluations: 3,
            overdueEvaluations: 1,
            prepNeeded: 2,
            hiringDecisionsPending: 4,
            completedInterviews: 28,
            nextUpcomingInterview: {
                interviewId: 701,
                candidateName: 'Alex Engineer',
                scheduledAt: '2026-10-18T10:30:00',
                hoursUntilInterview: 3
            }
        }
    };

    const mockFetch = async (url) => {
        assert.ok(url.includes('/api/v1/recommendations/interview-prep/overview'));
        return {
            ok: true,
            status: 200,
            json: async () => mockOverview
        };
    };

    const client = createModule20ApiClient(mockFetch);
    const overview = await client.getInterviewPrepOverview();

    assert.equal(overview.upcomingInterviews, 5);
    assert.equal(overview.todayInterviews, 2);
    assert.equal(overview.pendingEvaluations, 3);
    assert.equal(overview.overdueEvaluations, 1);
    assert.equal(overview.hiringDecisionsPending, 4);
    assert.equal(overview.nextUpcomingInterview.candidateName, 'Alex Engineer');
});

test('Module 20: Recommendation dismissal endpoint properly sends POST request', async () => {
    setupMockDom();

    let capturedUrl = null;
    const mockFetch = async (url, options) => {
        capturedUrl = url;
        assert.equal(options.method, 'POST');
        return {
            ok: true,
            status: 200,
            json: async () => ({ success: true })
        };
    };

    const client = createModule20ApiClient(mockFetch);
    await client.dismissRecommendation('prep:interview:701', 'Reviewed offline');

    assert.ok(capturedUrl.includes('/api/v1/recommendations/interview-prep/prep%3Ainterview%3A701/dismiss'));
    assert.ok(capturedUrl.includes('reason=Reviewed%20offline') || capturedUrl.includes('reason=Reviewed+offline'));
});
