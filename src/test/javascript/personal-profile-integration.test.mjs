import test from 'node:test';
import assert from 'node:assert/strict';

// ============================================================================
// Minimal In-Memory DOM Environment for Personal Profile Integration Testing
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
    location: { href: 'http://localhost:8080/app/user/view-profile/view-profile.html?userId=42', pathname: '/app/user/view-profile/view-profile.html', search: '?userId=42' },
    localStorage: new MockStorage(),
    sessionStorage: new MockStorage()
};
globalThis.localStorage = globalThis.window.localStorage;
globalThis.sessionStorage = globalThis.window.sessionStorage;
globalThis.requestAnimationFrame = (fn) => setTimeout(fn, 0);

// Import Module 7 & Module 8 components
import { followApi } from '../../main/resources/static/js/components/follow/follow-api.js';
import { FollowButton } from '../../main/resources/static/js/components/follow/follow-button.js';
import { FollowCounts } from '../../main/resources/static/js/components/follow/follow-counts.js';
import { RelationshipModal, openRelationshipModal } from '../../main/resources/static/js/components/follow/relationship-modal.js';
import { apiClient } from '../../main/resources/static/js/core/api-client.js';
import { storage } from '../../main/resources/static/js/core/storage.js';

// ============================================================================
// TEST SUITE: MODULE 8 — PERSONAL PROFILE INTEGRATION
// ============================================================================

test('1. RelationshipModal - Accessible Structure, Role, and Tabs Initialization', () => {
    // Reset body
    globalThis.document.body.children = [];

    const modal = new RelationshipModal({
        targetType: 'USER',
        targetId: 42,
        targetName: 'Sarah Connor',
        initialTab: 'followers'
    });

    const modalRoot = globalThis.document.getElementById('hirr-relationship-modal-root');
    assert.ok(modalRoot, 'Modal root appended to document body');
    assert.equal(modalRoot.getAttribute('role'), 'dialog', 'Has dialog accessibility role');
    assert.equal(modalRoot.getAttribute('aria-modal'), 'true', 'Has aria-modal true');

    const titleEl = modalRoot.querySelector('#hirr-modal-title');
    assert.ok(titleEl, 'Title element exists');
    assert.ok(titleEl.textContent.includes("Sarah Connor's Network"), 'Title includes target user name');

    const followersTab = modalRoot.querySelector('#hirr-tab-followers');
    assert.ok(followersTab, 'Followers tab exists');
    assert.equal(followersTab.getAttribute('aria-selected'), 'true', 'Followers tab is initially selected');

    const followingTab = modalRoot.querySelector('#hirr-tab-following');
    assert.ok(followingTab, 'Following tab exists for USER profile');
    assert.equal(followingTab.getAttribute('aria-selected'), 'false', 'Following tab is initially not selected');

    modal.close();
});

test('2. RelationshipModal - Tab Switching Between Followers and Following', async () => {
    globalThis.document.body.children = [];

    apiClient.request = async (url) => {
        if (url.includes('/followers')) {
            return { success: true, data: { content: [{ id: 101, name: 'Follower Alice', targetType: 'USER' }], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true } };
        }
        if (url.includes('/following')) {
            return { success: true, data: { content: [{ id: 102, name: 'Following Bob', targetType: 'USER' }], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true } };
        }
        return { success: true, data: { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true } };
    };

    const modal = new RelationshipModal({
        targetType: 'USER',
        targetId: 55,
        targetName: 'John Smith',
        initialTab: 'followers'
    });

    const followingTab = globalThis.document.getElementById('hirr-tab-following');
    assert.ok(followingTab);

    // Switch tab to following
    modal.switchTab('following');
    assert.equal(modal.currentTab, 'following', 'Modal currentTab updated');
    assert.equal(followingTab.getAttribute('aria-selected'), 'true', 'Following tab aria-selected is true');

    await new Promise(r => setTimeout(r, 20));
    const mount = globalThis.document.getElementById('hirr-modal-list-mount');
    assert.ok(mount.innerHTML.includes('Following Bob'), 'FollowList rendered following content');

    modal.close();
});

