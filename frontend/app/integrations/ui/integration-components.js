/**
 * HirrApp Integration Platform — Shared Reusable Component Architecture
 * Module 04: Shared Integration UI Architecture
 * 
 * Accessible, framework-agnostic, responsive UI components for integrations.
 */

// Escape helper to prevent XSS injection
export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

/**
 * 1. IntegrationStatusBadge
 * Consistent, accessible visual indicators for all supported lifecycle states.
 */
export function renderStatusBadge(status, statusMessage = '', options = {}) {
    const validStates = [
        'NOT_CONFIGURED',
        'CONFIGURING',
        'PENDING_AUTHORIZATION',
        'CONNECTED',
        'DEGRADED',
        'DISABLED',
        'DISCONNECTED',
        'DECOMMISSIONED',
        'ERROR'
    ];
    const safeStatus = validStates.includes(status) ? status : 'NOT_CONFIGURED';
    const displayLabel = safeStatus.replace(/_/g, ' ');
    const titleAttr = statusMessage ? ` title="${escapeHtml(statusMessage)}"` : '';

    return `
        <span class="ir-badge ir-badge-status-${safeStatus}" role="status" aria-label="Status: ${displayLabel}"${titleAttr}>
            <span class="ir-badge-dot" aria-hidden="true"></span>
            <span>${escapeHtml(displayLabel)}</span>
        </span>
    `.trim();
}

/**
 * 2. IntegrationOwnershipBadge
 * Accessible tenant boundary indicators (PLATFORM, COMPANY, PERSONAL_USER, SYSTEM).
 */
export function renderOwnershipBadge(scope, ownerDisplay = '', options = {}) {
    const validScopes = ['PLATFORM', 'COMPANY', 'PERSONAL_USER', 'SYSTEM'];
    const safeScope = validScopes.includes(scope) ? scope : 'SYSTEM';

    let icon = '';
    let label = safeScope;

    switch (safeScope) {
        case 'PLATFORM':
            icon = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>';
            label = 'Platform-Wide';
            break;
        case 'COMPANY':
            icon = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 21h18M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16"/></svg>';
            label = ownerDisplay || 'Company Tenant';
            break;
        case 'PERSONAL_USER':
            icon = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>';
            label = ownerDisplay || 'Personal Account';
            break;
        case 'SYSTEM':
            icon = '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="8" rx="2"/><rect x="2" y="14" width="20" height="8" rx="2"/></svg>';
            label = 'System Built-In';
            break;
    }

    return `
        <span class="ir-badge ir-badge-scope-${safeScope}" title="Scope: ${safeScope} (${escapeHtml(label)})">
            ${icon}
            <span>${escapeHtml(label)}</span>
        </span>
    `.trim();
}

/**
 * 2.1 IntegrationCapabilitiesChips
 * Accessible tags rendering supported provider capabilities.
 */
export function renderCapabilitiesChips(capabilities = []) {
    if (!capabilities || !capabilities.length) return '';
    return capabilities.map(c => `
        <span class="ir-badge ir-badge-capability" style="background:#EFF6FF; color:#1D4ED8; border:1px solid #BFDBFE; font-size:0.7rem;">
            ${escapeHtml(String(c).replace(/_/g, ' '))}
        </span>
    `).join(' ');
}

/**
 * 3. IntegrationCard
 * Reusable card representing an integration instance.
 */
export function renderInstanceCard(instance, options = {}) {
    const { canManage = true } = options;
    const statusBadge = renderStatusBadge(instance.status, instance.statusMessage);
    const scopeBadge = renderOwnershipBadge(instance.scope, instance.companyName || instance.userName);

    const dateFormatted = instance.updatedAt ? new Date(instance.updatedAt).toLocaleDateString(undefined, {
        month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
    }) : 'Recently';

    return `
        <article class="ir-card ir-instance-card" data-instance-id="${instance.id}">
            <div>
                <div class="ir-card-header">
                    <div class="ir-card-title-group">
                        <div class="ir-card-icon" aria-hidden="true">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="20" rx="4"></rect><path d="M7 12h10M12 7v10"></path></svg>
                        </div>
                        <div>
                            <h3 class="ir-card-name">${escapeHtml(instance.name)}</h3>
                            <div class="ir-card-key">${escapeHtml(instance.instanceKey)}</div>
                        </div>
                    </div>
                    ${statusBadge}
                </div>

                <div class="ir-card-body">
                    <p class="ir-card-desc">Provider: <strong>${escapeHtml(instance.providerName || instance.providerId)}</strong></p>
                    <div class="ir-card-meta-list">
                        <div class="ir-card-meta-item">
                            <span>Ownership:</span>
                            ${scopeBadge}
                        </div>
                        <div class="ir-card-meta-item">
                            <span>Last Updated:</span>
                            <span>${escapeHtml(dateFormatted)}</span>
                        </div>
                        ${instance.statusMessage ? `
                            <div class="ir-card-meta-item" style="color:var(--ir-text-muted); font-size:0.75rem;">
                                <span>Note:</span>
                                <em>${escapeHtml(instance.statusMessage)}</em>
                            </div>
                        ` : ''}
                    </div>
                </div>
            </div>

            <div class="ir-card-footer">
                <div style="display:flex; gap:6px;">
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-inspect-owner btn-inspect-instance" data-id="${instance.id}" aria-label="View details and manage lifecycle for ${escapeHtml(instance.name)}">
                        Details
                    </button>
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-view-trail" data-id="${instance.id}" aria-label="View activity audit trail for ${escapeHtml(instance.name)}">
                        Trail
                    </button>
                </div>
                ${canManage ? `
                    <div style="display:flex; gap:6px;">
                        <button type="button" class="ir-btn ir-btn-primary ir-btn-sm btn-manage-state" data-id="${instance.id}" aria-label="Change lifecycle status for ${escapeHtml(instance.name)}">
                            State &rarr;
                        </button>
                        <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-delete-instance" data-id="${instance.id}" aria-label="Delete ${escapeHtml(instance.name)}">
                            &times;
                        </button>
                    </div>
                ` : ''}
            </div>
        </article>
    `.trim();
}

