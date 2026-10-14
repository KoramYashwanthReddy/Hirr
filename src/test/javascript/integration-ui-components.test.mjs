import test from 'node:test';
import assert from 'node:assert/strict';

import {
    escapeHtml,
    renderStatusBadge,
    renderOwnershipBadge,
    renderInstanceCard,
    renderProviderCard,
    renderEmptyState,
    renderLoadingSkeleton,
    renderErrorState,
    renderPageHeader,
    renderPagination,
    ConfirmationDialog,
    PermissionGate
} from '../../main/resources/static/app/integrations/ui/integration-components.js';

// ============================================================================
// Minimal In-Memory DOM for Testing ConfirmationDialog in Node.js
// ============================================================================
class MockElement {
    constructor(tagName = 'div') {
        this.tagName = tagName.toUpperCase();
        this.children = [];
        this.parentElement = null;
        this.attributes = new Map();
        this.className = '';
        this._innerHTML = '';
        this.listeners = new Map();
        this.focused = false;
    }

    setAttribute(name, value) { this.attributes.set(name, String(value)); }
    getAttribute(name) { return this.attributes.get(name) || null; }
    hasAttribute(name) { return this.attributes.has(name); }

    appendChild(child) {
        child.parentElement = this;
        this.children.push(child);
        return child;
    }

    remove() {
        if (this.parentElement) {
            const idx = this.parentElement.children.indexOf(this);
            if (idx !== -1) this.parentElement.children.splice(idx, 1);
            this.parentElement = null;
        }
    }

    querySelector(selector) {
        if (selector.startsWith('#')) {
            const id = selector.slice(1);
            return this._findById(id);
        }
        return null;
    }

    _findById(id) {
        if (this.attributes.get('id') === id) return this;
        for (const child of this.children) {
            const found = child._findById(id);
            if (found) return found;
        }
        return null;
    }

    addEventListener(event, fn) {
        if (!this.listeners.has(event)) this.listeners.set(event, []);
        this.listeners.get(event).push(fn);
    }

    removeEventListener(event, fn) {
        if (!this.listeners.has(event)) return;
        const list = this.listeners.get(event).filter(cb => cb !== fn);
        this.listeners.set(event, list);
    }

    dispatchEvent(event) {
        const list = this.listeners.get(event.type) || [];
        list.forEach(fn => fn(event));
    }

    click() {
        this.dispatchEvent({ type: 'click', target: this });
    }

    focus() {
        this.focused = true;
    }

    set innerHTML(html) {
        this._innerHTML = html;
        // Parse basic child elements with IDs for confirmation dialog testing
        this.children = [];
        const idRegex = /id="([^"]+)"/g;
        let match;
        while ((match = idRegex.exec(html)) !== null) {
            const child = new MockElement('div');
            child.setAttribute('id', match[1]);
            child.parentElement = this;
            this.children.push(child);
        }
    }

    get innerHTML() {
        return this._innerHTML;
    }
}

// Setup global mock document & window if not in browser
if (typeof globalThis.document === 'undefined') {
    globalThis.document = {
        body: new MockElement('body'),
        createElement(tag) { return new MockElement(tag); },
        getElementById(id) { return globalThis.document.body._findById(id); }
    };
    globalThis.window = {
        listeners: new Map(),
        addEventListener(event, fn) {
            if (!this.listeners.has(event)) this.listeners.set(event, []);
            this.listeners.get(event).push(fn);
        },
        removeEventListener(event, fn) {
            if (!this.listeners.has(event)) return;
            this.listeners.set(event, this.listeners.get(event).filter(cb => cb !== fn));
        },
        dispatchEvent(event) {
            const list = this.listeners.get(event.type) || [];
            list.forEach(fn => fn(event));
        }
    };
}

// ============================================================================
// TEST SUITE: Shared Integration UI Architecture & Components
// ============================================================================

test('1. escapeHtml - Sanitizes HTML special characters to prevent XSS', () => {
    assert.equal(escapeHtml(null), '');
    assert.equal(escapeHtml(undefined), '');
    assert.equal(escapeHtml('Hello & welcome <script>alert(1)</script> "test" \'quote\''),
        'Hello &amp; welcome &lt;script&gt;alert(1)&lt;/script&gt; &quot;test&quot; &#39;quote&#39;');
});