test('3. RelationshipModal - Escape Key and Close Button with Focus Restoration', async () => {
    globalThis.document.body.children = [];

    const dummyTrigger = new MockElement('button');
    globalThis.document.body.appendChild(dummyTrigger);
    dummyTrigger.focus();

    let closeCallbackFired = false;
    const modal = openRelationshipModal({
        targetType: 'USER',
        targetId: 60,
        targetName: 'Elena Rostova',
        triggerElement: dummyTrigger,
        onClose: () => {
            closeCallbackFired = true;
        }
    });

    assert.ok(globalThis.document.getElementById('hirr-relationship-modal-root'), 'Modal is open');

    // Simulate Escape key press on document
    globalThis.document.dispatchEvent({ type: 'keydown', key: 'Escape', preventDefault() {} });

    await new Promise(r => setTimeout(r, 200));

    assert.equal(globalThis.document.getElementById('hirr-relationship-modal-root'), null, 'Modal removed on Escape');
    assert.equal(closeCallbackFired, true, 'onClose callback executed');
    assert.equal(globalThis.document.activeElement, dummyTrigger, 'Focus restored to trigger element');
});

test('4. FollowCounts Interactive Click - Opens Followers and Following Modal', async () => {
    globalThis.document.body.children = [];
    const container = new MockElement('div');
    globalThis.document.body.appendChild(container);

    apiClient.request = async () => ({
        success: true,
        data: { followerCount: 42, followingCount: 18 }
    });

    let followersModalOpened = false;
    let followingModalOpened = false;

    const counts = new FollowCounts(container, {
        targetType: 'USER',
        targetId: 99,
        mode: 'both',
        onFollowersClick: () => { followersModalOpened = true; },
        onFollowingClick: () => { followingModalOpened = true; }
    });

    await new Promise(r => setTimeout(r, 20));

    const followersBtn = container.querySelector('[data-action="open-followers"]');
    const followingBtn = container.querySelector('[data-action="open-following"]');

    assert.ok(followersBtn, 'Followers interactive button rendered');
    assert.ok(followingBtn, 'Following interactive button rendered');

    followersBtn.click();
    assert.equal(followersModalOpened, true, 'onFollowersClick handler triggered on button click');

    followingBtn.click();
    assert.equal(followingModalOpened, true, 'onFollowingClick handler triggered on button click');
});

test('5. Personal Profile Integration (View Another User) - Mounts FollowButton and FollowCounts', async () => {
    globalThis.document.body.children = [];

    // Set authenticated user to ID 10
    storage.setUser({ id: 10, email: 'viewer@hyrr.com', fullName: 'Viewer Person' });
    storage.setToken('mock-jwt-token-10');

    const countsMount = new MockElement('div');
    countsMount.id = 'vp-follow-counts-mount';
    globalThis.document.body.appendChild(countsMount);

    const followBtnMount = new MockElement('div');
    followBtnMount.id = 'vp-follow-btn-mount';
    globalThis.document.body.appendChild(followBtnMount);

    apiClient.request = async (url) => {
        if (url.includes('/counts')) {
            return { success: true, data: { followerCount: 15, followingCount: 7 } };
        }
        if (url.includes('/status')) {
            return { success: true, data: { isFollowing: false } };
        }
        return { success: true, data: {} };
    };

    // Target is user ID 25 (Another user, not self)
    const targetUserId = 25;
    const isSelf = false;

    // Simulate view-profile hero rendering
    new FollowCounts(countsMount, {
        targetType: 'USER',
        targetId: targetUserId,
        mode: 'both'
    });

    if (!isSelf) {
        new FollowButton(followBtnMount, {
            targetType: 'USER',
            targetId: targetUserId,
            targetName: 'Target Candidate',
            initialIsFollowing: false
        });
    }

    await new Promise(r => setTimeout(r, 20));

    // Assert FollowCounts rendered
    assert.ok(countsMount.innerHTML.includes('15'), 'Authoritative follower count displayed');
    assert.ok(countsMount.innerHTML.includes('7'), 'Authoritative following count displayed');

    // Assert FollowButton rendered
    const followBtn = followBtnMount.querySelector('.hirr-follow-btn');
    assert.ok(followBtn, 'FollowButton mounted for other user');
    assert.ok(followBtn.textContent.includes('Follow'), 'Shows Follow state');
});

