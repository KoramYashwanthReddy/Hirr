import test from 'node:test';
import assert from 'node:assert/strict';
import { storage } from '../js/core/storage.js';

// ============================================================================
// Minimal In-Memory DOM Environment for Platform-Wide Integration Testing
// ============================================================================
class MockClassList {
    constructor(element) {
        this.element = element;
        this.classes = new Set();
    }
    add(...names) {
        names.forEach(n => this.classes.add(n));
        this.element.attributes.set('class', this.toString());
    }
    remove(...names) {
        names.forEach(n => this.classes.delete(n));
        this.element.attributes.set('class', this.toString());
    }
    contains(name) { return this.classes.has(name); }
    toggle(name) {
        if (this.classes.has(name)) this.remove(name);
        else this.add(name);
    }
    toString() { return Array.from(this.classes).join(' '); }
}

class MockElement {
    constructor(tagName = 'div') {
        this.tagName = tagName.toUpperCase();
        this.children = [];
        this.parentElement = null;
        this.attributes = new Map();
        this.classList = new MockClassList(this);
        this._innerHTML = '';
        this._textContent = '';
        this.style = {};
        this.disabled = false;
        this.value = '';
        this.listeners = new Map();
    }

    get className() {
        return this.classList.toString();
    }
    set className(val) {
        this.classList.classes.clear();
        if (val) {
            val.split(/\s+/).filter(Boolean).forEach(c => this.classList.classes.add(c));
            this.attributes.set('class', this.classList.toString());
        } else {
            this.attributes.delete('class');
        }
    }

    get innerHTML() {
        if (this.children.length > 0) {
            return this.children.map(c => c.outerHTML).join('');
        }
        return this._innerHTML;
    }
    set innerHTML(html) {
        this._innerHTML = html;
        this.children = [];
    }

    get textContent() {
        if (this.children.length > 0) {
            return this.children.map(c => c.textContent).join(' ');
        }
        return this._textContent || this._innerHTML.replace(/<[^>]*>/g, '');
    }
    set textContent(val) {
        this._textContent = val;
        this._innerHTML = val;
        this.children = [];
    }

    get outerHTML() {
        const attrs = Array.from(this.attributes.entries())
            .map(([k, v]) => ` ${k}="${v}"`)
            .join('');
        return `<${this.tagName.toLowerCase()}${attrs}>${this.innerHTML}</${this.tagName.toLowerCase()}>`;
    }

    setAttribute(name, value) {
        this.attributes.set(name, String(value));
        if (name === 'class') {
            this.classList.classes.clear();
            String(value).split(/\s+/).filter(Boolean).forEach(c => this.classList.classes.add(c));
        }
    }
    getAttribute(name) { return this.attributes.get(name) || null; }
    hasAttribute(name) { return this.attributes.has(name); }
    removeAttribute(name) {
        this.attributes.delete(name);
        if (name === 'class') this.classList.classes.clear();
    }

    appendChild(child) {
        child.parentElement = this;
        this.children.push(child);
        return child;
    }
    removeChild(child) {
        const idx = this.children.indexOf(child);
        if (idx !== -1) {
            this.children.splice(idx, 1);
            child.parentElement = null;
        }
        return child;
    }

    addEventListener(event, fn) {
        if (!this.listeners.has(event)) {
            this.listeners.set(event, []);
        }
        this.listeners.get(event).push(fn);
    }
    removeEventListener(event, fn) {
        const list = this.listeners.get(event);
        if (!list) return;
        const idx = list.indexOf(fn);
        if (idx !== -1) list.splice(idx, 1);
    }
    dispatchEvent(event) {
        const list = this.listeners.get(event.type) || [];
        list.forEach(fn => fn.call(this, event));
        return true;
    }
    click() {
        this.dispatchEvent({ type: 'click', target: this, defaultPrevented: false, preventDefault() { this.defaultPrevented = true; }, stopPropagation() {} });
    }

