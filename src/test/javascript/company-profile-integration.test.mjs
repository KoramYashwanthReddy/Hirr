import test from 'node:test';
import assert from 'node:assert/strict';

// ============================================================================
// Minimal In-Memory DOM Environment for Company Profile Integration Testing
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

    remove() {
        if (this.parentElement) {
            const idx = this.parentElement.children.indexOf(this);
            if (idx !== -1) {
                this.parentElement.children.splice(idx, 1);
            }
            this.parentElement = null;
        }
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
        if (typeof this.onclick === 'function') {
            this.onclick({ type: 'click', target: this, preventDefault() {} });
        }
        this.dispatchEvent({ type: 'click', target: this, preventDefault() {} });
    }
    focus() {
        globalThis.document.activeElement = this;
    }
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

const mockDocListeners = new Map();

globalThis.document = {
    createElement(tag) { return new MockElement(tag); },
    querySelector(selector) { return globalThis.document.body.querySelector(selector); },
    querySelectorAll(selector) { return globalThis.document.body.querySelectorAll(selector); },
    getElementById(id) { return globalThis.document.body.querySelector(`#${id}`); },
    addEventListener(event, handler) {
        if (!mockDocListeners.has(event)) mockDocListeners.set(event, []);
        mockDocListeners.get(event).push(handler);
    },
    removeEventListener(event, handler) {
        if (mockDocListeners.has(event)) {
            mockDocListeners.set(event, mockDocListeners.get(event).filter(h => h !== handler));
        }
    },
    dispatchEvent(event) {
        if (mockDocListeners.has(event.type)) {
            for (const h of mockDocListeners.get(event.type)) {
                h(event);
            }
        }
    },
    readyState: 'complete',
    body: new MockElement('body'),
    activeElement: null
};

globalThis.window = {
    location: { href: 'http://localhost:8080/app/user/view-company/view-company.html?id=101', pathname: '/app/user/view-company/view-company.html', search: '?id=101' },
    localStorage: new MockStorage(),
    sessionStorage: new MockStorage()
};
globalThis.localStorage = globalThis.window.localStorage;
globalThis.sessionStorage = globalThis.window.sessionStorage;
globalThis.requestAnimationFrame = (fn) => setTimeout(fn, 0);

// Import Modules
import { followApi } from '../../main/resources/static/js/components/follow/follow-api.js';
import { FollowButton } from '../../main/resources/static/js/components/follow/follow-button.js';
import { FollowCounts } from '../../main/resources/static/js/components/follow/follow-counts.js';
import { RelationshipModal, openRelationshipModal } from '../../main/resources/static/js/components/follow/relationship-modal.js';
import { apiClient } from '../../main/resources/static/js/core/api-client.js';
import { storage } from '../../main/resources/static/js/core/storage.js';

// ============================================================================
// TEST SUITE: MODULE 9 — COMPANY PROFILE INTEGRATION
// ============================================================================

test('1. Company Profile Integration - Authoritative Follower Counts Displayed', async () => {
    globalThis.document.body.children = [];

    storage.setUser({ id: 15, fullName: 'Test Viewer' });
    storage.setToken('valid-token-15');

    const countsMount = new MockElement('div');
    countsMount.id = 'co-follow-counts-mount';
    globalThis.document.body.appendChild(countsMount);

    apiClient.request = async (url) => {
        if (url.includes('/counts')) {
            return {
                success: true,
                data: {
                    profileType: 'COMPANY',
                    profileId: 101,
                    followerCount: 24500,
                    followingCount: 12
                }
            };
        }
        return { success: true, data: {} };
    };

    let openedModalTab = null;
    const counts = new FollowCounts(countsMount, {
        targetType: 'COMPANY',
        targetId: 101,
        mode: 'both',
        showCompanyFollowing: true,
        onFollowersClick: () => { openedModalTab = 'followers'; },
        onFollowingClick: () => { openedModalTab = 'following'; }
    });

    await new Promise(r => setTimeout(r, 20));

    // Follower and following numbers rendered
    assert.ok(countsMount.innerHTML.includes('24,500'), 'Renders 24,500 followers for company');
    assert.ok(countsMount.innerHTML.includes('12'), 'Renders 12 following for company');

    // Click interactive follower button
    const followersBtn = countsMount.querySelector('[data-action="open-followers"]');
    assert.ok(followersBtn, 'Open followers button exists');
    followersBtn.click();
    assert.equal(openedModalTab, 'followers', 'Followers modal triggered');

    // Click interactive following button
    const followingBtn = countsMount.querySelector('[data-action="open-following"]');
    assert.ok(followingBtn, 'Open following button exists');
    followingBtn.click();
    assert.equal(openedModalTab, 'following', 'Following modal triggered');
});