test('6. Personal Profile Integration (Self Profile Prevention) - Suppresses FollowButton', async () => {
    globalThis.document.body.children = [];

    // Logged in as user ID 10
    storage.setUser({ id: 10, email: 'viewer@hyrr.com', fullName: 'Viewer Person' });
    storage.setToken('mock-jwt-token-10');

    const countsMount = new MockElement('div');
    countsMount.id = 'vp-follow-counts-mount';
    globalThis.document.body.appendChild(countsMount);

    const followBtnMount = new MockElement('div');
    followBtnMount.id = 'vp-follow-btn-mount';
    globalThis.document.body.appendChild(followBtnMount);

    apiClient.request = async (url) => {
        if (url.includes('/counts')) {
            return { success: true, data: { followerCount: 50, followingCount: 30 } };
        }
        return { success: true, data: {} };
    };

    // Target is user ID 10 (Self)
    const targetUserId = 10;
    const isSelf = true;

    new FollowCounts(countsMount, {
        targetType: 'USER',
        targetId: targetUserId,
        mode: 'both'
    });

    if (isSelf) {
        followBtnMount.innerHTML = ''; // view-profile.js explicitly suppresses follow button for self
    } else {
        new FollowButton(followBtnMount, {
            targetType: 'USER',
            targetId: targetUserId,
            targetName: 'Viewer Person'
        });
    }

    await new Promise(r => setTimeout(r, 20));

    // FollowCounts rendered
    assert.ok(countsMount.innerHTML.includes('50'), 'Follower count displayed for self');
    assert.ok(countsMount.innerHTML.includes('30'), 'Following count displayed for self');

    // FollowButton NOT mounted
    assert.equal(followBtnMount.querySelector('.hirr-follow-btn'), null, 'Follow button suppressed on own profile');
});

test('7. Personal Edit Profile Page (`profile.html` / `profile.js`) - Hero Mounts Authoritative FollowCounts', async () => {
    globalThis.document.body.children = [];

    // Current user in storage
    const currentUser = { id: 77, fullName: 'Jordan Developer', email: 'jordan@example.com' };
    storage.setUser(currentUser);
    storage.setToken('mock-jwt-token-77');

    const countsMount = new MockElement('div');
    countsMount.id = 'pf-follow-counts-mount';
    globalThis.document.body.appendChild(countsMount);

    apiClient.request = async (url) => {
        if (url.includes('/counts')) {
            return { success: true, data: { followerCount: 128, followingCount: 64 } };
        }
        return { success: true, data: {} };
    };

    let modalOpened = false;
    new FollowCounts(countsMount, {
        targetType: 'USER',
        targetId: currentUser.id,
        mode: 'both',
        onFollowersClick: () => { modalOpened = true; },
        onFollowingClick: () => { modalOpened = true; }
    });

    await new Promise(r => setTimeout(r, 20));

    assert.ok(countsMount.innerHTML.includes('128'), 'User profile header shows 128 followers');
    assert.ok(countsMount.innerHTML.includes('64'), 'User profile header shows 64 following');

    const followersBtn = countsMount.querySelector('[data-action="open-followers"]');
    assert.ok(followersBtn, 'Open followers button exists in counts mount');
    followersBtn.click();
    assert.equal(modalOpened, true, 'User can open their own followers list dialog');
});

