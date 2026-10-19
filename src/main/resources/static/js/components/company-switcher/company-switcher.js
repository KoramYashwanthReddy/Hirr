// ============================================================
// COMPANY SWITCHER COMPONENT (VANILLA JS)
// Location: /js/components/company-switcher/company-switcher.js
// Handles active company context retrieval, display, and server-validated switching
// ============================================================

import { apiClient } from '/js/core/api-client.js';
import { storage } from '/js/core/storage.js';

let activeContext = null;
let memberships = [];
let isSwitching = false;

/**
 * Initializes the Company Switcher into a container element.
 * @param {string|HTMLElement} target - Container element or CSS selector
 * @param {Object} options - Configuration options
 */
export async function initCompanySwitcher(target, options = {}) {
    const container = typeof target === 'string' ? document.querySelector(target) : target;
    if (!container) return null;

    // Load CSS if not already present
    ensureStylesheetLoaded();

    try {
        // Parallel fetch of validated active context and all memberships
        const [contextRes, membershipsRes] = await Promise.all([
            apiClient.request('/api/company/active-context', { method: 'GET' }).catch(err => {
                console.warn('Failed to fetch active company context:', err);
                return null;
            }),
            apiClient.request('/api/company/my-memberships', { method: 'GET' }).catch(err => {
                console.warn('Failed to fetch memberships:', err);
                return null;
            })
        ]);

        activeContext = contextRes && contextRes.data ? contextRes.data : null;
        memberships = membershipsRes && Array.isArray(membershipsRes.data) ? membershipsRes.data : [];

        // Synchronize local storage cache with authoritative backend context
        if (activeContext && activeContext.hasEligibleMemberships && activeContext.companyId) {
            storage.setActiveCompanyId(activeContext.companyId);
            if (activeContext.companyName) {
                localStorage.setItem('current_company_name', activeContext.companyName);
                localStorage.setItem('company_name', activeContext.companyName);
            }
            if (activeContext.role) {
                localStorage.setItem('current_company_role', activeContext.role);
            }
        } else {
            storage.clearActiveCompany();
        }

        renderSwitcher(container, options);
    } catch (err) {
        console.error('Error initializing company switcher:', err);
        renderErrorState(container);
    }
}

function ensureStylesheetLoaded() {
    if (!document.querySelector('link[href*="company-switcher.css"]')) {
        const link = document.createElement('link');
        link.rel = 'stylesheet';
        link.href = '/js/components/company-switcher/company-switcher.css';
        document.head.appendChild(link);
    }
}

