import test from 'node:test';
import assert from 'node:assert/strict';

// ============================================================================
// Minimal In-Memory DOM Environment for Component Testing in Node.js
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
        if (!html) return;
        this._parseSimpleHtml(html);
    }

    get outerHTML() {
        const attrs = Array.from(this.attributes.entries()).map(([k, v]) => ` ${k}="${v}"`).join('');
        const content = this.children.length > 0 ? this.children.map(c => c.outerHTML).join('') : this._innerHTML;
        return `<${this.tagName.toLowerCase()}${attrs}>${content}</${this.tagName.toLowerCase()}>`;
    }

    get textContent() {
        if (this.children.length > 0) {
            return this.children.map(c => c.textContent).join('');
        }
        return this._textContent || this._innerHTML.replace(/<[^>]*>/g, '');
    }
    set textContent(txt) {
        this._textContent = txt;
        this._innerHTML = txt;
        this.children = [];
    }

    _parseSimpleHtml(html) {
        const tagRegex = /<([a-z0-9-]+)([^>]*)>(.*?)<\/\1>|<([a-z0-9-]+)([^>]*)\/>/gis;
        let match;
        while ((match = tagRegex.exec(html)) !== null) {
            const tag = match[1] || match[4];
            const rawAttrs = match[2] || match[5] || '';
            const inner = match[3] || '';
            const child = new MockElement(tag);

            const attrRegex = /([a-z0-9-]+)(?:=["']([^"']*)["'])?/gi;
            let attrMatch;
            while ((attrMatch = attrRegex.exec(rawAttrs)) !== null) {
                const attrName = attrMatch[1];
                const attrVal = attrMatch[2] !== undefined ? attrMatch[2] : '';
                child.setAttribute(attrName, attrVal);
                if (attrName === 'class') child.className = attrVal;
                if (attrName === 'id') child.id = attrVal;
            }
            child.parentElement = this;
            if (inner) child.innerHTML = inner;
            this.children.push(child);
        }
    }

    setAttribute(name, value) {
        this.attributes.set(name, String(value));
        if (name === 'class') {
            this.classList.classes.clear();
            String(value).split(/\s+/).filter(Boolean).forEach(c => this.classList.classes.add(c));
        }
        if (name === 'id') this.id = value;
    }
    getAttribute(name) {
        return this.attributes.get(name) || null;
    }
    hasAttribute(name) {
        return this.attributes.has(name);
    }
    removeAttribute(name) {
        this.attributes.delete(name);
    }

    appendChild(child) {
        child.parentElement = this;
        this.children.push(child);
        return child;
    }

    querySelector(selector) {
        return this.querySelectorAll(selector)[0] || null;
    }

    querySelectorAll(selector) {
        const results = [];
        const isClass = selector.startsWith('.');
        const isId = selector.startsWith('#');
        const isAttr = selector.startsWith('[') && selector.endsWith(']');
        const isTag = !isClass && !isId && !isAttr;

        const target = selector.replace(/^[.#]|\[|\]/g, '');

        const walk = (el) => {
            for (const c of el.children) {
                let match = false;
                if (isClass && c.classList.contains(target)) match = true;
                if (isId && c.id === target) match = true;
                if (isTag && c.tagName.toLowerCase() === target.toLowerCase()) match = true;
                if (isAttr) {
                    const [k, v] = target.split('=');
                    const cleanK = k ? k.trim() : '';
                    const cleanV = v ? v.replace(/["']/g, '').trim() : null;
                    if (c.hasAttribute(cleanK)) {
                        if (cleanV === null || c.getAttribute(cleanK) === cleanV) match = true;
                    }
                }
                if (match) results.push(c);
                walk(c);
            }
        };
        walk(this);
        return results;
    }

    closest(selector) {
        let cur = this;
        const target = selector.replace(/^[.#]/, '');
        while (cur) {
            if (selector.startsWith('.') && cur.classList && cur.classList.contains(target)) return cur;
            if (selector.startsWith('#') && cur.id === target) return cur;
            if (cur.tagName && cur.tagName.toLowerCase() === selector.toLowerCase()) return cur;
            cur = cur.parentElement;
        }
        return null;
    }

    addEventListener(event, handler) {
        if (!this.listeners.has(event)) this.listeners.set(event, []);
        this.listeners.get(event).push(handler);
    }
    removeEventListener(event, handler) {
        if (this.listeners.has(event)) {
            const list = this.listeners.get(event).filter(h => h !== handler);
            this.listeners.set(event, list);
        }
    }
    dispatchEvent(event) {
        // Event bubbling to ancestors
        let cur = this;
        while (cur) {
            if (cur.listeners.has(event.type)) {
                for (const h of cur.listeners.get(event.type)) {
                    h(event);
                }
            }
            cur = cur.parentElement;
        }
    }
    click() {
        this.dispatchEvent({ type: 'click', target: this, preventDefault() {} });
    }
    focus() {}
}

class MockStorage {
    constructor() {
        this.store = new Map();
    }
    getItem(key) { return this.store.get(key) || null; }
    setItem(key, val) { this.store.set(key, String(val)); }
    removeItem(key) { this.store.delete(key); }
    clear() { this.store.clear(); }
}

// Setup Global Browser environment mocks
globalThis.document = {
    createElement(tag) { return new MockElement(tag); },
    querySelector(selector) { return globalThis.document.body.querySelector(selector); },
    querySelectorAll(selector) { return globalThis.document.body.querySelectorAll(selector); },
    getElementById(id) { return globalThis.document.body.querySelector(`#${id}`); },
    addEventListener(event, handler) {},
    removeEventListener(event, handler) {},
    readyState: 'complete',
    body: new MockElement('body')
};

globalThis.window = {
    location: { href: 'http://localhost:8080/app/user/network/network.html', pathname: '/app/user/network/network.html', search: '' },
    localStorage: new MockStorage(),
    sessionStorage: new MockStorage()
};
globalThis.localStorage = globalThis.window.localStorage;
globalThis.sessionStorage = globalThis.window.sessionStorage;

// Import target modules
import { followApi } from '../../main/resources/static/js/components/follow/follow-api.js';
import { FollowButton } from '../../main/resources/static/js/components/follow/follow-button.js';
import { FollowCounts } from '../../main/resources/static/js/components/follow/follow-counts.js';
import { ProfileCard } from '../../main/resources/static/js/components/follow/profile-card.js';
import { FollowList } from '../../main/resources/static/js/components/follow/follow-list.js';
import { apiClient } from '../../main/resources/static/js/core/api-client.js';
import { storage } from '../../main/resources/static/js/core/storage.js';

// ============================================================================
// TEST SUITE: HIRRAPP FOLLOWING SYSTEM FRONTEND COMPONENTS (MODULE 7)
// ============================================================================

test('1. followApi - Endpoint Routing, HTTP Methods, and Input Validation', async (t) => {
    let lastRequest = null;
    apiClient.request = async (url, options = {}) => {
        lastRequest = { url, options };
        return { success: true, data: { isFollowing: true, followerCount: 42, followingCount: 15 } };
    };

    // Follow User
    await followApi.follow('USER', 10);
    assert.equal(lastRequest.url, '/api/v1/network/follows/USER/10');
    assert.equal(lastRequest.options.method, 'POST');

    // Follow Company
    await followApi.follow('COMPANY', 25);
    assert.equal(lastRequest.url, '/api/v1/network/follows/COMPANY/25');
    assert.equal(lastRequest.options.method, 'POST');

    // Follow as Company representative
    await followApi.follow('USER', 10, 50);
    assert.equal(lastRequest.url, '/api/v1/network/follows/USER/10?actingAsCompanyId=50');

    // Unfollow User
    await followApi.unfollow('USER', 10);
    assert.equal(lastRequest.url, '/api/v1/network/follows/USER/10');
    assert.equal(lastRequest.options.method, 'DELETE');

    // Get Status
    await followApi.getStatus('USER', 10);
    assert.equal(lastRequest.url, '/api/v1/network/follows/status/USER/10');
    assert.equal(lastRequest.options.method, 'GET');

    // Get Counts
    await followApi.getCounts('USER', 10);
    assert.equal(lastRequest.url, '/api/v1/network/profiles/USER/10/counts');

    // Get Followers paginated
    await followApi.getFollowers('USER', 10, { page: 2, size: 15, query: 'john' });
    assert.equal(lastRequest.url, '/api/v1/network/profiles/USER/10/followers?page=2&size=15&query=john');

    // Get Following paginated with filter
    await followApi.getFollowing('USER', 10, { page: 1, size: 20, filterType: 'COMPANY' });
    assert.equal(lastRequest.url, '/api/v1/network/profiles/USER/10/following?page=1&size=20&filterType=COMPANY');

    // Reject non-positive IDs
    await assert.rejects(async () => {
        await followApi.follow('USER', 0);
    }, /Invalid targetId/);

    await assert.rejects(async () => {
        await followApi.follow('USER', -5);
    }, /Invalid targetId/);
});

test('2. followApi - Self-Follow and Identity Collision Protection', () => {
    storage.setUser({ id: 100, name: 'Alice', email: 'alice@hirrapp.com' });

    // User attempting to follow themselves
    assert.equal(followApi.isSelf('USER', 100), true, 'Personal user cannot follow their own user ID');
    assert.equal(followApi.isSelf('USER', 200), false, 'Personal user can follow another user');

    // Identity type distinction: User ID 100 vs Company ID 100
    assert.equal(followApi.isSelf('COMPANY', 100), false, 'Company with same numeric ID 100 is not self when acting as personal user');

    // Company representative self-follow
    assert.equal(followApi.isSelf('COMPANY', 500, 500), true, 'Company representative cannot follow the same company');
    assert.equal(followApi.isSelf('COMPANY', 600, 500), false, 'Company representative can follow a different company');
});

test('3. followApi - Event Emitter Synchronization', async () => {
    let capturedEvent = null;
    const unsubscribe = followApi.on('follow-changed', (ev) => {
        capturedEvent = ev;
    });

    apiClient.request = async () => ({
        success: true,
        data: { followerCount: 99, followingCount: 30 }
    });

    await followApi.follow('USER', 88);
    assert.ok(capturedEvent);
    assert.equal(capturedEvent.targetType, 'USER');
    assert.equal(capturedEvent.targetId, 88);
    assert.equal(capturedEvent.isFollowing, true);
    assert.equal(capturedEvent.followerCount, 99);

    unsubscribe();
});

test('4. FollowButton - Initial State and Rendering', () => {
    const container = new MockElement('div');
    
    // Not following
    const btn1 = new FollowButton(container, {
        targetType: 'USER',
        targetId: 10,
        initialIsFollowing: false
    });
    const renderedBtn1 = container.querySelector('.hirr-follow-btn');
    assert.ok(renderedBtn1);
    assert.ok(renderedBtn1.classList.contains('hirr-follow-btn--follow'));
    assert.equal(renderedBtn1.getAttribute('aria-pressed'), 'false');
    assert.ok(renderedBtn1.innerHTML.includes('Follow'));

    // Already following
    const container2 = new MockElement('div');
    const btn2 = new FollowButton(container2, {
        targetType: 'USER',
        targetId: 10,
        initialIsFollowing: true
    });
    const renderedBtn2 = container2.querySelector('.hirr-follow-btn');
    assert.ok(renderedBtn2.classList.contains('hirr-follow-btn--following'));
    assert.equal(renderedBtn2.getAttribute('aria-pressed'), 'true');
    assert.ok(renderedBtn2.innerHTML.includes('Following'));
    assert.ok(renderedBtn2.innerHTML.includes('Unfollow'));
});

test('5. FollowButton - Self-Follow Prevention & Authentication Checks', async () => {
    storage.setUser({ id: 50, name: 'Alice' });
    const container = new MockElement('div');

    // Self-follow
    const btnSelf = new FollowButton(container, {
        targetType: 'USER',
        targetId: 50,
        showSelfBadge: true
    });
    assert.equal(container.querySelector('.hirr-follow-btn'), null, 'No action follow button rendered for self');
    assert.ok(container.querySelector('.hirr-self-badge'), 'Self badge rendered instead');

    // Clear all tokens
    storage.clearAuth();

    let authPromptCalled = false;
    const container2 = new MockElement('div');
    const btnUnauth = new FollowButton(container2, {
        targetType: 'USER',
        targetId: 99,
        initialIsFollowing: false,
        onAuthRequired: () => { authPromptCalled = true; }
    });

    let backendCalled = false;
    apiClient.request = async () => { backendCalled = true; };

    const buttonEl = container2.querySelector('.hirr-follow-btn');
    buttonEl.click();

    assert.equal(backendCalled, false, 'Backend mutation should NOT be called for unauthenticated user');
    assert.equal(authPromptCalled, true, 'onAuthRequired callback invoked');
});

test('6. FollowButton - State Toggle, Duplicate Request Locking, and Failure Recovery', async () => {
    storage.setToken('valid-test-token');
    storage.setUser({ id: 1 });

    const container = new MockElement('div');
    let followCalls = 0;

    apiClient.request = async (url, options) => {
        followCalls++;
        return { success: true, data: { isFollowing: true, followerCount: 15, followingCount: 5 } };
    };

    const btn = new FollowButton(container, {
        targetType: 'USER',
        targetId: 20,
        initialIsFollowing: false
    });

    const buttonEl = container.querySelector('.hirr-follow-btn');
    
    // First click -> follow
    buttonEl.click();
    // Immediate duplicate click while busy -> should be ignored
    buttonEl.click();

    await new Promise(r => setTimeout(r, 20));

    assert.equal(followCalls, 1, 'Duplicate click was locked out');
    assert.equal(btn.isFollowing, true);
    assert.ok(buttonEl.classList.contains('hirr-follow-btn--following'));

    // Test Failure Rollback
    apiClient.request = async () => {
        throw { status: 403, message: 'Private profile' };
    };

    // Click to unfollow, which will fail
    buttonEl.click();
    await new Promise(r => setTimeout(r, 20));

    assert.equal(btn.isFollowing, true, 'State rolled back to true after failed unfollow');
    assert.ok(buttonEl.classList.contains('hirr-follow-btn--following'));
});

test('7. FollowCounts - Authoritative Values & Skeleton Loading', async () => {
    const container = new MockElement('div');

    apiClient.request = async () => ({
        success: true,
        data: { followerCount: 125, followingCount: 40 }
    });

    const counts = new FollowCounts(container, {
        targetType: 'USER',
        targetId: 30,
        mode: 'both'
    });

    // Check loading skeleton initially
    assert.ok(container.innerHTML.includes('hirr-count-skeleton'), 'Displays skeleton before data loads');

    await new Promise(r => setTimeout(r, 20));

    assert.equal(counts.followerCount, 125);
    assert.equal(counts.followingCount, 40);
    assert.ok(container.innerHTML.includes('125'));
    assert.ok(container.innerHTML.includes('40'));
    assert.ok(!container.innerHTML.includes('hirr-count-skeleton'), 'Skeleton removed once data loaded');
});

test('8. FollowCounts - Real-Time Synchronization with FollowButton', async () => {
    const container = new MockElement('div');
    const counts = new FollowCounts(container, {
        targetType: 'USER',
        targetId: 40,
        initialCounts: { followerCount: 10, followingCount: 5 }
    });

    assert.equal(counts.followerCount, 10);

    // Emit follow event for this target
    followApi.emit('follow-changed', {
        targetType: 'USER',
        targetId: 40,
        isFollowing: true,
        followerCount: 11
    });

    assert.equal(counts.followerCount, 11, 'Counts updated in real time via event sync');
    assert.ok(container.innerHTML.includes('11'));
});

test('9. ProfileCard - Personal & Company Profiles & XSS Protection', () => {
    const containerUser = new MockElement('div');
    const userCard = new ProfileCard(containerUser, {
        id: 15,
        name: 'Bob <script>alert(1)</script>',
        headline: 'Staff Engineer & Architect',
        location: 'Seattle, WA',
        targetType: 'USER',
        isFollowing: false
    });

    const userHtml = containerUser.innerHTML;
    assert.ok(!userHtml.includes('<script>'), 'XSS script tags escaped');
    assert.ok(userHtml.includes('&lt;script&gt;alert(1)&lt;/script&gt;'));
    assert.ok(userHtml.includes('/app/user/view-profile/view-profile.html?id=15'));
    assert.ok(userHtml.includes('hirr-profile-card--user'));
    assert.ok(containerUser.querySelector('.hirr-follow-btn'), 'Integrated follow button rendered');

    // Company Card
    const containerCo = new MockElement('div');
    const coCard = new ProfileCard(containerCo, {
        id: 77,
        name: 'Stripe, Inc.',
        headline: 'Financial Infrastructure',
        location: 'San Francisco, CA',
        targetType: 'COMPANY',
        isFollowing: true
    });

    const coHtml = containerCo.innerHTML;
    assert.ok(coHtml.includes('/app/user/view-company/view-company.html?id=77'));
    assert.ok(coHtml.includes('hirr-profile-card--company'));
    assert.ok(coHtml.includes('Company'));
});

test('10. FollowList - Pagination, Search, Deduplication, and Authorization Error States', async () => {
    const container = new MockElement('div');

    apiClient.request = async (url) => {
        return {
            success: true,
            data: {
                content: [
                    { id: 1, name: 'Alice', headline: 'Engineer', targetType: 'USER', isFollowing: false },
                    { id: 2, name: 'Bob', headline: 'Designer', targetType: 'USER', isFollowing: true }
                ],
                page: 0,
                size: 20,
                totalElements: 2,
                totalPages: 1,
                last: true
            }
        };
    };

    const list = new FollowList(container, {
        type: 'followers',
        targetType: 'USER',
        targetId: 5,
        pageSize: 20,
        enableSearch: true
    });

    await new Promise(r => setTimeout(r, 20));

    assert.equal(list.items.length, 2);
    assert.equal(list.seenIds.size, 2);
    assert.ok(container.innerHTML.includes('Alice'));
    assert.ok(container.innerHTML.includes('Bob'));

    // Private Profile Authorization Error Handling (403)
    const containerPrivate = new MockElement('div');
    apiClient.request = async () => {
        throw { status: 403, message: 'Forbidden' };
    };

    const privateList = new FollowList(containerPrivate, {
        type: 'followers',
        targetType: 'USER',
        targetId: 99
    });

    await new Promise(r => setTimeout(r, 20));

    assert.ok(containerPrivate.innerHTML.includes('Private Profile'), 'Private profile header rendered');
    assert.ok(containerPrivate.innerHTML.includes('visibility to private'), 'Accurate private profile explanation provided');
});

test('11. Accessibility & Keyboard Operability - aria-busy, aria-pressed, and semantic markup', () => {
    const container = new MockElement('div');
    const btn = new FollowButton(container, {
        targetType: 'USER',
        targetId: 44,
        targetName: 'Carol Danvers',
        initialIsFollowing: false
    });

    const buttonEl = container.querySelector('.hirr-follow-btn');
    assert.equal(buttonEl.tagName, 'BUTTON', 'Uses semantic HTML <button>');
    assert.equal(buttonEl.getAttribute('type'), 'button', 'Explicit button type prevents accidental form submission');
    assert.equal(buttonEl.getAttribute('aria-pressed'), 'false');
    assert.equal(buttonEl.getAttribute('aria-busy'), 'false');
    assert.equal(buttonEl.getAttribute('aria-label'), 'Follow Carol Danvers');

    // Simulate busy loading state
    btn.isBusy = true;
    btn.updateButtonContent();
    assert.equal(buttonEl.getAttribute('aria-busy'), 'true');
    assert.equal(buttonEl.disabled, true);
    assert.ok(buttonEl.innerHTML.includes('hirr-follow-spinner'));
});

test('12. Session Expiration - 401 handling during follow operation', async () => {
    storage.setToken('expired-token');
    storage.setUser({ id: 1 });

    const container = new MockElement('div');
    let sessionCleared = false;

    apiClient.request = async () => {
        storage.clearAuth();
        sessionCleared = true;
        throw { status: 401, message: 'Session expired. Please log in again.' };
    };

    const btn = new FollowButton(container, {
        targetType: 'USER',
        targetId: 70,
        initialIsFollowing: false
    });

    const buttonEl = container.querySelector('.hirr-follow-btn');
    buttonEl.click();
    await new Promise(r => setTimeout(r, 20));

    assert.equal(sessionCleared, true, 'Auth session cleared upon 401 error');
    assert.equal(btn.isFollowing, false, 'State reverted upon 401 failure');
});

test('13. Query Parameter Safety - Clamps search query to 100 characters', async () => {
    let capturedUrl = '';
    apiClient.request = async (url) => {
        capturedUrl = url;
        return { success: true, data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true } };
    };

    const longQuery = 'A'.repeat(150);
    await followApi.getFollowers('USER', 10, { query: longQuery });

    assert.ok(capturedUrl.includes('query=' + 'A'.repeat(100)));
    assert.ok(!capturedUrl.includes('A'.repeat(101)), 'Query string clamped to <= 100 characters');
});

test('14. Custom Empty States - FollowList custom title and description', async () => {
    const container = new MockElement('div');
    apiClient.request = async () => ({
        success: true,
        data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true }
    });

    const list = new FollowList(container, {
        type: 'followers',
        targetType: 'USER',
        targetId: 88,
        emptyTitle: 'No connections yet',
        emptyMessage: 'Invite colleagues to expand your network reach.'
    });

    await new Promise(r => setTimeout(r, 20));

    assert.ok(container.innerHTML.includes('No connections yet'));
    assert.ok(container.innerHTML.includes('Invite colleagues to expand your network reach.'));
});

test('15. Company Profile Card - Company badge, custom logo, and follow status', () => {
    const container = new MockElement('div');
    const card = new ProfileCard(container, {
        id: 999,
        name: 'Acme Corporation',
        headline: 'Global Cloud Solutions & AI',
        location: 'New York, NY',
        avatarUrl: 'https://images.example.com/logo.png',
        targetType: 'COMPANY',
        isFollowing: true
    });

    const html = container.innerHTML;
    assert.ok(html.includes('Acme Corporation'));
    assert.ok(html.includes('Global Cloud Solutions &amp; AI'), 'Headline HTML escaped ampersand correctly');
    assert.ok(html.includes('New York, NY'));
    assert.ok(html.includes('Company'));
    assert.ok(html.includes('hirr-profile-card--company'), 'Company card styling class applied');
    assert.ok(html.includes('/app/user/view-company/view-company.html?id=999'), 'Links to company profile page');
});

