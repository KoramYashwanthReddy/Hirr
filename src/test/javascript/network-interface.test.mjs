import test from 'node:test';
import assert from 'node:assert/strict';

// ============================================================================
// Robust In-Memory DOM Environment for My Network Interface Testing
// Supports real DOM tree manipulation and hierarchical innerHTML parsing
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
    toggle(name, force) {
        if (force === true) this.add(name);
        else if (force === false) this.remove(name);
        else {
            if (this.classes.has(name)) this.remove(name);
            else this.add(name);
        }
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
        this.id = '';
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
        this._parseHtml(html);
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

    _parseHtml(html) {
        // Tokenizer for tags to handle arbitrary nesting
        const tokenRegex = /<([a-z0-9-]+)([^>]*)>|<\/([a-z0-9-]+)>|<([a-z0-9-]+)([^>]*)\/>|([^<]+)/gis;
        let match;
        const stack = [this];

        while ((match = tokenRegex.exec(html)) !== null) {
            const [full, openTag, openAttrs, closeTag, selfTag, selfAttrs, textContent] = match;

            if (openTag) {
                const child = new MockElement(openTag);
                parseAttributes(child, openAttrs);
                stack[stack.length - 1].appendChild(child);
                stack.push(child);
            } else if (selfTag) {
                const child = new MockElement(selfTag);
                parseAttributes(child, selfAttrs);
                stack[stack.length - 1].appendChild(child);
            } else if (closeTag) {
                if (stack.length > 1 && stack[stack.length - 1].tagName.toLowerCase() === closeTag.toLowerCase()) {
                    stack.pop();
                }
            } else if (textContent && textContent.trim()) {
                stack[stack.length - 1]._innerHTML += textContent;
                stack[stack.length - 1]._textContent += textContent;
            }
        }
    }

    setAttribute(name, value) {
        this.attributes.set(name, String(value));
        if (name === 'class') {
            this.classList.classes.clear();
            String(value).split(/\s+/).filter(Boolean).forEach(c => this.classList.classes.add(c));
        }
        if (name === 'id') this.id = String(value);
    }
    getAttribute(name) {
        return this.attributes.get(name) || null;
    }
    hasAttribute(name) {
        return this.attributes.has(name);
    }
    removeAttribute(name) {
        this.attributes.delete(name);
        if (name === 'class') this.classList.classes.clear();
        if (name === 'id') this.id = '';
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

    remove() {
        if (this.parentElement) {
            const idx = this.parentElement.children.indexOf(this);
            if (idx !== -1) {
                this.parentElement.children.splice(idx, 1);
            }
            this.parentElement = null;
        }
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
        const type = typeof event === 'string' ? event : event.type;
        const evt = typeof event === 'string' ? { type: event, target: this, preventDefault() {} } : { ...event, target: this };
        let cur = this;
        while (cur) {
            if (cur.listeners.has(type)) {
                for (const h of cur.listeners.get(type)) {
                    h(evt);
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

    querySelector(selector) {
        return this.querySelectorAll(selector)[0] || null;
    }

    querySelectorAll(selector) {
        const results = [];
        const isClass = selector.startsWith('.');
        const isId = selector.startsWith('#');
        const isAttr = selector.startsWith('[') && selector.endsWith(']');
        const isTag = !isClass && !isId && !isAttr && !selector.includes('[') && !selector.includes('.');

        const target = selector.replace(/^[.#]|\[|\]/g, '');

        const walk = (el) => {
            for (const c of el.children) {
                let match = false;
                if (isClass && c.classList.contains(target)) match = true;
                if (isId && (c.id === target || c.getAttribute('id') === target)) match = true;
                if (isTag && c.tagName.toLowerCase() === target.toLowerCase()) match = true;
                // Handle tag.class (e.g. a.hirr-profile-name)
                if (selector.includes('.') && !selector.startsWith('.') && !selector.includes('[')) {
                    const [tagPart, classPart] = selector.split('.');
                    if (c.tagName.toLowerCase() === tagPart.toLowerCase() && c.classList.contains(classPart)) match = true;
                }
                if (isAttr) {
                    const [k, v] = target.split('=');
                    const cleanK = k ? k.trim() : '';
                    const cleanV = v ? v.replace(/["']/g, '').trim() : null;
                    if (c.hasAttribute(cleanK)) {
                        if (cleanV === null || c.getAttribute(cleanK) === cleanV) match = true;
                    }
                }
                // Handle composite class + attr (e.g. .net-tab-btn[data-tab="followers"])
                if (!match && selector.includes('[') && selector.includes('.')) {
                    const classPart = selector.split('[')[0].replace(/^\./, '');
                    const attrPart = selector.match(/\[(.*?)\]/)[1];
                    const [ak, av] = attrPart.split('=');
                    const cleanAk = ak ? ak.trim() : '';
                    const cleanAv = av ? av.replace(/["']/g, '').trim() : null;
                    if (c.classList.contains(classPart) && c.hasAttribute(cleanAk)) {
                        if (cleanAv === null || c.getAttribute(cleanAk) === cleanAv) match = true;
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
}

function parseAttributes(el, rawAttrs) {
    if (!rawAttrs) return;
    const attrRegex = /([a-z0-9_-]+)(?:=["']([^"']*)["'])?/gi;
    let match;
    while ((match = attrRegex.exec(rawAttrs)) !== null) {
        const attrName = match[1];
        const attrVal = match[2] !== undefined ? match[2] : '';
        el.setAttribute(attrName, attrVal);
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
    location: { href: 'http://localhost:8080/app/user/network/network.html', pathname: '/app/user/network/network.html', search: '', replace: () => {} },
    localStorage: new MockStorage(),
    sessionStorage: new MockStorage()
};
globalThis.localStorage = globalThis.window.localStorage;
globalThis.sessionStorage = globalThis.window.sessionStorage;

// Set authenticated user (ID = 10)
globalThis.localStorage.setItem('auth_token', 'mock-valid-jwt-token-network');
globalThis.localStorage.setItem('hyrr_user', JSON.stringify({
    id: 10,
    email: 'user10@hyrrapp.com',
    role: 'CANDIDATE',
    name: 'Alex Networker'
}));

function setupNetworkDOM() {
    globalThis.document.body.children = [];
    globalThis.document.body.innerHTML = `
        <div id="user-topbar"></div>
        <div class="net-main-container">
            <aside class="net-col-left" aria-label="Manage Network Navigation">
                <div class="net-card">
                    <ul class="net-sidebar-menu">
                        <li>
                            <div class="net-sidebar-item active" data-tab="overview" role="button" tabindex="0">
                                <span class="net-sidebar-item-left"><span>Overview</span></span>
                            </div>
                        </li>
                        <li>
                            <div class="net-sidebar-item" data-tab="following" role="button" tabindex="0">
                                <span class="net-sidebar-item-left"><span>Following</span></span>
                                <span class="net-sidebar-count" id="net-count-following">0</span>
                            </div>
                        </li>
                        <li>
                            <div class="net-sidebar-item" data-tab="followers" role="button" tabindex="0">
                                <span class="net-sidebar-item-left"><span>Followers</span></span>
                                <span class="net-sidebar-count" id="net-count-followers">0</span>
                            </div>
                        </li>
                        <li>
                            <div class="net-sidebar-item" data-tab="people" role="button" tabindex="0">
                                <span class="net-sidebar-item-left"><span>Discover People</span></span>
                                <span class="net-sidebar-count" id="net-count-people-followed">0</span>
                            </div>
                        </li>
                        <li>
                            <div class="net-sidebar-item" data-tab="companies" role="button" tabindex="0">
                                <span class="net-sidebar-item-left"><span>Companies</span></span>
                                <span class="net-sidebar-count" id="net-count-companies">0</span>
                            </div>
                        </li>
                    </ul>
                </div>
            </aside>
            <main class="net-col-center">
                <div class="net-card net-header-card">
                    <h1 class="net-header-title">My Network</h1>
                    <div class="net-summary-stats-grid" id="net-summary-stats-grid">
                        <div class="net-stat-box" data-action-tab="followers" role="button" tabindex="0">
                            <span class="net-stat-num" id="stat-followers-num">0</span>
                            <span class="net-stat-label">Followers</span>
                        </div>
                        <div class="net-stat-box" data-action-tab="following" role="button" tabindex="0">
                            <span class="net-stat-num" id="stat-following-num">0</span>
                            <span class="net-stat-label">Total Following</span>
                        </div>
                        <div class="net-stat-box" data-action-tab="following" role="button" tabindex="0">
                            <span class="net-stat-num" id="stat-people-num">0</span>
                            <span class="net-stat-label">People Followed</span>
                        </div>
                        <div class="net-stat-box" data-action-tab="companies" role="button" tabindex="0">
                            <span class="net-stat-num" id="stat-companies-num">0</span>
                            <span class="net-stat-label">Companies</span>
                        </div>
                    </div>
                    <div class="net-tabs-bar" role="tablist">
                        <button class="net-tab-btn active" data-tab="overview" role="tab" aria-selected="true"><span>Overview</span></button>
                        <button class="net-tab-btn" data-tab="following" role="tab" aria-selected="false">
                            <span>Following</span>
                            <span class="net-tab-badge" id="badge-tab-following">0</span>
                        </button>
                        <button class="net-tab-btn" data-tab="followers" role="tab" aria-selected="false">
                            <span>Followers</span>
                            <span class="net-tab-badge" id="badge-tab-followers">0</span>
                        </button>
                        <button class="net-tab-btn" data-tab="people" role="tab" aria-selected="false"><span>Discover People</span></button>
                        <button class="net-tab-btn" data-tab="companies" role="tab" aria-selected="false">
                            <span>Companies</span>
                            <span class="net-tab-badge" id="badge-tab-companies">0</span>
                        </button>
                    </div>
                </div>
                <div class="net-card" id="net-content-container" role="tabpanel">
                    <div id="net-content-area"></div>
                </div>
                <div class="net-card net-rec-shell-card" id="net-rec-shell-section">
                    <h3 class="net-rec-shell-title">People you may want to connect with</h3>
                    <div id="net-overview-discovery-container"></div>
                </div>
            </main>
        </div>
    `;
}

// Import modules under test
const { apiClient } = await import('../../main/resources/static/js/core/api-client.js');
const { followApi } = await import('../../main/resources/static/js/components/follow/follow-api.js');
const { networkApi } = await import('../../main/resources/static/app/user/network/network.api.js');
const { initNetworkPage, switchTab } = await import('../../main/resources/static/app/user/network/network.js');

// ============================================================================
// MODULE 10 TEST SUITE: MY NETWORK INTERFACE
// ============================================================================

test('1. Network Summary - Authoritative Metrics Displayed in Tiles, Sidebar & Badges', async () => {
    setupNetworkDOM();

    apiClient.request = async (url) => {
        if (url.includes('/counts')) {
            return {
                data: {
                    followerCount: 42,
                    followingCount: 15
                }
            };
        }
        if (url.includes('/following') && url.includes('filterType=COMPANY')) {
            return {
                data: {
                    content: [
                        { id: 101, name: 'Acme Corp', targetType: 'COMPANY', isFollowing: true },
                        { id: 102, name: 'Beta Tech', targetType: 'COMPANY', isFollowing: true },
                        { id: 103, name: 'Gamma AI', targetType: 'COMPANY', isFollowing: true }
                    ]
                }
            };
        }
        if (url.includes('/following')) {
            return {
                data: {
                    content: [
                        { id: 101, name: 'Acme Corp', targetType: 'COMPANY', isFollowing: true }
                    ]
                }
            };
        }
        if (url.includes('/search?type=CANDIDATE')) {
            return {
                data: {
                    candidates: [
                        { id: 50, name: 'Candidate 50', headline: 'Full-stack Engineer' }
                    ]
                }
            };
        }
        return { data: {} };
    };

    await initNetworkPage();

    // Assert Summary tiles
    const statFollowers = globalThis.document.getElementById('stat-followers-num');
    const statFollowing = globalThis.document.getElementById('stat-following-num');
    const statPeople = globalThis.document.getElementById('stat-people-num');
    const statCompanies = globalThis.document.getElementById('stat-companies-num');

    assert.equal(String(statFollowers.textContent), '42', 'Followers count tile must match authoritative backend data');
    assert.equal(String(statFollowing.textContent), '15', 'Total following tile must match authoritative backend data');
    assert.equal(String(statCompanies.textContent), '3', 'Companies count must match followed companies list size');
    assert.equal(String(statPeople.textContent), '12', 'People followed must equal totalFollowing - companyFollowing (15 - 3 = 12)');

    // Assert Sidebar counts
    assert.equal(String(globalThis.document.getElementById('net-count-followers').textContent), '42');
    assert.equal(String(globalThis.document.getElementById('net-count-following').textContent), '15');
    assert.equal(String(globalThis.document.getElementById('net-count-companies').textContent), '3');
    assert.equal(String(globalThis.document.getElementById('net-count-people-followed').textContent), '12');

    // Assert Tab badges
    assert.equal(String(globalThis.document.getElementById('badge-tab-followers').textContent), '42');
    assert.equal(String(globalThis.document.getElementById('badge-tab-following').textContent), '15');
    assert.equal(String(globalThis.document.getElementById('badge-tab-companies').textContent), '3');
});

test('2. Navigation Categories - Switching between Overview, Following, Followers, People, and Companies', async () => {
    setupNetworkDOM();

    let lastRequestedUrl = '';
    apiClient.request = async (url) => {
        lastRequestedUrl = url;
        if (url.includes('/counts')) {
            return { data: { followerCount: 10, followingCount: 5 } };
        }
        if (url.includes('/followers')) {
            return {
                data: {
                    content: [
                        { id: 77, name: 'Follower Seven', headline: 'Designer', targetType: 'USER', isFollowing: false }
                    ],
                    totalElements: 1,
                    page: 0,
                    totalPages: 1
                }
            };
        }
        if (url.includes('/following') && url.includes('filterType=COMPANY')) {
            return { data: { content: [] } };
        }
        if (url.includes('/following')) {
            return {
                data: {
                    content: [
                        { id: 88, name: 'Leader Eighty-Eight', headline: 'VP Eng', targetType: 'USER', isFollowing: true }
                    ],
                    totalElements: 1,
                    page: 0,
                    totalPages: 1
                }
            };
        }
        if (url.includes('/search?type=CANDIDATE')) {
            return {
                data: {
                    candidates: [
                        { id: 99, name: 'Discovered Candidate', headline: 'AI Researcher' }
                    ]
                }
            };
        }
        if (url.includes('/companies/public/search')) {
            return {
                data: [
                    { id: 501, name: 'Acme Cloud', description: 'Cloud Services', industry: 'Tech' }
                ]
            };
        }
        return { data: {} };
    };

    await initNetworkPage();

    // 1. Switch to Followers tab
    await switchTab('followers');
    await new Promise(r => setTimeout(r, 20));

    const followersBtn = globalThis.document.querySelector('.net-tab-btn[data-tab="followers"]');
    assert.equal(followersBtn.getAttribute('aria-selected'), 'true', 'Followers tab must have aria-selected=true');
    const contentArea = globalThis.document.getElementById('net-content-area');
    assert.ok(contentArea.querySelector('.hirr-follow-list-root'), 'Followers tab must mount reusable FollowList component');
    assert.ok(lastRequestedUrl.includes('/followers'), 'Must fetch from canonical /followers endpoint');

    // 2. Switch to Following tab
    await switchTab('following');
    await new Promise(r => setTimeout(r, 20));

    const followingBtn = globalThis.document.querySelector('.net-tab-btn[data-tab="following"]');
    assert.equal(followingBtn.getAttribute('aria-selected'), 'true');
    assert.ok(lastRequestedUrl.includes('/following'), 'Must fetch from canonical /following endpoint');

    // 3. Switch to Discover People tab
    await switchTab('people');
    await new Promise(r => setTimeout(r, 20));

    const peopleBtn = globalThis.document.querySelector('.net-tab-btn[data-tab="people"]');
    assert.equal(peopleBtn.getAttribute('aria-selected'), 'true');
    assert.ok(globalThis.document.getElementById('net-people-search-input'), 'People tab must render people search input');

    // 4. Switch to Companies tab
    await switchTab('companies');
    await new Promise(r => setTimeout(r, 20));

    const compBtn = globalThis.document.querySelector('.net-tab-btn[data-tab="companies"]');
    assert.equal(compBtn.getAttribute('aria-selected'), 'true');
    assert.ok(globalThis.document.getElementById('net-company-search-input'), 'Companies tab must render company search input');
});

test('3. Follow and Unfollow Operation in My Network Synchronizes authoritative counts', async () => {
    setupNetworkDOM();

    let isFollowingTarget = false;
    let currentFollowingCount = 10;

    apiClient.request = async (url, options = {}) => {
        if (url.includes('/counts')) {
            return {
                data: {
                    followerCount: 25,
                    followingCount: currentFollowingCount
                }
            };
        }
        if (options.method === 'POST' && url.includes('/follows/USER/45')) {
            isFollowingTarget = true;
            currentFollowingCount++;
            return {
                data: {
                    targetType: 'USER',
                    targetId: 45,
                    isFollowing: true,
                    followerCount: 1,
                    followingCount: 0
                }
            };
        }
        if (options.method === 'DELETE' && url.includes('/follows/USER/45')) {
            isFollowingTarget = false;
            currentFollowingCount--;
            return {
                data: {
                    targetType: 'USER',
                    targetId: 45,
                    isFollowing: false,
                    followerCount: 0,
                    followingCount: 0
                }
            };
        }
        if (url.includes('/search?type=CANDIDATE')) {
            return {
                data: {
                    candidates: [
                        { id: 45, name: 'Jordan Candidate', headline: 'Security Lead' }
                    ]
                }
            };
        }
        return { data: {} };
    };

    await initNetworkPage();
    await switchTab('people');
    await new Promise(r => setTimeout(r, 20));

    // Verify Candidate card rendered with Follow button
    const cardEl = globalThis.document.querySelector('.hirr-profile-card');
    assert.ok(cardEl, 'Profile card for candidate must be rendered');
    const followBtn = cardEl.querySelector('.hirr-follow-btn');
    assert.ok(followBtn, 'Card must have FollowButton');
    assert.equal(followBtn.getAttribute('aria-pressed'), 'false');

    // Perform Follow
    followBtn.click();
    await new Promise(r => setTimeout(r, 60));

    assert.equal(followBtn.getAttribute('aria-pressed'), 'true', 'Button state must update to aria-pressed=true');
    assert.equal(String(globalThis.document.getElementById('stat-following-num').textContent), '11', 'Following count tile must update authoritative count');

    // Perform Unfollow
    followBtn.click();
    await new Promise(r => setTimeout(r, 60));

    assert.equal(followBtn.getAttribute('aria-pressed'), 'false', 'Button state must revert to aria-pressed=false');
    assert.equal(String(globalThis.document.getElementById('stat-following-num').textContent), '10', 'Following count tile must decrease after unfollow');
});

test('4. People Discovery Excludes Current Authenticated User (Self-Follow Prevention)', async () => {
    setupNetworkDOM();

    apiClient.request = async (url) => {
        if (url.includes('/counts')) return { data: { followerCount: 0, followingCount: 0 } };
        if (url.includes('/search?type=CANDIDATE')) {
            return {
                data: {
                    candidates: [
                        { id: 10, name: 'Alex Networker', headline: 'Current User' }, // Current user ID is 10
                        { id: 25, name: 'Morgan Peer', headline: 'Frontend Architect' }
                    ]
                }
            };
        }
        return { data: {} };
    };

    await initNetworkPage();
    await switchTab('people');
    await new Promise(r => setTimeout(r, 20));

    const cards = globalThis.document.querySelectorAll('.hirr-profile-card');
    assert.equal(cards.length, 1, 'Current authenticated user (id:10) must be excluded from discovery list');
    assert.ok(cards[0].textContent.includes('Morgan Peer'), 'Only eligible non-self profiles must be displayed');
});

test('5. Company Discovery and Navigation from Network Interface', async () => {
    setupNetworkDOM();

    apiClient.request = async (url) => {
        if (url.includes('/counts')) return { data: { followerCount: 0, followingCount: 0 } };
        if (url.includes('/companies/public/search')) {
            return {
                data: [
                    { id: 205, name: 'Stripe Payments', industry: 'FinTech', location: 'San Francisco, CA' }
                ]
            };
        }
        return { data: {} };
    };

    await initNetworkPage();
    await switchTab('companies');
    await new Promise(r => setTimeout(r, 20));

    const compCard = globalThis.document.querySelector('.hirr-profile-card');
    assert.ok(compCard, 'Company card must be rendered in Companies tab');
    assert.ok(compCard.textContent.includes('Stripe Payments'), 'Company name must be displayed');

    const profileLink = compCard.querySelector('a.hirr-profile-name');
    assert.ok(profileLink, 'Company card must have clickable profile link');
    assert.ok(profileLink.getAttribute('href').includes('/app/user/view-company/view-company.html?id=205'),
        'Link must correctly navigate to view-company.html with id');
});

test('6. Search Input Clamping, Debouncing, and Clear Functionality', async () => {
    setupNetworkDOM();

    let searchQueries = [];
    apiClient.request = async (url) => {
        if (url.includes('/counts')) return { data: { followerCount: 0, followingCount: 0 } };
        if (url.includes('/companies/public/search')) {
            const match = url.match(/query=([^&]+)/);
            if (match) searchQueries.push(decodeURIComponent(match[1]));
            return { data: [] };
        }
        return { data: {} };
    };

    await initNetworkPage();
    await switchTab('companies');
    await new Promise(r => setTimeout(r, 20));

    const searchInput = globalThis.document.getElementById('net-company-search-input');
    const clearBtn = globalThis.document.getElementById('net-company-search-clear');

    assert.equal(searchInput.getAttribute('maxlength'), '100', 'Search input must strictly enforce 100 char limit');

    // Type query
    searchInput.value = 'Google';
    searchInput.dispatchEvent({ type: 'input', target: searchInput });

    assert.equal(clearBtn.style.display, 'inline-flex', 'Clear search button must be displayed when query is present');

    // Allow debounce timer (300ms) to trigger
    await new Promise(r => setTimeout(r, 350));
    assert.ok(searchQueries.includes('Google'), 'Debounced company search must be executed');

    // Click clear button
    clearBtn.click();
    assert.equal(searchInput.value, '', 'Search input must be emptied');
    assert.equal(clearBtn.style.display, 'none', 'Clear button must be hidden after click');
});

test('7. Error and Unauthorized States (401 and 403 handling)', async () => {
    setupNetworkDOM();

    apiClient.request = async (url) => {
        if (url.includes('/followers')) {
            throw { status: 403, message: 'This user has set their profile visibility to private.' };
        }
        return { data: {} };
    };

    await initNetworkPage();
    await switchTab('followers');
    await new Promise(r => setTimeout(r, 30));

    // FollowList renders private profile error state
    const errorState = globalThis.document.querySelector('.hirr-error-state--private');
    assert.ok(errorState, 'Private profile error state must be rendered on 403 response');
    assert.ok(errorState.textContent.includes('Private Profile'), 'Must display private profile title');
});