function renderSwitcher(container, options = {}) {
    if (!activeContext || !activeContext.hasEligibleMemberships) {
        // Zero eligible memberships
        container.innerHTML = `
            <div class="hyrr-company-switcher">
                <div class="hyrr-company-switcher-btn" style="cursor: default; opacity: 0.75;" title="No active company membership">
                    <span class="hyrr-company-switcher-monogram" style="background: #94A3B8;">-</span>
                    <span class="hyrr-company-switcher-name" style="color: #64748B;">No Company Context</span>
                </div>
            </div>
        `;
        return;
    }

    const companyName = escapeHtml(activeContext.companyName || 'Company Workspace');
    const roleName = formatRoleName(activeContext.role || '');
    const monogram = getMonogram(companyName);
    const logoHtml = activeContext.companyLogoUrl
        ? `<img src="${escapeHtml(activeContext.companyLogoUrl)}" alt="${companyName}" class="hyrr-company-switcher-logo" onerror="this.outerHTML='<span class=\\'hyrr-company-switcher-monogram\\'>${monogram}</span>'">`
        : `<span class="hyrr-company-switcher-monogram">${monogram}</span>`;

    const eligibleCount = activeContext.availableCompaniesCount || memberships.filter(m => m.isEligibleForWorkspace).length;
    const canSwitch = eligibleCount > 1;

    const switcherEl = document.createElement('div');
    switcherEl.className = 'hyrr-company-switcher';
    switcherEl.id = 'hyrr-company-switcher-component';

    switcherEl.innerHTML = `
        <button type="button" class="hyrr-company-switcher-btn" id="hyrr-company-switcher-trigger" 
                aria-haspopup="${canSwitch ? 'true' : 'false'}" 
                aria-expanded="false" 
                title="${canSwitch ? 'Click to switch company' : companyName}"
                ${!canSwitch ? 'style="cursor: default;"' : ''}>
            ${logoHtml}
            <div class="hyrr-company-switcher-info">
                <span class="hyrr-company-switcher-name" id="hyrr-active-company-name">${companyName}</span>
                ${roleName ? `<span class="hyrr-company-switcher-role-badge">${roleName}</span>` : ''}
            </div>
            ${canSwitch ? `
                <svg class="hyrr-company-switcher-chevron" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polyline points="6 9 12 15 18 9"></polyline>
                </svg>
            ` : ''}
        </button>

        ${canSwitch ? `
            <div class="hyrr-company-switcher-dropdown" id="hyrr-company-switcher-menu" role="menu">
                <div class="hyrr-company-switcher-header">Switch Workspace (${eligibleCount})</div>
                <ul class="hyrr-company-switcher-list" role="presentation">
                    ${renderMembershipItems()}
                </ul>
            </div>
        ` : ''}
    `;

    container.innerHTML = '';
    container.appendChild(switcherEl);

    if (canSwitch) {
        setupSwitcherEvents(switcherEl);
    }
}

function renderMembershipItems() {
    return memberships.map(m => {
        const isCurrent = m.companyId === activeContext.companyId;
        const isEligible = m.isEligibleForWorkspace !== false && m.status === 'ACTIVE';
        const name = escapeHtml(m.companyName || 'Company');
        const role = formatRoleName(m.role || '');
        const dept = m.department ? escapeHtml(m.department) : '';
        const mono = getMonogram(name);
        const logo = m.companyLogoUrl
            ? `<img src="${escapeHtml(m.companyLogoUrl)}" alt="${name}" class="hyrr-company-switcher-logo" onerror="this.outerHTML='<span class=\\'hyrr-company-switcher-monogram\\'>${mono}</span>'">`
            : `<span class="hyrr-company-switcher-monogram">${mono}</span>`;

        const statusBadge = !isEligible ? `<span style="font-size: 10px; color: #DC2626; background: #FEE2E2; padding: 1px 5px; border-radius: 4px; margin-left: auto;">${escapeHtml(m.status)}</span>` : '';

        return `
            <li>
                <button type="button" 
                        class="hyrr-company-switcher-item ${isCurrent ? 'is-active' : ''} ${!isEligible ? 'is-disabled' : ''}" 
                        data-company-id="${m.companyId}"
                        ${!isEligible ? 'disabled aria-disabled="true"' : ''}
                        role="menuitem">
                    ${logo}
                    <div class="hyrr-company-switcher-item-info">
                        <div class="hyrr-company-switcher-item-name">${name}</div>
                        <div class="hyrr-company-switcher-item-meta">
                            <span>${role}</span>
                            ${dept ? `<span>&bull; ${dept}</span>` : ''}
                        </div>
                    </div>
                    ${statusBadge}
                    ${isCurrent ? `
                        <svg class="hyrr-company-switcher-active-check" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                            <polyline points="20 6 9 17 4 12"></polyline>
                        </svg>
                    ` : ''}
                </button>
            </li>
        `;
    }).join('');
}