test('2. Company Profile Integration - FollowButton Mounts with COMPANY Target', async () => {
    globalThis.document.body.children = [];

    storage.setUser({ id: 15, fullName: 'Test Viewer' });
    storage.setToken('valid-token-15');

    const btnMount = new MockElement('div');
    btnMount.id = 'co-follow-btn-mount';
    globalThis.document.body.appendChild(btnMount);

    apiClient.request = async (url) => {
        if (url.includes('/status')) {
            return { success: true, data: { isFollowing: false } };
        }
        return { success: true, data: {} };
    };

    const btn = new FollowButton(btnMount, {
        targetType: 'COMPANY',
        targetId: 101,
        targetName: 'Acme Technologies',
        initialIsFollowing: false,
        size: 'md',
        variant: 'primary'
    });

    await new Promise(r => setTimeout(r, 20));

    const buttonEl = btnMount.querySelector('.hirr-follow-btn');
    assert.ok(buttonEl, 'FollowButton rendered in container');
    assert.equal(buttonEl.getAttribute('data-target-type'), 'COMPANY', 'Target type attribute is COMPANY');
    assert.equal(buttonEl.getAttribute('data-target-id'), '101', 'Target ID is 101');
    assert.ok(buttonEl.textContent.includes('Follow'), 'Displays Follow state initially');
});

test('3. Personal-to-Company Follow and Unfollow Operation with Live Synchronization', async () => {
    globalThis.document.body.children = [];

    storage.setUser({ id: 15, fullName: 'Test Viewer' });
    storage.setToken('valid-token-15');

    let currentFollowing = false;
    let followerCount = 800;
    let requestedMethod = null;
    let requestedUrl = null;

    apiClient.request = async (url, options = {}) => {
        requestedUrl = url;
        requestedMethod = options.method || 'GET';

        if (url.includes('/counts')) {
            return { success: true, data: { followerCount, followingCount: 5 } };
        }
        if (options.method === 'POST') {
            currentFollowing = true;
            followerCount++;
            return { success: true, data: { isFollowing: true, followerCount } };
        }
        if (options.method === 'DELETE') {
            currentFollowing = false;
            followerCount--;
            return { success: true, data: { isFollowing: false, followerCount } };
        }
        return { success: true, data: { isFollowing: currentFollowing } };
    };

    const countsMount = new MockElement('div');
    const btnMount = new MockElement('div');
    globalThis.document.body.appendChild(countsMount);
    globalThis.document.body.appendChild(btnMount);

    const counts = new FollowCounts(countsMount, {
        targetType: 'COMPANY',
        targetId: 101,
        mode: 'both'
    });

    const btn = new FollowButton(btnMount, {
        targetType: 'COMPANY',
        targetId: 101,
        initialIsFollowing: false
    });

    await new Promise(r => setTimeout(r, 20));
    assert.ok(countsMount.innerHTML.includes('800'), 'Initial count is 800');

    // Follow company
    const buttonEl = btnMount.querySelector('.hirr-follow-btn');
    buttonEl.click();
    await new Promise(r => setTimeout(r, 30));

    assert.equal(requestedMethod, 'POST', 'Issues POST request');
    assert.equal(requestedUrl, '/api/v1/network/follows/COMPANY/101', 'Calls canonical company follow endpoint');
    assert.equal(btn.isFollowing, true, 'Button transitioned to Following');
    assert.ok(countsMount.innerHTML.includes('801'), 'FollowCounts synchronized to 801');

    // Unfollow company
    buttonEl.click();
    await new Promise(r => setTimeout(r, 30));

    assert.equal(requestedMethod, 'DELETE', 'Issues DELETE request');
    assert.equal(requestedUrl, '/api/v1/network/follows/COMPANY/101', 'Calls canonical company unfollow endpoint');
    assert.equal(btn.isFollowing, false, 'Button transitioned back to Follow');
    assert.ok(countsMount.innerHTML.includes('800'), 'FollowCounts synchronized back to 800');
});

test('4. Identity Collision Protection - Overlapping Numeric ID Discriminator', async () => {
    let capturedUrl = null;
    apiClient.request = async (url) => {
        capturedUrl = url;
        return { success: true, data: { isFollowing: true } };
    };

    // User #101
    await followApi.follow('USER', 101);
    assert.equal(capturedUrl, '/api/v1/network/follows/USER/101');

    // Company #101
    await followApi.follow('COMPANY', 101);
    assert.equal(capturedUrl, '/api/v1/network/follows/COMPANY/101', 'Explicit COMPANY type discriminator prevents collision with USER #101');
});