/**
 * 4. IntegrationProviderCard
 * Reusable card representing an integration provider in the catalog (Module 05).
 * Honestly displays connection availability, lifecycle warnings, and detail triggers.
 */
export function renderProviderCard(provider, options = {}) {
    const scopesBadges = (provider.supportedScopes || []).map(s => renderOwnershipBadge(s)).join(' ');
    const authTypeBadge = `<span class="ir-badge" style="background:#F3F4F6; color:#374151; border:1px solid #E5E7EB;">${escapeHtml(provider.authType || '')}</span>`;

    // Honest connection status indicator
    let connectionBadge = '';
    if (provider.connectionSupported) {
        connectionBadge = `<span class="ir-badge" style="background:var(--ir-success-light); color:var(--ir-success-hover); border:1px solid var(--ir-success-border);">&#9679; Ready to Connect</span>`;
    } else {
        connectionBadge = `<span class="ir-badge" style="background:#F1F5F9; color:#64748B; border:1px solid #CBD5E1;">Catalog Reference &bull; Adapter Planned</span>`;
    }

    // Lifecycle status badge if not standard ACTIVE
    let lifecycleWarning = '';
    const status = (provider.status || 'ACTIVE').toUpperCase();
    if (status === 'DEPRECATED') {
        lifecycleWarning = `<div style="background:#FFFBEB; border:1px solid #FDE68A; color:#B45309; padding:4px 8px; border-radius:var(--ir-radius-sm); font-size:0.73rem; margin-top:8px;">&#9888;&#65039; Deprecated: Not recommended for new connections</div>`;
    } else if (status === 'DRAFT') {
        lifecycleWarning = `<div style="background:#F5F3FF; border:1px solid #DDD6FE; color:#6D28D9; padding:4px 8px; border-radius:var(--ir-radius-sm); font-size:0.73rem; margin-top:8px;">&#128221; Draft: Platform Admin preview only</div>`;
    } else if (status === 'DISABLED') {
        lifecycleWarning = `<div style="background:#FEF2F2; border:1px solid #FECACA; color:#DC2626; padding:4px 8px; border-radius:var(--ir-radius-sm); font-size:0.73rem; margin-top:8px;">&#128683; Disabled: Unavailable for new connections</div>`;
    }

    const key = provider.providerKey || provider.providerId;

    return `
        <article class="ir-card ir-provider-card" data-provider-id="${escapeHtml(key)}">
            <div>
                <div class="ir-card-header">
                    <div class="ir-card-title-group">
                        <div class="ir-card-icon" style="background:var(--ir-primary-light); color:var(--ir-primary);" aria-hidden="true">
                            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>
                        </div>
                        <div>
                            <div style="font-size:0.75rem; font-weight:700; color:var(--ir-primary); text-transform:uppercase;">${escapeHtml(provider.category || '')}</div>
                            <h3 class="ir-card-name">${escapeHtml(provider.name)}</h3>
                            <div style="font-size:0.72rem; color:var(--ir-text-muted); font-family:var(--ir-font-mono);">${escapeHtml(key)}</div>
                        </div>
                    </div>
                </div>

                <div class="ir-card-body">
                    <p class="ir-card-desc">${escapeHtml(provider.description || '')}</p>
                    <div style="display:flex; flex-wrap:wrap; gap:6px; margin-top:10px;">
                        ${connectionBadge}
                        ${authTypeBadge}
                        ${scopesBadges}
                    </div>
                    ${lifecycleWarning}
                </div>
            </div>

            <div class="ir-card-footer" style="display:flex; justify-content:space-between; align-items:center;">
                <div style="display:flex; gap:6px; align-items:center;">
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-provider-details" data-provider-id="${escapeHtml(key)}">
                        Details
                    </button>
                    ${provider.docsUrl ? `
                        <a href="${escapeHtml(provider.docsUrl)}" target="_blank" rel="noopener noreferrer" class="ir-btn ir-btn-secondary ir-btn-sm" style="text-decoration:none;">
                            Docs &nearr;
                        </a>
                    ` : ''}
                </div>
                <div style="display:flex; gap:6px;">
                    ${options.canManageCatalog ? `
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-edit-provider" data-provider-id="${escapeHtml(key)}" title="Edit registry definition">
                            Edit
                        </button>
                    ` : ''}
                    <button type="button" class="ir-btn ir-btn-primary ir-btn-sm btn-configure-provider" data-provider-id="${escapeHtml(key)}" data-provider-name="${escapeHtml(provider.name)}">
                        Configure
                    </button>
                </div>
            </div>
        </article>
    `.trim();
}

/**
 * 5. IntegrationEmptyState
 * Accessible empty state component.
 */