function setupSwitcherEvents(switcherEl) {
    const trigger = switcherEl.querySelector('#hyrr-company-switcher-trigger');
    const dropdown = switcherEl.querySelector('#hyrr-company-switcher-dropdown');

    if (!trigger) return;

    // Toggle dropdown
    trigger.addEventListener('click', (e) => {
        e.stopPropagation();
        if (isSwitching) return;
        const isOpen = switcherEl.classList.contains('is-open');
        if (isOpen) {
            closeDropdown(switcherEl);
        } else {
            openDropdown(switcherEl);
        }
    });

    // Handle item selection
    switcherEl.addEventListener('click', async (e) => {
        const itemBtn = e.target.closest('.hyrr-company-switcher-item');
        if (!itemBtn || itemBtn.disabled || isSwitching) return;

        const targetCompanyId = parseInt(itemBtn.getAttribute('data-company-id'), 10);
        if (!targetCompanyId || targetCompanyId === activeContext.companyId) {
            closeDropdown(switcherEl);
            return;
        }

        await executeCompanySwitch(targetCompanyId, switcherEl);
    });

    // Close on click outside
    document.addEventListener('click', (e) => {
        if (!switcherEl.contains(e.target)) {
            closeDropdown(switcherEl);
        }
    });

    // Close on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && switcherEl.classList.contains('is-open')) {
            closeDropdown(switcherEl);
            trigger.focus();
        }
    });
}

function openDropdown(switcherEl) {
    switcherEl.classList.add('is-open');
    const trigger = switcherEl.querySelector('#hyrr-company-switcher-trigger');
    if (trigger) trigger.setAttribute('aria-expanded', 'true');
}

function closeDropdown(switcherEl) {
    switcherEl.classList.remove('is-open');
    const trigger = switcherEl.querySelector('#hyrr-company-switcher-trigger');
    if (trigger) trigger.setAttribute('aria-expanded', 'false');
}

async function executeCompanySwitch(targetCompanyId, switcherEl) {
    isSwitching = true;
    closeDropdown(switcherEl);

    const trigger = switcherEl.querySelector('#hyrr-company-switcher-trigger');
    const nameEl = switcherEl.querySelector('#hyrr-active-company-name');
    const prevText = nameEl ? nameEl.textContent : '';

    if (nameEl) {
        nameEl.innerHTML = `<span class="hyrr-company-switcher-spinner"></span> Switching...`;
    }

    try {
        const res = await apiClient.request('/api/company/active-context', {
            method: 'PUT',
            body: { companyId: targetCompanyId }
        });

        if (res && res.data && res.data.companyId) {
            const newContext = res.data;
            storage.setActiveCompanyId(newContext.companyId);
            if (newContext.companyName) {
                localStorage.setItem('current_company_name', newContext.companyName);
                localStorage.setItem('company_name', newContext.companyName);
            }
            if (newContext.role) {
                localStorage.setItem('current_company_role', newContext.role);
            }

            // Dispatch global event so listeners can react
            window.dispatchEvent(new CustomEvent('company:switched', {
                detail: {
                    companyId: newContext.companyId,
                    companyName: newContext.companyName,
                    role: newContext.role
                }
            }));

            // Clean page reload to guarantee complete isolation without stale cached state
            window.location.reload();
        } else {
            throw new Error('Invalid response received from context switch');
        }
    } catch (err) {
        console.error('Failed to switch company context:', err);
        isSwitching = false;
        if (nameEl) nameEl.textContent = prevText;
        alert(err.message || 'Unable to switch company. Please verify your membership access.');
    }
}

function renderErrorState(container) {
    container.innerHTML = `
        <div class="hyrr-company-switcher">
            <div class="hyrr-company-switcher-btn" style="cursor: default; color: #DC2626;" title="Context Error">
                <span class="hyrr-company-switcher-monogram" style="background: #F87171;">!</span>
                <span class="hyrr-company-switcher-name">Company Error</span>
            </div>
        </div>
    `;
}

function getMonogram(name) {
    if (!name) return 'CO';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return name.slice(0, 2).toUpperCase();
}

function formatRoleName(role) {
    if (!role) return '';
    return role.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, l => l.toUpperCase());
}

function escapeHtml(str) {
    if (!str) return '';
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
}