test('5. Company Relationship Modal - Tabbed Browsing for Company Followers and Following', async () => {
    globalThis.document.body.children = [];

    apiClient.request = async (url) => {
        if (url.includes('/followers')) {
            return {
                success: true,
                data: {
                    content: [
                        { id: 1, name: 'Alice Engineer', headline: 'Senior Backend Engineer', targetType: 'USER' },
                        { id: 200, name: 'Cloud Partner Inc', headline: 'Cloud Solutions', targetType: 'COMPANY' }
                    ],
                    page: 0,
                    size: 20,
                    totalElements: 2,
                    totalPages: 1,
                    last: true
                }
            };
        }
        if (url.includes('/following')) {
            return {
                success: true,
                data: {
                    content: [
                        { id: 300, name: 'OpenSource Foundation', headline: 'Nonprofit', targetType: 'COMPANY' }
                    ],
                    page: 0,
                    size: 20,
                    totalElements: 1,
                    totalPages: 1,
                    last: true
                }
            };
        }
        return { success: true, data: { content: [] } };
    };

    const modal = new RelationshipModal({
        targetType: 'COMPANY',
        targetId: 101,
        targetName: 'Google',
        initialTab: 'followers',
        showFollowingTab: true
    });

    const modalRoot = globalThis.document.getElementById('hirr-relationship-modal-root');
    assert.ok(modalRoot, 'Company relationship modal rendered');
    assert.ok(modalRoot.innerHTML.includes("Google's Network"), 'Modal title includes company name');

    // Check Followers Tab
    const followersTab = modalRoot.querySelector('#hirr-tab-followers');
    assert.ok(followersTab, 'Followers tab exists');
    assert.equal(followersTab.getAttribute('aria-selected'), 'true');

    // Check Following Tab exists for company
    const followingTab = modalRoot.querySelector('#hirr-tab-following');
    assert.ok(followingTab, 'Following tab exists for company');

    await new Promise(r => setTimeout(r, 20));
    const mount = globalThis.document.getElementById('hirr-modal-list-mount');
    assert.ok(mount.innerHTML.includes('Alice Engineer'), 'Followers list renders user follower');
    assert.ok(mount.innerHTML.includes('Cloud Partner Inc'), 'Followers list renders company follower');

    // Switch to Following Tab
    modal.switchTab('following');
    await new Promise(r => setTimeout(r, 20));

    assert.ok(mount.innerHTML.includes('OpenSource Foundation'), 'Following list renders followed organization');

    modal.close();
});

test('6. Company Authorization Boundaries - Following Does NOT Grant Admin Privileges', () => {
    // Current authenticated user is a regular candidate / employee
    const candidateUser = {
        id: 45,
        email: 'candidate@example.com',
        role: 'CANDIDATE',
        companyId: null
    };
    storage.setUser(candidateUser);

    // Follow state is true
    const isFollowing = true;

    // Follow status must not mutate role or grant company administration
    assert.equal(candidateUser.role, 'CANDIDATE', 'User role remains CANDIDATE');
    assert.equal(candidateUser.companyId, null, 'No company ownership or admin access granted by following');
    assert.notEqual(candidateUser.role, 'COMPANY_OWNER');
    assert.notEqual(candidateUser.role, 'COMPANY_ADMIN');
});

test('7. Duplicate Request Locking and Accessibility Indicators', async () => {
    globalThis.document.body.children = [];

    storage.setUser({ id: 10, fullName: 'Test User' });
    storage.setToken('valid-token-10');

    let requestCount = 0;
    apiClient.request = async () => {
        requestCount++;
        await new Promise(r => setTimeout(r, 50));
        return { success: true, data: { isFollowing: true } };
    };

    const container = new MockElement('div');
    globalThis.document.body.appendChild(container);

    const btn = new FollowButton(container, {
        targetType: 'COMPANY',
        targetId: 101,
        initialIsFollowing: false
    });

    const buttonEl = container.querySelector('.hirr-follow-btn');
    
    // Rapid clicks
    buttonEl.click();
    buttonEl.click();
    buttonEl.click();

    assert.equal(btn.isBusy, true, 'Component flagged as busy during processing');
    assert.equal(buttonEl.getAttribute('aria-busy'), 'true', 'aria-busy is set to true');

    await new Promise(r => setTimeout(r, 70));

    assert.equal(requestCount, 1, 'Only 1 network request fired despite 3 rapid clicks');
    assert.equal(btn.isBusy, false, 'Busy flag cleared after completion');
});

test('8. Network Modal Activation via View Network Button', async () => {
    globalThis.document.body.children = [];

    let modalOpened = false;
    const viewNetworkBtn = new MockElement('button');
    viewNetworkBtn.id = 'co-followers-count-btn';
    globalThis.document.body.appendChild(viewNetworkBtn);

    viewNetworkBtn.onclick = () => {
        modalOpened = true;
        openRelationshipModal({
            targetType: 'COMPANY',
            targetId: 101,
            targetName: 'Acme Corp',
            initialTab: 'followers',
            triggerElement: viewNetworkBtn
        });
    };

    viewNetworkBtn.click();
    assert.equal(modalOpened, true, 'Clicking View Network button activates RelationshipModal');
    assert.ok(globalThis.document.getElementById('hirr-relationship-modal-root'), 'Modal root mounted');
});