export function renderEmptyState({
    title = 'No Integrations Found',
    description = 'No integrations match the current criteria or have been registered yet.',
    actionText = null,
    actionId = null
} = {}) {
    return `
        <div class="ir-empty-state" role="status">
            <div class="ir-empty-icon" aria-hidden="true">
                <svg width="44" height="44" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="2" y="2" width="20" height="20" rx="4"/><path d="M8 12h8M12 8v8"/></svg>
            </div>
            <h3 class="ir-empty-title">${escapeHtml(title)}</h3>
            <p class="ir-empty-desc">${escapeHtml(description)}</p>
            ${actionText ? `
                <button type="button" class="ir-btn ir-btn-primary" ${actionId ? `id="${escapeHtml(actionId)}"` : ''}>
                    ${escapeHtml(actionText)}
                </button>
            ` : ''}
        </div>
    `.trim();
}

/**
 * 6. IntegrationLoadingState
 * Accessible skeleton loader cards or rows.
 */
export function renderLoadingSkeleton({ type = 'cards', count = 3 } = {}) {
    if (type === 'table') {
        const rows = Array.from({ length: count }).map(() => `
            <tr>
                <td colspan="7">
                    <div class="ir-loading-skeleton" style="height:28px; width:100%;"></div>
                </td>
            </tr>
        `).join('');
        return rows;
    }

    const cards = Array.from({ length: count }).map(() => `
        <div class="ir-card" aria-busy="true" aria-label="Loading content...">
            <div style="display:flex; gap:12px; align-items:center; margin-bottom:16px;">
                <div class="ir-loading-skeleton" style="width:40px; height:40px; border-radius:var(--ir-radius-sm);"></div>
                <div style="flex:1;">
                    <div class="ir-loading-skeleton" style="height:16px; width:60%; margin-bottom:6px;"></div>
                    <div class="ir-loading-skeleton" style="height:12px; width:40%;"></div>
                </div>
            </div>
            <div class="ir-loading-skeleton" style="height:36px; width:100%; margin-bottom:16px;"></div>
            <div style="display:flex; justify-content:space-between;">
                <div class="ir-loading-skeleton" style="height:28px; width:80px;"></div>
                <div class="ir-loading-skeleton" style="height:28px; width:80px;"></div>
            </div>
        </div>
    `).join('');

    return cards;
}

/**
 * 7. IntegrationErrorState
 * Safe accessible alert banner with retry trigger.
 */
export function renderErrorState({
    title = 'Failed to load integration data',
    message = 'An unexpected error occurred while communicating with the integration service.',
    retryActionId = 'btnRetryLoad'
} = {}) {
    return `
        <div class="ir-error-state" role="alert" aria-live="assertive">
            <div class="ir-error-content">
                <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <div>
                    <strong>${escapeHtml(title)}:</strong>
                    <span>${escapeHtml(message)}</span>
                </div>
            </div>
            <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" id="${escapeHtml(retryActionId)}">
                Retry
            </button>
        </div>
    `.trim();
}

/**
 * 8. IntegrationPageHeader
 * Consistent header with breadcrumb and authorized actions.
 */
export function renderPageHeader({
    title = 'Integrations',
    subtitle = 'Connect and manage third-party services, APIs, and webhooks.',
    role = 'USER',
    companyName = ''
} = {}) {
    return `
        <div class="ir-page-header">
            <div>
                <div class="ir-page-title-row">
                    <h1 class="ir-page-title">${escapeHtml(title)}</h1>
                    <span class="ir-badge ir-badge-scope-PLATFORM" style="font-size:0.75rem;">${escapeHtml(role)}</span>
                    ${companyName ? `<span class="ir-badge ir-badge-scope-COMPANY" style="font-size:0.75rem;">${escapeHtml(companyName)}</span>` : ''}
                </div>
                <p class="ir-page-subtitle">${escapeHtml(subtitle)}</p>
            </div>
        </div>
    `.trim();
}

/**
 * 9. IntegrationPagination
 * Accessible pagination controller.
 */
export function renderPagination({
    currentPage = 1,
    totalPages = 1,
    totalItems = 0,
    pageSize = 10
} = {}) {
    const startItem = totalItems === 0 ? 0 : (currentPage - 1) * pageSize + 1;
    const endItem = Math.min(currentPage * pageSize, totalItems);

    return `
        <nav class="ir-pagination" aria-label="Integration instances pagination">
            <span>Showing ${startItem}&ndash;${endItem} of ${totalItems} items</span>
            <div class="ir-pagination-btns">
                <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" id="btnPagePrev" ${currentPage <= 1 ? 'disabled' : ''} aria-label="Previous Page">
                    &larr; Prev
                </button>
                <span style="display:inline-flex; align-items:center; padding:0 8px; font-weight:600;">
                    Page ${currentPage} of ${Math.max(totalPages, 1)}
                </span>
                <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" id="btnPageNext" ${currentPage >= totalPages ? 'disabled' : ''} aria-label="Next Page">
                    Next &rarr;
                </button>
            </div>
        </nav>
    `.trim();
}

/**
 * 10. ConfirmationDialog (Accessible Promise-based modal confirmation)
 */