test('2. IntegrationStatusBadge - Correctly formats and marks up all 8 lifecycle states with accessible attributes', () => {
    const states = [
        'NOT_CONFIGURED',
        'CONFIGURING',
        'PENDING_AUTHORIZATION',
        'CONNECTED',
        'DEGRADED',
        'DISABLED',
        'DISCONNECTED',
        'ERROR'
    ];

    for (const st of states) {
        const badge = renderStatusBadge(st, `State info for ${st}`);
        assert.ok(badge.includes(`ir-badge-status-${st}`), `Badge must contain class ir-badge-status-${st}`);
        assert.ok(badge.includes('role="status"'), 'Badge must include role="status" for accessibility');
        assert.ok(badge.includes(`aria-label="Status: ${st.replace(/_/g, ' ')}"`), 'Badge must have accessible aria-label');
        assert.ok(badge.includes(`title="State info for ${st}"`), 'Badge must include title attribute with status message');
        assert.ok(badge.includes('<span class="ir-badge-dot" aria-hidden="true"></span>'), 'Badge must include accessible hidden dot');
    }

    // Invalid status fallback
    const fallback = renderStatusBadge('UNKNOWN_STATE');
    assert.ok(fallback.includes('ir-badge-status-NOT_CONFIGURED'), 'Unknown status must safely fallback to NOT_CONFIGURED');
});

test('3. IntegrationOwnershipBadge - Formats and labels all 4 ownership scopes with accessible indicators', () => {
    const scopes = ['PLATFORM', 'COMPANY', 'PERSONAL_USER', 'SYSTEM'];

    for (const sc of scopes) {
        const badge = renderOwnershipBadge(sc, 'Acme Tenant');
        assert.ok(badge.includes(`ir-badge-scope-${sc}`), `Badge must contain class ir-badge-scope-${sc}`);
        assert.ok(badge.includes(`Scope: ${sc}`), 'Badge must indicate scope in title');
        assert.ok(badge.includes('<svg'), 'Badge must render semantic SVG icon');
    }

    const companyBadge = renderOwnershipBadge('COMPANY', 'Acme Corp');
    assert.ok(companyBadge.includes('Acme Corp'), 'Company badge must display company name');

    const personalBadge = renderOwnershipBadge('PERSONAL_USER', 'Jane Doe');
    assert.ok(personalBadge.includes('Jane Doe'), 'Personal badge must display user name');
});

test('4. IntegrationCard - Renders full instance details, accessible buttons, and sanitizes output', () => {
    const instance = {
        id: 101,
        name: 'Production Slack <Alerts>',
        instanceKey: 'inst_slack_prod_99',
        providerId: 'slack',
        providerName: 'Slack Messenger',
        scope: 'COMPANY',
        companyName: 'Acme Corp',
        status: 'CONNECTED',
        statusMessage: 'Webhook verified',
        updatedAt: '2026-10-12T10:00:00Z'
    };

    const card = renderInstanceCard(instance, { canManage: true });
    assert.ok(card.includes('Production Slack &lt;Alerts&gt;'), 'Name must be HTML escaped');
    assert.ok(card.includes('inst_slack_prod_99'), 'Instance key must be present');
    assert.ok(card.includes('Slack Messenger'), 'Provider name must be present');
    assert.ok(card.includes('ir-badge-status-CONNECTED'), 'Status badge must be rendered');
    assert.ok(card.includes('ir-badge-scope-COMPANY'), 'Scope badge must be rendered');
    assert.ok(card.includes('Webhook verified'), 'Status message note must be rendered');
    assert.ok(card.includes('data-id="101"'), 'Action buttons must bind instance ID');
    assert.ok(card.includes('btn-manage-state'), 'Manage state button present when canManage=true');
    assert.ok(card.includes('btn-delete-instance'), 'Delete button present when canManage=true');

    // Test with canManage=false
    const readOnlyCard = renderInstanceCard(instance, { canManage: false });
    assert.ok(!readOnlyCard.includes('btn-manage-state'), 'Manage state button hidden for read-only user');
    assert.ok(!readOnlyCard.includes('btn-delete-instance'), 'Delete button hidden for read-only user');
    assert.ok(readOnlyCard.includes('btn-inspect-owner'), 'Owner inspect button remains accessible');
    assert.ok(readOnlyCard.includes('btn-view-trail'), 'Trail button remains accessible');
});