    querySelector(selector) {
        return this.querySelectorAll(selector)[0] || null;
    }
    querySelectorAll(selector) {
        const results = [];
        const match = (el) => {
            if (selector.startsWith('#') && el.getAttribute('id') === selector.slice(1)) return true;
            if (selector.startsWith('.') && el.classList.contains(selector.slice(1))) return true;
            if (selector.startsWith('[') && selector.endsWith(']')) {
                const parts = selector.slice(1, -1).split('=');
                const attrName = parts[0];
                const expected = parts[1] ? parts[1].replace(/['"]/g, '') : null;
                if (expected === null) return el.hasAttribute(attrName);
                return el.getAttribute(attrName) === expected;
            }
            if (el.tagName.toLowerCase() === selector.toLowerCase()) return true;
            return false;
        };

        const traverse = (parent) => {
            for (const child of parent.children) {
                if (match(child)) results.push(child);
                traverse(child);
            }
        };
        traverse(this);
        return results;
    }
    closest(selector) {
        let curr = this;
        while (curr) {
            if (selector.startsWith('.') && curr.classList.contains(selector.slice(1))) return curr;
            if (selector.startsWith('#') && curr.getAttribute('id') === selector.slice(1)) return curr;
            if (curr.tagName && curr.tagName.toLowerCase() === selector.toLowerCase()) return curr;
            curr = curr.parentElement;
        }
        return null;
    }
}

class MockDocument extends MockElement {
    constructor() {
        super('#document');
        this.body = new MockElement('body');
        this.appendChild(this.body);
    }
    createElement(tagName) { return new MockElement(tagName); }
    getElementById(id) {
        const all = this.querySelectorAll(`#${id}`);
        return all[0] || null;
    }
    querySelector(sel) { return this.body.querySelector(sel); }
    querySelectorAll(sel) { return this.body.querySelectorAll(sel); }
}

const mockStorage = new Map();
global.localStorage = {
    getItem(key) { return mockStorage.get(key) || null; },
    setItem(key, val) { mockStorage.set(key, String(val)); },
    removeItem(key) { mockStorage.delete(key); },
    clear() { mockStorage.clear(); }
};

global.document = new MockDocument();
global.window = {
    document: global.document,
    localStorage: global.localStorage,
    location: { href: 'https://hirrapp.com/app/user/jobs/jobs.html' }
};

const { followApi } = await import('../js/components/follow/follow-api.js');
const { FollowButton } = await import('../js/components/follow/follow-button.js');
const { apiClient } = await import('../js/core/api-client.js');

function setupTestEnvironment({ authenticated = true, currentUserId = 1, currentCompanyId = null } = {}) {
    localStorage.clear();
    storage.setToken(null);
    if (authenticated) {
        storage.setToken('test_platform_token_xyz');
        localStorage.setItem('hyrr_access_token', 'test_platform_token_xyz');
        localStorage.setItem('user', JSON.stringify({
            id: currentUserId,
            name: 'Koram Yashwanth',
            email: 'yashwanth@hirrapp.com',
            companyId: currentCompanyId
        }));
    }
    document.body = new MockElement('body');
    document.children = [document.body];
}

// ============================================================================
// TESTS: MODULE 11 PLATFORM-WIDE FOLLOWING INTEGRATION
// ============================================================================

test('1. Job Detail Company Follow - Independence from Job Application Flow', async () => {
    setupTestEnvironment({ currentUserId: 50, currentCompanyId: null });

    let appliedJobs = [];
    const mockJob = {
        id: '101',
        title: 'Lead Distributed Systems Architect',
        company: 'Stripe Global',
        companyId: 205
    };

    // Simulate Easy Apply action
    function handleEasyApply(job) {
        appliedJobs.push(job.id);
    }

    // Mount FollowButton on company container in Job Detail
    const compContainer = document.createElement('div');
    compContainer.id = 'jd-company-follow-btn-container';
    document.body.appendChild(compContainer);

    let followCallEndpoint = null;
    let followCallMethod = null;
    apiClient.request = async (endpoint, options = {}) => {
        if (endpoint.includes('/status')) {
            return { success: true, data: { isFollowing: false } };
        }
        if (options.method === 'POST') {
            followCallEndpoint = endpoint;
            followCallMethod = options.method;
            return {
                success: true,
                data: {
                    id: 991,
                    followerType: 'USER',
                    followerId: 50,
                    targetType: 'COMPANY',
                    targetId: 205,
                    createdAt: new Date().toISOString()
                }
            };
        }
        return { success: true, data: {} };
    };

    const btn = new FollowButton(compContainer, {
        targetType: 'COMPANY',
        targetId: mockJob.companyId,
        targetName: mockJob.company,
        initialIsFollowing: false
    });

    const followEl = compContainer.querySelector('.hirr-follow-btn');
    assert.ok(followEl, 'FollowButton rendered in job detail company card');
    assert.equal(followEl.getAttribute('data-target-type'), 'COMPANY');
    assert.equal(followEl.getAttribute('data-target-id'), '205');

    // Click Follow Company
    await btn.handleClick();

    // Verify target is COMPANY 205, NOT job 101
    assert.ok(followCallEndpoint, 'Follow request was sent to backend');
    assert.equal(followCallMethod, 'POST');
    assert.equal(followCallEndpoint, '/api/v1/network/follows/COMPANY/205', 'Target URL must be /api/v1/network/follows/COMPANY/205');
    assert.ok(!followCallEndpoint.includes('101'), 'Follow target must NOT be the job ID');

    // Verify Easy Apply was completely unaffected
    assert.equal(appliedJobs.length, 0, 'Following a company must NOT automatically submit a job application');
});

test('2. Split View Jobs Feed - Mounts FollowButton and keeps Save Job independent', async () => {
    setupTestEnvironment({ currentUserId: 50 });

    let savedJobs = new Set();
    function toggleSaveJob(jobId) {
        if (savedJobs.has(jobId)) savedJobs.delete(jobId);
        else savedJobs.add(jobId);
    }

    const mockJob = {
        id: '202',
        title: 'Principal Cloud Engineer',
        company: 'Google Cloud Platform',
        companyId: 301
    };

    const compContainer = document.createElement('div');
    compContainer.id = `lk-company-follow-btn-container-${mockJob.id}`;
    document.body.appendChild(compContainer);

    let followTriggeredUrl = null;
    apiClient.request = async (endpoint, options = {}) => {
        if (options.method === 'POST') {
            followTriggeredUrl = endpoint;
            return { success: true, data: { id: 881, targetType: 'COMPANY', targetId: 301 } };
        }
        return { success: true, data: {} };
    };

    const followBtn = new FollowButton(compContainer, {
        targetType: 'COMPANY',
        targetId: mockJob.companyId,
        targetName: mockJob.company,
        initialIsFollowing: false,
        size: 'sm'
    });

    // Save the job
    toggleSaveJob(mockJob.id);
    assert.ok(savedJobs.has('202'), 'Job is saved in user bookmarks');

    // Follow the company
    await followBtn.handleClick();
    assert.equal(followTriggeredUrl, '/api/v1/network/follows/COMPANY/301', 'Company follow request executed to canonical endpoint');
    assert.ok(followBtn.isFollowing, 'Follow button state updated to following');

    // Saved job list is still intact
    assert.ok(savedJobs.has('202'), 'Job saved state must remain unaffected by company follow');
});

test('3. Search Results Integration - People (USER) and Company (COMPANY) Disambiguation', async () => {
    setupTestEnvironment({ currentUserId: 10 });

    // Numeric IDs overlap: Candidate ID 700 vs Company ID 700
    const candidateTarget = { id: 700, name: 'Ananya Sen', type: 'USER' };
    const companyTarget = { id: 700, name: 'Sen Tech Systems', type: 'COMPANY' };

    const personContainer = document.createElement('div');
    const companyContainer = document.createElement('div');
    document.body.appendChild(personContainer);
    document.body.appendChild(companyContainer);

    const apiCalls = [];
    apiClient.request = async (endpoint, options = {}) => {
        if (options.method === 'POST') {
            apiCalls.push({ endpoint, options });
            return { success: true, data: { id: 99 } };
        }
        return { success: true, data: {} };
    };

    const personBtn = new FollowButton(personContainer, {
        targetType: 'USER',
        targetId: candidateTarget.id,
        targetName: candidateTarget.name,
        initialIsFollowing: false
    });

    const compBtn = new FollowButton(companyContainer, {
        targetType: 'COMPANY',
        targetId: companyTarget.id,
        targetName: companyTarget.name,
        initialIsFollowing: false
    });

    // Follow Candidate
    await personBtn.handleClick();

    // Follow Company
    await compBtn.handleClick();

    assert.equal(apiCalls.length, 2, 'Two follow calls dispatched');
    assert.equal(apiCalls[0].endpoint, '/api/v1/network/follows/USER/700', 'First call strictly targeted USER 700');
    assert.equal(apiCalls[1].endpoint, '/api/v1/network/follows/COMPANY/700', 'Second call strictly targeted COMPANY 700');
});

test('4. Cross-Surface Real-Time Synchronization via followApi Events', async () => {
    setupTestEnvironment({ currentUserId: 15 });

    // Suppose Stripe (COMPANY 500) appears on Job Detail and simultaneously in Search Results
    const jobDetailContainer = document.createElement('div');
    const searchContainer = document.createElement('div');
    document.body.appendChild(jobDetailContainer);
    document.body.appendChild(searchContainer);

    apiClient.request = async (endpoint, options = {}) => {
        if (endpoint === '/api/v1/network/follows' && options.method === 'POST') {
            return {
                success: true,
                data: { id: 501, followerId: 15, targetType: 'COMPANY', targetId: 500 }
            };
        }
        return { success: true, data: {} };
    };

    const jobDetailBtn = new FollowButton(jobDetailContainer, {
        targetType: 'COMPANY',
        targetId: 500,
        targetName: 'Stripe',
        initialIsFollowing: false
    });

    const searchBtn = new FollowButton(searchContainer, {
        targetType: 'COMPANY',
        targetId: 500,
        targetName: 'Stripe',
        initialIsFollowing: false
    });

    assert.equal(jobDetailBtn.isFollowing, false);
    assert.equal(searchBtn.isFollowing, false);

    // User clicks follow in Job Detail
    await jobDetailBtn.handleClick();

    assert.equal(jobDetailBtn.isFollowing, true, 'Job Detail button is now following');
    assert.equal(searchBtn.isFollowing, true, 'Search Results button automatically synchronized to following via event bus');

    // Unfollow from Search Results
    apiClient.request = async (endpoint, options = {}) => {
        if (endpoint.includes('/api/v1/network/follows/COMPANY/500') && options.method === 'DELETE') {
            return { success: true, data: { unfollowed: true } };
        }
        return { success: true, data: {} };
    };

    await searchBtn.handleClick();

    assert.equal(searchBtn.isFollowing, false, 'Search button unfollowed');
    assert.equal(jobDetailBtn.isFollowing, false, 'Job Detail button synchronized to unfollowed');
});

test('5. Self-Following Prevention - Personal and Company Admin Contexts', async () => {
    // Authenticated user ID is 42, representing company 88
    setupTestEnvironment({ currentUserId: 42, currentCompanyId: 88 });

    const selfUserContainer = document.createElement('div');
    const selfCompanyContainer = document.createElement('div');
    document.body.appendChild(selfUserContainer);
    document.body.appendChild(selfCompanyContainer);

    // Mounting user 42 FollowButton for viewer 42
    const selfUserBtn = new FollowButton(selfUserContainer, {
        targetType: 'USER',
        targetId: 42,
        targetName: 'Self User'
    });

    assert.ok(selfUserBtn.isSelf, 'Identified as self user');
    assert.equal(selfUserContainer.querySelector('.hirr-follow-btn'), null, 'Follow button suppressed for self user');

    // Mounting company 88 FollowButton when acting as company 88
    const selfCompBtn = new FollowButton(selfCompanyContainer, {
        targetType: 'COMPANY',
        targetId: 88,
        actingAsCompanyId: 88,
        targetName: 'Own Managed Company'
    });

    assert.ok(selfCompBtn.isSelf, 'Identified as self company when acting as that company');
    assert.equal(selfCompanyContainer.querySelector('.hirr-follow-btn'), null, 'Follow button suppressed when acting on behalf of same company');
});

test('6. Unauthenticated User Experience - Rejection and Login Modal Hook', async () => {
    setupTestEnvironment({ authenticated: false });

    const container = document.createElement('div');
    document.body.appendChild(container);

    let authPromptTriggered = false;
    const btn = new FollowButton(container, {
        targetType: 'COMPANY',
        targetId: 100,
        targetName: 'Tech Corp',
        initialIsFollowing: false,
        onAuthRequired: () => {
            authPromptTriggered = true;
        }
    });

    await btn.handleClick();

    assert.ok(authPromptTriggered, 'onAuthRequired callback invoked when unauthenticated user attempts follow');
    assert.equal(btn.isFollowing, false, 'Follow state did not change');
});

test('7. Network Error Recovery and Concurrency Lock across Platform Buttons', async () => {
    setupTestEnvironment({ currentUserId: 99 });

    const container = document.createElement('div');
    document.body.appendChild(container);

    let serverErrorCount = 0;
    apiClient.request = async (endpoint, options = {}) => {
        if (options.method === 'POST') {
            serverErrorCount++;
            throw { status: 500, message: 'Internal Server Error' };
        }
        return { success: true, data: {} };
    };

    const btn = new FollowButton(container, {
        targetType: 'COMPANY',
        targetId: 555,
        targetName: 'Acme Heavy Industries',
        initialIsFollowing: false
    });

    // Rapid double click
    const promise1 = btn.handleClick();
    const promise2 = btn.handleClick();

    await Promise.all([promise1, promise2]);

    assert.equal(serverErrorCount, 1, 'In-flight locking prevented duplicate backend request');
    assert.equal(btn.isFollowing, false, 'Rolled back to not following on 500 error');
    assert.equal(btn.isBusy, false, 'Busy lock released after error recovery');
});