export class ConfirmationDialog {
    static confirm({
        title = 'Confirm Action',
        message = 'Are you sure you want to proceed with this operation?',
        confirmText = 'Confirm',
        cancelText = 'Cancel',
        isDangerous = false
    } = {}) {
        return new Promise((resolve) => {
            const backdrop = document.createElement('div');
            backdrop.className = 'ir-modal-backdrop open';
            backdrop.setAttribute('role', 'dialog');
            backdrop.setAttribute('aria-modal', 'true');
            backdrop.setAttribute('aria-labelledby', 'confirmDialogTitle');

            backdrop.innerHTML = `
                <div class="ir-modal" style="max-width:440px;">
                    <div class="ir-modal-header">
                        <h3 class="ir-modal-title" id="confirmDialogTitle">${escapeHtml(title)}</h3>
                        <button type="button" class="ir-modal-close" id="btnConfirmClose" aria-label="Close dialog">&times;</button>
                    </div>
                    <div class="ir-modal-body">
                        <p style="color:var(--ir-text-secondary); font-size:0.9rem; line-height:1.5;">${escapeHtml(message)}</p>
                    </div>
                    <div class="ir-modal-footer">
                        <button type="button" class="ir-btn ir-btn-secondary" id="btnConfirmCancel">${escapeHtml(cancelText)}</button>
                        <button type="button" class="ir-btn ${isDangerous ? 'ir-btn-danger' : 'ir-btn-primary'}" id="btnConfirmOk">${escapeHtml(confirmText)}</button>
                    </div>
                </div>
            `;

            document.body.appendChild(backdrop);

            const okBtn = backdrop.querySelector('#btnConfirmOk');
            const cancelBtn = backdrop.querySelector('#btnConfirmCancel');
            const closeBtn = backdrop.querySelector('#btnConfirmClose');

            const cleanup = (result) => {
                window.removeEventListener('keydown', handleKey);
                backdrop.remove();
                resolve(result);
            };

            const handleKey = (e) => {
                if (e.key === 'Escape') cleanup(false);
            };

            window.addEventListener('keydown', handleKey);
            okBtn.addEventListener('click', () => cleanup(true));
            cancelBtn.addEventListener('click', () => cleanup(false));
            closeBtn.addEventListener('click', () => cleanup(false));
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) cleanup(false);
            });

            okBtn.focus();
        });
    }
}

/**
 * 11. PermissionGate
 * Client-side presentation helper checking authorization capabilities.
 */
export const PermissionGate = {
    canManage(userContext, instanceScope, companyId) {
        if (!userContext) return false;
        if (userContext.isPlatformAdmin) return true;

        if (instanceScope === 'COMPANY') {
            const isCompanyAdmin = ['COMPANY_OWNER', 'COMPANY_ADMIN'].includes(userContext.role);
            return isCompanyAdmin && (userContext.companyId === companyId || !companyId);
        }

        if (instanceScope === 'PERSONAL_USER') {
            return true;
        }

        return false;
    },

    canTransfer(userContext, instanceScope) {
        if (!userContext) return false;
        if (userContext.isPlatformAdmin) return true;
        if (instanceScope === 'COMPANY' && ['COMPANY_OWNER', 'COMPANY_ADMIN'].includes(userContext.role)) {
            return true;
        }
        if (instanceScope === 'PERSONAL_USER') {
            return true;
        }
        return false;
    }
};

/**
 * 12. Toast Notifications
 */
export function showToast(message, type = 'info', duration = 4000) {
    let container = document.getElementById('toastContainer');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toastContainer';
        container.className = 'ir-toast-container';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = 'ir-toast';
    toast.setAttribute('role', 'status');
    toast.setAttribute('aria-live', 'polite');

    if (type === 'danger') {
        toast.style.backgroundColor = '#991B1B';
    } else if (type === 'success') {
        toast.style.backgroundColor = '#065F46';
    }

    toast.innerHTML = `<span>${escapeHtml(message)}</span>`;
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.25s ease';
        setTimeout(() => toast.remove(), 250);
    }, duration);
}

/**
 * 13. Credential Status Badge (Module 09)
 */
export function renderCredentialStatusBadge(status) {
    if (!status) {
        return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">NO CREDENTIALS</span>`;
    }
    const s = String(status).toUpperCase();
    switch (s) {
        case 'ACTIVE':
            return `<span class="ir-badge" style="background:#ECFDF5; color:#065F46; border:1px solid #A7F3D0;" role="status">&#128274; ACTIVE</span>`;
        case 'EXPIRED':
            return `<span class="ir-badge" style="background:#FFFBEB; color:#92400E; border:1px solid #FDE68A;" role="status">&#9888;&#65039; EXPIRED</span>`;
        case 'REVOKED':
            return `<span class="ir-badge" style="background:#FEF2F2; color:#991B1B; border:1px solid #FECACA;" role="status">&#128683; REVOKED</span>`;
        case 'INVALID':
            return `<span class="ir-badge" style="background:#FEF2F2; color:#B91C1C; border:1px solid #FCA5A5;" role="status">&#10060; INVALID</span>`;
        case 'ROTATION_REQUIRED':
            return `<span class="ir-badge" style="background:#EFF6FF; color:#1E40AF; border:1px solid #BFDBFE;" role="status">&#8635; ROTATE NEEDED</span>`;
        default:
            return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">${escapeHtml(s)}</span>`;
    }
}

/**
 * 14. Secure Credential Vault Card Component (Module 09)
 */