test('5. IntegrationProviderCard - Renders provider details, supported scopes, and configure action', () => {
    const provider = {
        providerId: 'jira',
        name: 'Atlassian Jira',
        category: 'CRM',
        description: 'Track issues and synchronization across teams.',
        authType: 'OAUTH2',
        supportedScopes: ['COMPANY', 'PLATFORM'],
        docsUrl: 'https://developer.atlassian.com'
    };

    const card = renderProviderCard(provider);
    assert.ok(card.includes('Atlassian Jira'), 'Provider name must be rendered');
    assert.ok(card.includes('CRM'), 'Category must be rendered');
    assert.ok(card.includes('OAUTH2'), 'Auth type must be displayed');
    assert.ok(card.includes('ir-badge-scope-COMPANY'), 'Supported scope COMPANY rendered');
    assert.ok(card.includes('ir-badge-scope-PLATFORM'), 'Supported scope PLATFORM rendered');
    assert.ok(card.includes('https://developer.atlassian.com'), 'Docs URL must be linked');
    assert.ok(card.includes('btn-configure-provider'), 'Configure button present');
    assert.ok(card.includes('data-provider-id="jira"'), 'Provider ID bound to configure button');
});

test('6. IntegrationEmptyState - Renders accessible role="status" empty state with customizable CTA', () => {
    const emptyState = renderEmptyState({
        title: 'No Integrations Configured',
        description: 'Get started by creating your first integration instance.',
        actionText: '+ Add Integration',
        actionId: 'btnEmptyAdd'
    });

    assert.ok(emptyState.includes('role="status"'), 'Empty state must have role="status"');
    assert.ok(emptyState.includes('No Integrations Configured'), 'Title must be present');
    assert.ok(emptyState.includes('Get started by creating'), 'Description must be present');
    assert.ok(emptyState.includes('id="btnEmptyAdd"'), 'Action ID must be attached to button');
    assert.ok(emptyState.includes('+ Add Integration'), 'Action text must be present');
});

test('7. IntegrationLoadingState - Renders accessible pulse skeleton cards and table rows', () => {
    const skeletonCards = renderLoadingSkeleton({ type: 'cards', count: 3 });
    assert.ok(skeletonCards.includes('aria-busy="true"'), 'Skeleton cards must indicate aria-busy');
    assert.ok(skeletonCards.includes('ir-loading-skeleton'), 'Must include ir-loading-skeleton class');

    const skeletonRows = renderLoadingSkeleton({ type: 'table', count: 4 });
    assert.equal((skeletonRows.match(/<tr>/g) || []).length, 4, 'Must render exactly 4 table rows');
});

test('8. IntegrationErrorState - Renders accessible role="alert" banner with retry action', () => {
    const errorState = renderErrorState({
        title: 'Network Timeout',
        message: 'Backend server did not respond.',
        retryActionId: 'btnRetryCustom'
    });

    assert.ok(errorState.includes('role="alert"'), 'Must have role="alert"');
    assert.ok(errorState.includes('aria-live="assertive"'), 'Must have aria-live="assertive"');
    assert.ok(errorState.includes('Network Timeout:'), 'Title must be present');
    assert.ok(errorState.includes('Backend server did not respond.'), 'Message must be present');
    assert.ok(errorState.includes('id="btnRetryCustom"'), 'Retry button ID must be present');
});

test('9. IntegrationPageHeader - Renders title, subtitle, role indicator, and company badge', () => {
    const header = renderPageHeader({
        title: 'Platform Integrations',
        subtitle: 'Enterprise connector administration',
        role: 'COMPANY_ADMIN',
        companyName: 'Acme Corp'
    });

    assert.ok(header.includes('Platform Integrations'), 'Title rendered');
    assert.ok(header.includes('Enterprise connector administration'), 'Subtitle rendered');
    assert.ok(header.includes('COMPANY_ADMIN'), 'Role badge rendered');
    assert.ok(header.includes('Acme Corp'), 'Company badge rendered');
});

test('10. IntegrationPagination - Computes item bounds and sets disabled state for edges', () => {
    // First page
    const page1 = renderPagination({ currentPage: 1, totalPages: 5, totalItems: 45, pageSize: 10 });
    assert.ok(page1.includes('Showing 1&ndash;10 of 45 items'), 'Page 1 bounds correct');
    assert.ok(page1.includes('id="btnPagePrev" disabled'), 'Previous button must be disabled on page 1');
    assert.ok(!page1.includes('id="btnPageNext" disabled'), 'Next button must not be disabled on page 1');

    // Last page
    const page5 = renderPagination({ currentPage: 5, totalPages: 5, totalItems: 45, pageSize: 10 });
    assert.ok(page5.includes('Showing 41&ndash;45 of 45 items'), 'Page 5 bounds correct');
    assert.ok(!page5.includes('id="btnPagePrev" disabled'), 'Previous button must be enabled on page 5');
    assert.ok(page5.includes('id="btnPageNext" disabled'), 'Next button must be disabled on page 5');
});