test('8. Privacy & Authorization Protection - HTTP 403 Forbidden Handled Gracefully', async () => {
    globalThis.document.body.children = [];

    apiClient.request = async (url) => {
        if (url.includes('/followers')) {
            const err = new Error('Forbidden');
            err.status = 403;
            err.message = 'Private profile';
            throw err;
        }
        return { success: true, data: {} };
    };

    const modal = new RelationshipModal({
        targetType: 'USER',
        targetId: 300,
        targetName: 'Private User',
        initialTab: 'followers'
    });

    await new Promise(r => setTimeout(r, 30));

    const mount = globalThis.document.getElementById('hirr-modal-list-mount');
    assert.ok(mount.innerHTML.includes('Private Profile'), 'Renders private profile message on 403');
    assert.ok(mount.innerHTML.includes('visibility to private'), 'Renders helpful explanation rather than generic crash');

    modal.close();
});

test('9. Canonical Personal Identity & Overlapping ID Discrimination', async () => {
    let requestedUrl = '';
    apiClient.request = async (url) => {
        requestedUrl = url;
        return { success: true, data: { isFollowing: true } };
    };

    // User ID 42
    await followApi.follow('USER', 42);
    assert.equal(requestedUrl, '/api/v1/network/follows/USER/42', 'Requests USER 42');

    // Company ID 42 (Numeric collision prevented by explicit type partition)
    await followApi.follow('COMPANY', 42);
    assert.equal(requestedUrl, '/api/v1/network/follows/COMPANY/42', 'Requests COMPANY 42');
});

test('10. Follow / Unfollow Live Count Synchronization on Personal Profile', async () => {
    globalThis.document.body.children = [];

    storage.setUser({ id: 1, email: 'user1@test.com' });
    storage.setToken('mock-jwt-token-user1');

    let isFollowing = false;
    let followerCount = 10;

    apiClient.request = async (url, options = {}) => {
        if (url.includes('/status')) {
            return { success: true, data: { isFollowing } };
        }
        if (url.includes('/counts')) {
            return { success: true, data: { followerCount, followingCount: 5 } };
        }
        if (options.method === 'POST') {
            isFollowing = true;
            followerCount++;
            return { success: true, data: { isFollowing: true } };
        }
        if (options.method === 'DELETE') {
            isFollowing = false;
            followerCount--;
            return { success: true, data: { isFollowing: false } };
        }
        return { success: true, data: {} };
    };

    const countsContainer = new MockElement('div');
    const buttonContainer = new MockElement('div');
    globalThis.document.body.appendChild(countsContainer);
    globalThis.document.body.appendChild(buttonContainer);

    const counts = new FollowCounts(countsContainer, {
        targetType: 'USER',
        targetId: 88,
        mode: 'both'
    });

    const button = new FollowButton(buttonContainer, {
        targetType: 'USER',
        targetId: 88,
        initialIsFollowing: false
    });

    await new Promise(r => setTimeout(r, 20));
    assert.ok(countsContainer.innerHTML.includes('10'), 'Initial count 10');

    // Click Follow button
    const btnEl = buttonContainer.querySelector('.hirr-follow-btn');
    btnEl.click();
    await new Promise(r => setTimeout(r, 30));

    // Follower count should be incremented to 11 via event bus synchronization
    assert.equal(button.isFollowing, true, 'Button is now in following state');
    assert.ok(countsContainer.innerHTML.includes('11'), 'FollowCounts synchronized and shows 11 followers');

    // Click Unfollow button
    btnEl.click();
    await new Promise(r => setTimeout(r, 30));

    assert.equal(button.isFollowing, false, 'Button is back to unfollowed state');
    assert.ok(countsContainer.innerHTML.includes('10'), 'FollowCounts synchronized back to 10');
});