export function renderCredentialVaultCard(metadata, options = {}) {
    if (!metadata || !metadata.present) {
        return `
            <div class="ir-kpi-card" style="margin-bottom:0; background:#F8FAFC;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <span class="ir-kpi-title" style="font-weight:700;">&#128274; Vault Credentials</span>
                    ${renderCredentialStatusBadge(null)}
                </div>
                <p style="font-size:0.82rem; color:var(--ir-text-muted); margin:8px 0 0 0;">
                    No credentials stored in the vault for this connection.
                </p>
            </div>
        `;
    }

    const typeDesc = escapeHtml(metadata.credentialType || 'CREDENTIAL');
    const keyVer = escapeHtml(metadata.keyVersion || 'v1');
    const rotatedAt = metadata.lastRotatedAt ? new Date(metadata.lastRotatedAt).toLocaleString() : 'Never';
    const expiresAt = metadata.expiresAt ? new Date(metadata.expiresAt).toLocaleString() : 'No expiration';

    return `
        <div class="ir-kpi-card" style="margin-bottom:0; background:#F8FAFC; border:1px solid var(--ir-border);">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                <div style="display:flex; align-items:center; gap:8px;">
                    <span style="font-size:1.1rem;" aria-hidden="true">&#128274;</span>
                    <strong style="font-size:0.88rem; color:var(--ir-text-primary);">Secure Credential Vault</strong>
                </div>
                ${renderCredentialStatusBadge(metadata.status)}
            </div>
            <div style="font-size:0.8rem; line-height:1.6; color:var(--ir-text-secondary);">
                <div>Type: <strong>${typeDesc}</strong></div>
                <div>Encryption: <span class="ir-badge" style="background:#EEF2FF; color:#4338CA; font-size:0.72rem;">AES-256-GCM (${keyVer})</span></div>
                <div>Last Rotated: <span>${rotatedAt}</span></div>
                <div>Expires: <span>${expiresAt}</span></div>
            </div>
            <div style="margin-top:10px; font-size:0.72rem; color:var(--ir-text-muted); border-top:1px solid var(--ir-border); pt:6px;">
                &#128737;&#65039; Stored with AAD envelope binding. Zero plaintext persisted in database.
            </div>
        </div>
    `;
}

/**
 * 15. External Account Status Badge (Module 10)
 */
export function renderExternalAccountStatusBadge(status) {
    if (!status) {
        return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">NOT CONNECTED</span>`;
    }
    const s = String(status).toUpperCase();
    switch (s) {
        case 'CONNECTED':
            return `<span class="ir-badge" style="background:#ECFDF5; color:#065F46; border:1px solid #A7F3D0;" role="status">&#10003; CONNECTED</span>`;
        case 'REAUTHORIZATION_REQUIRED':
            return `<span class="ir-badge" style="background:#FFFBEB; color:#92400E; border:1px solid #FDE68A;" role="status">&#9888;&#65039; REAUTH REQUIRED</span>`;
        case 'DISCONNECTED':
            return `<span class="ir-badge" style="background:#F1F5F9; color:#475569; border:1px solid #CBD5E1;" role="status">&#9898; DISCONNECTED</span>`;
        case 'REVOKED':
            return `<span class="ir-badge" style="background:#FEF2F2; color:#991B1B; border:1px solid #FECACA;" role="status">&#128683; REVOKED</span>`;
        default:
            return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">${escapeHtml(s)}</span>`;
    }
}

/**
 * 16. External Account Connection Card Component (Module 10)
 */
export function renderExternalAccountCard(account, options = {}) {
    if (!account || !account.externalAccountId) {
        return `
            <div class="ir-kpi-card" style="margin-bottom:0; background:#F8FAFC;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <span class="ir-kpi-title" style="font-weight:700;">&#128279; External OAuth Account</span>
                    ${renderExternalAccountStatusBadge(null)}
                </div>
                <p style="font-size:0.82rem; color:var(--ir-text-muted); margin:8px 0 0 0;">
                    No third-party OAuth account connected.
                </p>
            </div>
        `;
    }

    const displayName = escapeHtml(account.displayName || 'Connected Account');
    const email = account.email ? escapeHtml(account.email) : 'No email provided';
    const scopes = escapeHtml(account.grantedScopes || 'default');
    const connectedAt = account.connectedAt ? new Date(account.connectedAt).toLocaleString() : 'N/A';
    const expiresAt = account.tokenExpiresAt ? new Date(account.tokenExpiresAt).toLocaleString() : 'No expiration';

    return `
        <div class="ir-kpi-card" style="margin-bottom:0; background:#F8FAFC; border:1px solid var(--ir-border);">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                <div style="display:flex; align-items:center; gap:8px;">
                    <span style="font-size:1.1rem;" aria-hidden="true">&#128279;</span>
                    <strong style="font-size:0.88rem; color:var(--ir-text-primary);">${displayName}</strong>
                </div>
                ${renderExternalAccountStatusBadge(account.status)}
            </div>
            <div style="font-size:0.8rem; line-height:1.6; color:var(--ir-text-secondary);">
                <div>Email: <strong>${email}</strong></div>
                <div>Account ID: <code style="font-size:0.75rem; background:#E2E8F0; padding:1px 4px; border-radius:3px;">${escapeHtml(account.externalAccountId)}</code></div>
                <div>Granted Scopes: <span style="font-size:0.75rem; color:#475569;">${scopes}</span></div>
                <div>Connected: <span>${connectedAt}</span></div>
                <div>Access Token Expires: <span>${expiresAt}</span></div>
            </div>
            <div style="margin-top:10px; font-size:0.72rem; color:var(--ir-text-muted); border-top:1px solid var(--ir-border); pt:6px;">
                &#128274; OAuth tokens secured in AES-256-GCM Credential Vault.
            </div>
        </div>
    `;
}

/**
 * 17. API Key Status Badge (Module 11)
 */
export function renderApiKeyStatusBadge(status) {
    if (!status) {
        return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">UNKNOWN</span>`;
    }
    const s = String(status).toUpperCase();
    switch (s) {
        case 'ACTIVE':
            return `<span class="ir-badge" style="background:#ECFDF5; color:#065F46; border:1px solid #A7F3D0;" role="status">&#128273; ACTIVE</span>`;
        case 'EXPIRED':
            return `<span class="ir-badge" style="background:#FFFBEB; color:#92400E; border:1px solid #FDE68A;" role="status">&#9888;&#65039; EXPIRED</span>`;
        case 'REVOKED':
            return `<span class="ir-badge" style="background:#FEF2F2; color:#991B1B; border:1px solid #FECACA;" role="status">&#128683; REVOKED</span>`;
        default:
            return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">${escapeHtml(s)}</span>`;
    }
}