test('11. ConfirmationDialog - Renders accessible modal dialog and resolves promise on confirm/cancel', async () => {
    // Confirm resolution
    const confirmPromise = ConfirmationDialog.confirm({
        title: 'Delete Service',
        message: 'This cannot be undone.',
        confirmText: 'Delete',
        isDangerous: true
    });

    const backdrop = globalThis.document.body.children[0];
    assert.ok(backdrop !== null, 'Backdrop element created in document body');
    assert.ok(backdrop.getAttribute('role') === 'dialog', 'Dialog role set');
    assert.ok(backdrop.getAttribute('aria-modal') === 'true', 'aria-modal set to true');

    const okBtn = backdrop.querySelector('#btnConfirmOk');
    assert.ok(okBtn !== null, 'Confirm OK button present');
    okBtn.click();

    const confirmed = await confirmPromise;
    assert.equal(confirmed, true, 'Confirm promise must resolve to true when OK is clicked');

    // Cancel resolution
    const cancelPromise = ConfirmationDialog.confirm({
        title: 'Cancel Action',
        message: 'Abort?'
    });

    const cancelBackdrop = globalThis.document.body.children[0];
    const cancelBtn = cancelBackdrop.querySelector('#btnConfirmCancel');
    cancelBtn.click();

    const canceled = await cancelPromise;
    assert.equal(canceled, false, 'Cancel promise must resolve to false when Cancel is clicked');
});

test('12. PermissionGate - Accurately gates permissions across SUPER_ADMIN, COMPANY_ADMIN, RECRUITER, and USER', () => {
    const superAdmin = { role: 'SUPER_ADMIN', isPlatformAdmin: true, companyId: null };
    const companyAdmin = { role: 'COMPANY_ADMIN', isPlatformAdmin: false, companyId: 202 };
    const recruiter = { role: 'RECRUITER', isPlatformAdmin: false, companyId: 202 };
    const regularUser = { role: 'USER', isPlatformAdmin: false, companyId: null };

    // SUPER_ADMIN
    assert.equal(PermissionGate.canManage(superAdmin, 'PLATFORM', null), true, 'SuperAdmin can manage PLATFORM');
    assert.equal(PermissionGate.canManage(superAdmin, 'COMPANY', 202), true, 'SuperAdmin can manage COMPANY');
    assert.equal(PermissionGate.canManage(superAdmin, 'PERSONAL_USER', null), true, 'SuperAdmin can manage PERSONAL');
    assert.equal(PermissionGate.canTransfer(superAdmin, 'PLATFORM'), true, 'SuperAdmin can transfer PLATFORM');

    // COMPANY_ADMIN
    assert.equal(PermissionGate.canManage(companyAdmin, 'COMPANY', 202), true, 'Company Admin can manage their company');
    assert.equal(PermissionGate.canManage(companyAdmin, 'COMPANY', 999), false, 'Company Admin cannot manage foreign company');
    assert.equal(PermissionGate.canManage(companyAdmin, 'PLATFORM', null), false, 'Company Admin cannot manage PLATFORM');
    assert.equal(PermissionGate.canTransfer(companyAdmin, 'COMPANY'), true, 'Company Admin can transfer COMPANY');

    // RECRUITER
    assert.equal(PermissionGate.canManage(recruiter, 'COMPANY', 202), false, 'Recruiter cannot manage company integrations');
    assert.equal(PermissionGate.canManage(recruiter, 'PERSONAL_USER', null), true, 'Recruiter can manage personal integrations');

    // REGULAR USER
    assert.equal(PermissionGate.canManage(regularUser, 'COMPANY', 202), false, 'User cannot manage company integrations');
    assert.equal(PermissionGate.canManage(regularUser, 'PERSONAL_USER', null), true, 'User can manage personal integrations');
    assert.equal(PermissionGate.canTransfer(regularUser, 'PERSONAL_USER'), true, 'User can transfer personal integrations');
});
