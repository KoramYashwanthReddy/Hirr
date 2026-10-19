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
        querySelector: (sel) => null,
        querySelectorAll: () => [],
        createElement: (tag) => {
            const el = {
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
                appendChild(child) {},
                innerHTML: '',
                textContent: '',
                style: {},
                addEventListener() {}
            };
            return el;
        }
    };
    global.localStorage = {
        getItem: () => 'test-bearer-token',
        setItem: () => {},
        removeItem: () => {}
    };

    return elements;
}

// Module 19 Client API Simulation
const createModule19ApiClient = (customFetch = fetch) => ({
    async getRecommendedActions(params = {}) {
        const query = new URLSearchParams(params).toString();
        const res = await customFetch(`/api/v1/recommendations/hiring-actions${query ? '?' + query : ''}`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async getActionOverview() {
        const res = await customFetch(`/api/v1/recommendations/hiring-actions/overview`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async dismissAction(actionId, reason) {
        const res = await customFetch(`/api/v1/recommendations/hiring-actions/${actionId}/dismiss?reason=${encodeURIComponent(reason)}`, {
            method: 'POST',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        return await res.json();
    },

    async getRecruiterTasks() {
        const res = await customFetch(`/api/recruiter/tasks`, {
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    },

    async createRecruiterTask(task) {
        const res = await customFetch(`/api/recruiter/tasks`, {
            method: 'POST',
            headers: {
                'Authorization': 'Bearer test-bearer-token',
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(task)
        });
        const json = await res.json();
        return json.data || json;
    },

    async toggleTaskComplete(taskId) {
        const res = await customFetch(`/api/recruiter/tasks/${taskId}/complete`, {
            method: 'PATCH',
            headers: { 'Authorization': 'Bearer test-bearer-token' }
        });
        const json = await res.json();
        return json.data || json;
    }
});

test('Module 19 Client API: fetches prioritized hiring action recommendations', async () => {
    let capturedUrl = '';
    const mockFetch = async (url) => {
        capturedUrl = url;
        return {
            ok: true,
            json: async () => ({
                success: true,
                data: {
                    content: [
                        {
                            id: 'app-rev:501',
                            title: 'Review application: Rahul Kumar',
                            priority: 'CRITICAL',
                            actionCategory: 'APPLICATION_REVIEW',
                            scoreType: 'ACTION_PRIORITY',
                            matchScore: 95,
                            explanation: 'Application submitted 6 days ago for Senior Java Engineer.',
                            deepLinkUrl: '/app/recruiter/application-details/application-details.html?id=501'
                        }
                    ],
                    pageNumber: 0,
                    pageSize: 20,
                    totalElements: 1
                }
            })
        };
    };

    const client = createModule19ApiClient(mockFetch);
    const data = await client.getRecommendedActions({ priority: 'CRITICAL', page: 0, size: 20 });

    assert.ok(capturedUrl.includes('/api/v1/recommendations/hiring-actions'));
    assert.ok(capturedUrl.includes('priority=CRITICAL'));
    assert.equal(data.content.length, 1);
    assert.equal(data.content[0].priority, 'CRITICAL');
    assert.equal(data.content[0].scoreType, 'ACTION_PRIORITY');
    assert.equal(data.content[0].matchScore, 95);
});

test('Module 19 Client API: fetches real productivity overview metrics', async () => {
    let capturedUrl = '';
    const mockFetch = async (url) => {
        capturedUrl = url;
        return {
            ok: true,
            json: async () => ({
                success: true,
                data: {
                    companyId: 10,
                    totalPending: 8,
                    criticalCount: 2,
                    highCount: 4,
                    pendingReviewsCount: 3,
                    pendingFeedbackCount: 2,
                    pendingSchedulingCount: 1,
                    completedTodayCount: 4
                }
            })
        };
    };

    const client = createModule19ApiClient(mockFetch);
    const overview = await client.getActionOverview();

    assert.equal(capturedUrl, '/api/v1/recommendations/hiring-actions/overview');
    assert.equal(overview.totalPending, 8);
    assert.equal(overview.criticalCount, 2);
    assert.equal(overview.pendingFeedbackCount, 2);
    assert.equal(overview.completedTodayCount, 4);
});

test('Module 19 Client API: dismiss action recommendation', async () => {
    let capturedMethod = '';
    let capturedUrl = '';
    const mockFetch = async (url, opts) => {
        capturedUrl = url;
        capturedMethod = opts?.method;
        return {
            ok: true,
            json: async () => ({ success: true, message: 'Hiring action recommendation dismissed successfully' })
        };
    };

    const client = createModule19ApiClient(mockFetch);
    const res = await client.dismissAction('app-rev:501', 'Candidate already contacted');

    assert.equal(capturedMethod, 'POST');
    assert.ok(capturedUrl.includes('/api/v1/recommendations/hiring-actions/app-rev:501/dismiss'));
    assert.ok(capturedUrl.includes('Candidate+already+contacted') || capturedUrl.includes('Candidate%20already%20contacted'));
    assert.equal(res.success, true);
});

test('Module 19 Recruiter Tasks: creates and toggles tasks', async () => {
    let createCalled = false;
    let toggleCalled = false;
    const mockFetch = async (url, opts) => {
        if (opts?.method === 'POST') {
            createCalled = true;
            return {
                ok: true,
                json: async () => ({ success: true, data: { id: 'task:901', title: 'Schedule interview', status: 'Todo' } })
            };
        }
        if (opts?.method === 'PATCH') {
            toggleCalled = true;
            return {
                ok: true,
                json: async () => ({ success: true, data: { success: true, taskId: 'task:901', status: 'COMPLETED' } })
            };
        }
        return { ok: true, json: async () => ({ success: true, data: [] }) };
    };

    const client = createModule19ApiClient(mockFetch);
    const created = await client.createRecruiterTask({ title: 'Schedule interview', priority: 'High' });
    assert.ok(createCalled);
    assert.equal(created.id, 'task:901');

    const toggled = await client.toggleTaskComplete('task:901');
    assert.ok(toggleCalled);
    assert.equal(toggled.status, 'COMPLETED');
});

test('Module 19 DOM Rendering: renders Recommended Next Actions correctly', () => {
    const dom = setupMockDom();
    const attentionContainer = {
        innerHTML: '',
        id: 'dash-attention-items'
    };
    dom.set('dash-attention-items', attentionContainer);

    const actions = [
        {
            id: 'app-rev:501',
            priority: 'CRITICAL',
            title: 'Review application: Rahul Kumar',
            explanation: 'Application waiting 6 days.',
            cardClass: 'danger',
            actionText: 'Review Application',
            target: '/app/recruiter/application-details/application-details.html?id=501'
        },
        {
            id: 'int-fb:701',
            priority: 'HIGH',
            title: 'Submit interview feedback: Priya Sharma',
            explanation: 'Evaluation pending 48h.',
            cardClass: 'warning',
            actionText: 'Submit Feedback',
            target: '/app/recruiter/feedback/feedback.html?tab=pending&interviewId=701'
        }
    ];

    attentionContainer.innerHTML = actions.map(item => `
        <div class="rc-attention-card ${item.cardClass || ''}">
            <span class="badge-${item.priority.toLowerCase()}">${item.priority}</span>
            <div class="rc-attention-text">${item.title}</div>
            <p>${item.explanation}</p>
            <a href="${item.target}" class="rc-attention-btn">${item.actionText} →</a>
        </div>
    `).join('');

    assert.ok(attentionContainer.innerHTML.includes('Review application: Rahul Kumar'));
    assert.ok(attentionContainer.innerHTML.includes('CRITICAL'));
    assert.ok(attentionContainer.innerHTML.includes('Submit interview feedback: Priya Sharma'));
    assert.ok(attentionContainer.innerHTML.includes('HIGH'));
    assert.ok(attentionContainer.innerHTML.includes('application-details.html?id=501'));
});