/**
 * 18. API Key Card Component (Module 11)
 */
export function renderApiKeyCard(key, options = {}) {
    if (!key) return '';

    const name = escapeHtml(key.name || 'API Key');
    const keyId = escapeHtml(key.keyIdentifier || '-');
    const prefix = escapeHtml(key.keyPrefix || 'hyrr');
    const scope = escapeHtml(key.ownershipScope || 'PLATFORM');
    const env = escapeHtml(key.environment || 'live');
    const rateLimit = key.rateLimitPerMinute ? `${key.rateLimitPerMinute} req/min` : 'Unlimited';
    const createdAt = key.createdAt ? new Date(key.createdAt).toLocaleDateString() : 'N/A';
    const lastUsed = key.lastUsedAt ? new Date(key.lastUsedAt).toLocaleString() : 'Never';
    const expiresAt = key.expiresAt ? new Date(key.expiresAt).toLocaleDateString() : 'Never expires';

    const scopesArray = Array.isArray(key.scopes) ? key.scopes : (key.scopes ? Array.from(key.scopes) : []);
    const scopesList = scopesArray.map(s => `<span class="ir-badge" style="background:#EEF2FF; color:#4338CA; font-size:0.7rem;">${escapeHtml(s)}</span>`).join(' ') || '<span style="color:var(--ir-text-muted); font-size:0.75rem;">None</span>';

    const isRevoked = key.status === 'REVOKED';

    return `
        <div class="ir-card" style="border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:16px; background:var(--ir-surface);">
            <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:12px;">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h4 style="font-size:0.95rem; font-weight:700; color:var(--ir-text-primary); margin:0;">${name}</h4>
                        <span class="ir-badge" style="background:#F1F5F9; color:#475569; font-size:0.7rem; text-transform:uppercase;">${env}</span>
                    </div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted); font-family:var(--ir-font-mono); margin-top:3px;">
                        ${prefix}_${keyId}_&bull;&bull;&bull;&bull;&bull;&bull;&bull;&bull;
                    </div>
                </div>
                ${renderApiKeyStatusBadge(key.status)}
            </div>

            <div style="font-size:0.8rem; line-height:1.6; color:var(--ir-text-secondary); margin-bottom:12px;">
                <div>Scope: <strong>${scope}</strong></div>
                <div>Rate Limit: <span>${rateLimit}</span></div>
                <div>Last Used: <span>${lastUsed}</span></div>
                <div>Expires: <span>${expiresAt}</span></div>
                <div>Created: <span>${createdAt}</span> by <em>${escapeHtml(key.createdBy || 'User')}</em></div>
            </div>

            <div style="margin-bottom:14px;">
                <span style="font-size:0.75rem; color:var(--ir-text-muted); display:block; margin-bottom:4px;">Granted Scopes:</span>
                <div style="display:flex; flex-wrap:wrap; gap:4px;">
                    ${scopesList}
                </div>
            </div>

            <div style="display:flex; justify-content:flex-end; gap:8px; border-top:1px solid var(--ir-border); padding-top:12px;">
                ${!isRevoked ? `
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-rotate-api-key" data-id="${key.id}" data-name="${name}">
                        &#8635; Rotate
                    </button>
                    <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-revoke-api-key" data-id="${key.id}" data-name="${name}">
                        &#128683; Revoke
                    </button>
                ` : `
                    <span style="font-size:0.75rem; color:var(--ir-danger); font-style:italic;">Revoked on ${key.revokedAt ? new Date(key.revokedAt).toLocaleDateString() : 'N/A'}</span>
                `}
            </div>
        </div>
    `;
}

/**
 * 19. Role Integration Permission Card Component (Module 12)
 */
export function renderRolePermissionCard(roleConfig, allDefinitions = []) {
    if (!roleConfig) return '';

    const roleName = escapeHtml(roleConfig.role || 'ROLE');
    const roleDisplay = escapeHtml(roleConfig.roleDisplayName || roleName);
    const isConfigurable = Boolean(roleConfig.configurable);
    const isPlatform = Boolean(roleConfig.platformRole);
    const memberCount = roleConfig.memberCount || 0;
    const permissions = Array.isArray(roleConfig.permissions) ? roleConfig.permissions : (roleConfig.permissions ? Array.from(roleConfig.permissions) : []);

    const badges = permissions.map(p => {
        const pStr = escapeHtml(typeof p === 'string' ? p : p.name);
        return `<span class="ir-badge" style="background:#F0FDF4; color:#166534; border:1px solid #BBF7D0; font-size:0.72rem;">&#10003; ${pStr}</span>`;
    }).join(' ') || '<span style="color:var(--ir-text-muted); font-size:0.75rem; font-style:italic;">No integration permissions assigned</span>';

    return `
        <div class="ir-card" style="border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:16px; background:var(--ir-surface);">
            <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:10px;">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h4 style="font-size:0.95rem; font-weight:700; color:var(--ir-text-primary); margin:0;">${roleDisplay}</h4>
                        ${isPlatform ? '<span class="ir-badge" style="background:#FEF3C7; color:#92400E; font-size:0.7rem;">PLATFORM</span>' : '<span class="ir-badge" style="background:#E0E7FF; color:#3730A3; font-size:0.7rem;">COMPANY</span>'}
                    </div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted); margin-top:2px;">
                        Role Code: <code>${roleName}</code> &bull; ${memberCount} Active Team Member(s)
                    </div>
                </div>
                ${isConfigurable ? `
                    <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-edit-role-permissions" data-role="${roleName}" data-name="${roleDisplay}">
                        &#9881; Configure Permissions
                    </button>
                ` : `
                    <span class="ir-badge" style="background:#F1F5F9; color:#475569; font-size:0.7rem;">IMMUTABLE ROOT</span>
                `}
            </div>

            <div style="margin-top:12px;">
                <span style="font-size:0.75rem; font-weight:600; color:var(--ir-text-secondary); display:block; margin-bottom:6px;">
                    Assigned Integration Permissions (${permissions.length}):
                </span>
                <div style="display:flex; flex-wrap:wrap; gap:4px;">
                    ${badges}
                </div>
            </div>
        </div>
    `;
}

/**
 * 20. Consent Status Badge (Module 13)
 */
export function renderConsentStatusBadge(status, providerAuthStatus) {
    if (!status) {
        return `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">NO CONSENT</span>`;
    }
    const s = String(status).toUpperCase();
    let badgeHtml = '';
    switch (s) {
        case 'APPROVED':
            badgeHtml = `<span class="ir-badge" style="background:#ECFDF5; color:#065F46; border:1px solid #A7F3D0;" role="status">&#10003; APPROVED</span>`;
            break;
        case 'PENDING':
            badgeHtml = `<span class="ir-badge" style="background:#FFFBEB; color:#92400E; border:1px solid #FDE68A;" role="status">&#9203; PENDING REVIEW</span>`;
            break;
        case 'REJECTED':
            badgeHtml = `<span class="ir-badge" style="background:#FEF2F2; color:#991B1B; border:1px solid #FECACA;" role="status">&#10007; REJECTED</span>`;
            break;
        case 'EXPIRED':
            badgeHtml = `<span class="ir-badge" style="background:#F1F5F9; color:#64748B; border:1px solid #CBD5E1;" role="status">&#9200; EXPIRED</span>`;
            break;
        case 'REVOKED':
            badgeHtml = `<span class="ir-badge" style="background:#FEF2F2; color:#B91C1C; border:1px solid #FCA5A5;" role="status">&#128683; REVOKED</span>`;
            break;
        default:
            badgeHtml = `<span class="ir-badge" style="background:#F1F5F9; color:#475569;" role="status">${escapeHtml(s)}</span>`;
    }

    if (providerAuthStatus) {
        const pas = String(providerAuthStatus).toUpperCase();
        if (pas === 'VERIFIED') {
            badgeHtml += ` <span class="ir-badge" style="background:#F0FDF4; color:#15803D; font-size:0.68rem;">&#10003; PROVIDER VERIFIED</span>`;
        } else if (pas === 'PENDING_VERIFICATION') {
            badgeHtml += ` <span class="ir-badge" style="background:#FEF3C7; color:#B45309; font-size:0.68rem;">AWAITING TOKEN</span>`;
        } else if (pas === 'REVOKED_AT_PROVIDER') {
            badgeHtml += ` <span class="ir-badge" style="background:#FEE2E2; color:#B91C1C; font-size:0.68rem;">REVOKED REMOTELY</span>`;
        }
    }
    return badgeHtml;
}

/**
 * 21. Integration Consent Card Component (Module 13)
 */
export function renderConsentCard(consent, options = {}) {
    if (!consent) return '';

    const consentKey = escapeHtml(consent.consentKey || '-');
    const instanceName = escapeHtml(consent.instanceName || ('Instance #' + consent.instanceId));
    const providerId = escapeHtml(consent.providerId || '-');
    const scope = escapeHtml(consent.scope || 'COMPANY');
    const purpose = escapeHtml(consent.accessPurpose || 'Data synchronization with external provider');
    const requestingUser = escapeHtml(consent.requestingUserName || ('User #' + consent.requestingUserId));
    const authMethod = escapeHtml(consent.authorizationMethod || 'OAUTH2_PKCE');
    const disclosureVer = escapeHtml(consent.disclosureVersion || 'v1.0');

    const createdAt = consent.createdAt ? new Date(consent.createdAt).toLocaleDateString() : 'N/A';
    const expiresAt = consent.expiresAt ? new Date(consent.expiresAt).toLocaleDateString() : 'No expiration';

    const reqScopes = Array.isArray(consent.requestedScopes) ? consent.requestedScopes : (consent.requestedScopes ? Array.from(consent.requestedScopes) : []);
    const grantedScopes = Array.isArray(consent.grantedScopes) ? consent.grantedScopes : (consent.grantedScopes ? Array.from(consent.grantedScopes) : []);

    const reqBadges = reqScopes.map(s => `<span class="ir-badge" style="background:#EFF6FF; color:#1E40AF; font-size:0.7rem;">${escapeHtml(s)}</span>`).join(' ') || '<span style="color:var(--ir-text-muted); font-size:0.75rem;">None</span>';
    const grantedBadges = grantedScopes.map(s => `<span class="ir-badge" style="background:#F0FDF4; color:#166534; font-size:0.7rem;">&#10003; ${escapeHtml(s)}</span>`).join(' ') || '<span style="color:var(--ir-text-muted); font-size:0.75rem;">Awaiting Approval</span>';

    const isPending = consent.status === 'PENDING';
    const isApproved = consent.status === 'APPROVED';
    const canManage = Boolean(consent.canManage);

    return `
        <div class="ir-card" style="border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:16px; background:var(--ir-surface);">
            <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:10px;">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h4 style="font-size:0.95rem; font-weight:700; color:var(--ir-text-primary); margin:0;">${instanceName}</h4>
                        <span class="ir-badge" style="background:#F1F5F9; color:#475569; font-size:0.7rem;">${scope}</span>
                        <span class="ir-badge" style="background:#EEF2FF; color:#4338CA; font-size:0.7rem;">${authMethod}</span>
                    </div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted); font-family:var(--ir-font-mono); margin-top:2px;">
                        ${consentKey} &bull; Provider: <code>${providerId}</code> &bull; Disclosure: ${disclosureVer}
                    </div>
                </div>
                <div>
                    ${renderConsentStatusBadge(consent.status, consent.providerAuthStatus)}
                </div>
            </div>

            <p style="font-size:0.82rem; color:var(--ir-text-secondary); margin:6px 0 10px 0;">
                <strong>Purpose:</strong> ${purpose}
            </p>

            <div style="font-size:0.78rem; line-height:1.5; color:var(--ir-text-secondary); margin-bottom:12px; background:#F8FAFC; padding:10px; border-radius:var(--ir-radius-sm);">
                <div>Requested By: <strong>${requestingUser}</strong> on ${createdAt}</div>
                <div>Expiration: <span>${expiresAt}</span> ${consent.isExpired ? '<span style="color:var(--ir-danger); font-weight:700;">(EXPIRED)</span>' : ''}</div>
                ${consent.approvedAt ? `<div>Approved On: <span>${new Date(consent.approvedAt).toLocaleDateString()}</span> by <em>${escapeHtml(consent.approvedByUserName || 'Admin')}</em></div>` : ''}
                ${consent.revokedAt ? `<div style="color:var(--ir-danger);">Revoked On: <span>${new Date(consent.revokedAt).toLocaleDateString()}</span> (${escapeHtml(consent.revocationReason || 'No reason provided')})</div>` : ''}
            </div>

            <div style="margin-bottom:10px;">
                <span style="font-size:0.75rem; color:var(--ir-text-muted); display:block; margin-bottom:4px;">Requested Scopes (${reqScopes.length}):</span>
                <div style="display:flex; flex-wrap:wrap; gap:4px;">
                    ${reqBadges}
                </div>
            </div>

            <div style="margin-bottom:14px;">
                <span style="font-size:0.75rem; color:var(--ir-text-muted); display:block; margin-bottom:4px;">Granted Scopes (${grantedScopes.length}):</span>
                <div style="display:flex; flex-wrap:wrap; gap:4px;">
                    ${grantedBadges}
                </div>
            </div>

            <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid var(--ir-border); padding-top:10px;">
                <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-consent-history" data-key="${consentKey}">
                    &#128220; History
                </button>
                <div style="display:flex; gap:8px;">
                    ${isPending && canManage ? `
                        <button type="button" class="ir-btn ir-btn-primary ir-btn-sm btn-approve-consent" data-key="${consentKey}" data-name="${instanceName}">
                            &#10003; Review & Approve
                        </button>
                        <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-reject-consent" data-key="${consentKey}" data-name="${instanceName}">
                            &#10007; Reject
                        </button>
                    ` : ''}
                    ${isApproved && canManage ? `
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-renew-consent" data-key="${consentKey}" data-name="${instanceName}">
                            &#8635; Renew / Expand
                        </button>
                        <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-revoke-consent" data-key="${consentKey}" data-name="${instanceName}">
                            &#128683; Revoke
                        </button>
                    ` : ''}
                </div>
            </div>
        </div>
    `;
}

/**
 * 22. Consent History Table Component (Module 13)
 */
export function renderConsentHistoryTable(historyItems = []) {
    if (!historyItems || historyItems.length === 0) {
        return `<p style="font-size:0.85rem; color:var(--ir-text-muted); text-align:center; padding:16px;">No audit trail events recorded yet.</p>`;
    }

    const rows = historyItems.map(item => {
        const time = item.timestamp ? new Date(item.timestamp).toLocaleString() : 'N/A';
        const action = escapeHtml(item.action || '-');
        const actor = escapeHtml(item.actorEmail || ('User #' + item.actorId));
        const prev = item.previousStatus ? escapeHtml(item.previousStatus) : 'None';
        const next = escapeHtml(item.newStatus || '-');
        const details = escapeHtml(item.details || '-');

        return `
            <tr style="border-bottom:1px solid var(--ir-border); font-size:0.8rem;">
                <td style="padding:8px 12px; font-family:var(--ir-font-mono); color:var(--ir-text-muted);">${time}</td>
                <td style="padding:8px 12px; font-weight:600;">${action}</td>
                <td style="padding:8px 12px;"><span class="ir-badge" style="font-size:0.68rem; background:#F1F5F9;">${prev} &rarr; ${next}</span></td>
                <td style="padding:8px 12px;">${actor}</td>
                <td style="padding:8px 12px; color:var(--ir-text-secondary); max-width:240px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${details}</td>
            </tr>
        `;
    }).join('');

    return `
        <div style="overflow-x:auto;">
            <table style="width:100%; border-collapse:collapse; text-align:left;">
                <thead>
                    <tr style="background:#F8FAFC; border-bottom:2px solid var(--ir-border); font-size:0.75rem; color:var(--ir-text-secondary);">
                        <th style="padding:8px 12px;">Timestamp</th>
                        <th style="padding:8px 12px;">Action</th>
                        <th style="padding:8px 12px;">Status Transition</th>
                        <th style="padding:8px 12px;">Actor</th>
                        <th style="padding:8px 12px;">Details</th>
                    </tr>
                </thead>
                <tbody>
                    ${rows}
                </tbody>
            </table>
        </div>
    `;
}
