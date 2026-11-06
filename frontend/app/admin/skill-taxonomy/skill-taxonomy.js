/**
 * HirrApp Enterprise Skill Taxonomy & Canonicalization Console Controller
 * Enterprise Resume Intelligence & Profile Enrichment — Module 10
 */

import { skillTaxonomyApi } from './skill-taxonomy.api.js';

// Application State
const state = {
    activeTab: 'catalog',
    catalogPage: 0,
    catalogPageSize: 20,
    catalogTotalPages: 1,
    catalogTotalElements: 0,
    skills: [],
    categories: [],
    reviewsPage: 0,
    reviewsPageSize: 20,
    reviewsTotalPages: 1,
    reviewsTotalElements: 0,
    reviewItems: [],
    editingSkillId: null,
    aliasTargetSkill: null,
    deprecatingSkill: null,
    resolvingReviewItem: null,
    searchDebounceTimer: null
};

// Security helper: Anti-XSS HTML escaping
function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

// Alert rendering helper
function showAlert(containerId, message, type = 'info') {
    const container = document.getElementById(containerId);
    if (!container) return;
    const bg = type === 'error' ? '#fef2f2' : type === 'success' ? '#ecfdf5' : '#eff6ff';
    const border = type === 'error' ? '#fca5a5' : type === 'success' ? '#6ee7b7' : '#93c5fd';
    const text = type === 'error' ? '#991b1b' : type === 'success' ? '#065f46' : '#1e40af';

    container.innerHTML = `
        <div style="padding: 10px 14px; border-radius: 6px; margin-bottom: 12px; font-size: 0.88rem; background: ${bg}; border: 1px solid ${border}; color: ${text};">
            ${escapeHtml(message)}
        </div>
    `;
}

function clearAlert(containerId) {
    const container = document.getElementById(containerId);
    if (container) container.innerHTML = '';
}

// -------------------------------------------------------------
// Initialization & Tab Navigation
// -------------------------------------------------------------

document.addEventListener('DOMContentLoaded', async () => {
    initTabEvents();
    initFilterEvents();
    initModalEvents();
    initPaginationEvents();

    try {
        await loadCategories();
        await Promise.all([
            loadSkills(),
            loadReviewItems()
        ]);
        updateKpiMetrics();
    } catch (err) {
        console.error('Initialization error:', err);
        showAlert('st-global-alert', 'Failed to initialize taxonomy console: ' + err.message, 'error');
    }
});

function initTabEvents() {
    const tabCatalog = document.getElementById('st-tab-catalog');
    const tabReviews = document.getElementById('st-tab-reviews');
    const viewCatalog = document.getElementById('st-view-catalog');
    const viewReviews = document.getElementById('st-view-reviews');

    tabCatalog.addEventListener('click', () => {
        state.activeTab = 'catalog';
        tabCatalog.classList.add('active');
        tabReviews.classList.remove('active');
        viewCatalog.style.display = 'block';
        viewReviews.style.display = 'none';
        clearAlert('st-global-alert');
    });

    tabReviews.addEventListener('click', () => {
        state.activeTab = 'reviews';
        tabReviews.classList.add('active');
        tabCatalog.classList.remove('active');
        viewCatalog.style.display = 'none';
        viewReviews.style.display = 'block';
        clearAlert('st-global-alert');
        loadReviewItems();
    });
}

// -------------------------------------------------------------
// Category Management
// -------------------------------------------------------------

async function loadCategories() {
    try {
        const categories = await skillTaxonomyApi.getCategories();
        state.categories = Array.isArray(categories) ? categories : [];
        populateCategorySelects();
    } catch (err) {
        console.warn('Could not load categories list:', err);
        state.categories = [];
    }
}

function populateCategorySelects() {
    const filterSelect = document.getElementById('st-category-select');
    const formCategorySelect = document.getElementById('st-form-category');
    const resolveNewCatSelect = document.getElementById('st-resolve-new-cat');

    const opts = state.categories.map(c => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.name)}</option>`).join('');

    if (filterSelect) {
        filterSelect.innerHTML = '<option value="">All Categories</option>' + opts;
    }
    if (formCategorySelect) {
        formCategorySelect.innerHTML = '<option value="">Select Category...</option>' + opts;
    }
    if (resolveNewCatSelect) {
        resolveNewCatSelect.innerHTML = '<option value="">Select Category...</option>' + opts;
    }
}

// -------------------------------------------------------------
// Skills Taxonomy Catalog
// -------------------------------------------------------------

async function loadSkills() {
    const query = document.getElementById('st-search-input')?.value.trim() || '';
    const categoryId = document.getElementById('st-category-select')?.value || null;
    const activeOnly = document.getElementById('st-active-only-checkbox')?.checked || false;

    const tbody = document.getElementById('st-skills-table-body');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: var(--st-text-muted); padding: 32px;">Loading skills taxonomy...</td></tr>`;
    }

    try {
        const pageData = await skillTaxonomyApi.getSkills({
            query,
            categoryId,
            activeOnly,
            page: state.catalogPage,
            size: state.catalogPageSize
        });

        state.skills = pageData?.content || [];
        state.catalogTotalPages = pageData?.totalPages || 1;
        state.catalogTotalElements = pageData?.totalElements || 0;

        renderSkillsTable();
        updateCatalogPagination();
        updateBadgeCatalogCount();
    } catch (err) {
        console.error('Error fetching skills:', err);
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #dc2626; padding: 32px;">Failed to load skills: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

function renderSkillsTable() {
    const tbody = document.getElementById('st-skills-table-body');
    if (!tbody) return;

    if (!state.skills || state.skills.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: var(--st-text-muted); padding: 32px;">No canonical skills found matching the criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.skills.map(s => {
        const aliases = (s.aliases || []);
        const aliasChips = aliases.length > 0
            ? aliases.map(a => `
                <span class="st-alias-pill" title="Added: ${escapeHtml(a.createdAt || 'N/A')}">
                    ${escapeHtml(a.alias)}
                    <span class="st-remove-alias-btn" data-skill-id="${s.id}" data-alias-id="${a.id}" title="Remove alias">&times;</span>
                </span>
            `).join('')
            : '<span style="font-size: 0.8rem; color: #94a3b8; font-style: italic;">No aliases</span>';

        const categoryName = s.categoryName || (state.categories.find(c => c.id === s.categoryId)?.name) || 'General';

        let statusBadge = '';
        if (s.deprecated) {
            statusBadge = '<span class="st-status-badge st-status-deprecated">Deprecated</span>';
        } else if (s.isActive) {
            statusBadge = '<span class="st-status-badge st-status-active">Active</span>';
        } else {
            statusBadge = '<span class="st-status-badge st-status-inactive">Inactive</span>';
        }

        return `
            <tr data-skill-id="${s.id}">
                <td>
                    <div style="font-weight: 600; color: var(--st-text);">${escapeHtml(s.name)}</div>
                    ${s.description ? `<div style="font-size: 0.78rem; color: var(--st-text-muted); margin-top: 2px;">${escapeHtml(s.description)}</div>` : ''}
                </td>
                <td>
                    <span class="st-category-pill">${escapeHtml(categoryName)}</span>
                </td>
                <td>
                    <div class="st-alias-wrap">
                        ${aliasChips}
                        <button type="button" class="st-add-alias-quick-btn" data-action="add-alias" data-skill-id="${s.id}" data-skill-name="${escapeHtml(s.name)}">➕ Add Alias</button>
                    </div>
                </td>
                <td>${statusBadge}</td>
                <td style="text-align: right; white-space: nowrap;">
                    <button type="button" class="st-btn st-btn-secondary st-btn-sm" data-action="edit-skill" data-skill-id="${s.id}">Edit</button>
                    ${s.deprecated 
                        ? `<button type="button" class="st-btn st-btn-secondary st-btn-sm" data-action="undeprecate-skill" data-skill-id="${s.id}">Restore</button>`
                        : `<button type="button" class="st-btn st-btn-secondary st-btn-sm" style="color: #dc2626;" data-action="deprecate-skill" data-skill-id="${s.id}" data-skill-name="${escapeHtml(s.name)}">Deprecate</button>`
                    }
                </td>
            </tr>
        `;
    }).join('');

    // Attach row events
    tbody.querySelectorAll('[data-action="add-alias"]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const skillId = btn.getAttribute('data-skill-id');
            const skillName = btn.getAttribute('data-skill-name');
            openAddAliasModal(skillId, skillName);
        });
    });

    tbody.querySelectorAll('.st-remove-alias-btn').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            const skillId = btn.getAttribute('data-skill-id');
            const aliasId = btn.getAttribute('data-alias-id');
            if (confirm('Are you sure you want to remove this alias?')) {
                try {
                    await skillTaxonomyApi.removeAlias(skillId, aliasId);
                    await loadSkills();
                } catch (err) {
                    alert('Failed to remove alias: ' + err.message);
                }
            }
        });
    });

    tbody.querySelectorAll('[data-action="edit-skill"]').forEach(btn => {
        btn.addEventListener('click', () => {
            const skillId = btn.getAttribute('data-skill-id');
            openEditSkillModal(skillId);
        });
    });

    tbody.querySelectorAll('[data-action="deprecate-skill"]').forEach(btn => {
        btn.addEventListener('click', () => {
            const skillId = btn.getAttribute('data-skill-id');
            const skillName = btn.getAttribute('data-skill-name');
            openDeprecateModal(skillId, skillName);
        });
    });

    tbody.querySelectorAll('[data-action="undeprecate-skill"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const skillId = btn.getAttribute('data-skill-id');
            if (confirm('Restore this skill to active status?')) {
                try {
                    await skillTaxonomyApi.deprecateSkill(skillId, false, null);
                    await loadSkills();
                    updateKpiMetrics();
                } catch (err) {
                    alert('Failed to restore skill: ' + err.message);
                }
            }
        });
    });
}

function updateCatalogPagination() {
    const paginationBar = document.getElementById('st-pagination-bar');
    const paginationInfo = document.getElementById('st-pagination-info');
    const prevBtn = document.getElementById('st-prev-page-btn');
    const nextBtn = document.getElementById('st-next-page-btn');

    if (!paginationBar) return;

    if (state.catalogTotalPages > 1) {
        paginationBar.style.display = 'flex';
        paginationInfo.textContent = `Showing page ${state.catalogPage + 1} of ${state.catalogTotalPages} (${state.catalogTotalElements} skills)`;
        prevBtn.disabled = state.catalogPage === 0;
        nextBtn.disabled = state.catalogPage >= state.catalogTotalPages - 1;
    } else {
        paginationBar.style.display = 'none';
    }
}

function updateBadgeCatalogCount() {
    const badge = document.getElementById('st-badge-catalog-count');
    if (badge) badge.textContent = state.catalogTotalElements;
}

// -------------------------------------------------------------
// Review Triage Queue
// -------------------------------------------------------------

async function loadReviewItems() {
    const status = document.getElementById('st-review-status-select')?.value || null;
    const type = document.getElementById('st-review-type-select')?.value || null;

    const tbody = document.getElementById('st-reviews-table-body');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--st-text-muted); padding: 32px;">Loading review queue...</td></tr>`;
    }

    try {
        const pageData = await skillTaxonomyApi.getReviewItems({
            status,
            type,
            page: state.reviewsPage,
            size: state.reviewsPageSize
        });

        state.reviewItems = pageData?.content || [];
        state.reviewsTotalPages = pageData?.totalPages || 1;
        state.reviewsTotalElements = pageData?.totalElements || 0;

        renderReviewsTable();
        updateBadgeReviewsCount();
    } catch (err) {
        console.error('Error fetching review items:', err);
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #dc2626; padding: 32px;">Failed to load reviews: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

function renderReviewsTable() {
    const tbody = document.getElementById('st-reviews-table-body');
    if (!tbody) return;

    if (!state.reviewItems || state.reviewItems.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--st-text-muted); padding: 32px;">No pending review items found. All extracted terms are canonicalized.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.reviewItems.map(item => {
        const typeBadge = item.reviewType === 'AMBIGUOUS'
            ? '<span class="st-status-badge" style="background: #fffbeb; color: #b45309; border: 1px solid #fde68a;">Ambiguous Term</span>'
            : '<span class="st-status-badge" style="background: #f3f4f6; color: #4b5563; border: 1px solid #e5e7eb;">Unrecognized Term</span>';

        const candidates = (item.candidateSkills || []).map(c => `
            <span class="st-alias-pill" style="border: 1px dashed #cbd5e1;">${escapeHtml(c)}</span>
        `).join('') || '<span style="font-size: 0.8rem; color: #94a3b8; font-style: italic;">None</span>';

        let statusDisplay = '';
        if (item.status === 'PENDING') {
            statusDisplay = '<span class="st-status-badge" style="background: #eff6ff; color: #1d4ed8;">Pending</span>';
        } else if (item.status === 'APPROVED_AS_NEW_SKILL') {
            statusDisplay = '<span class="st-status-badge st-status-active">Created Skill</span>';
        } else if (item.status === 'MAPPED_AS_ALIAS') {
            statusDisplay = '<span class="st-status-badge" style="background: #ecfdf5; color: #047857;">Mapped Alias</span>';
        } else if (item.status === 'REJECTED') {
            statusDisplay = '<span class="st-status-badge st-status-deprecated">Rejected</span>';
        }

        const isPending = item.status === 'PENDING';

        return `
            <tr>
                <td>
                    <div style="font-weight: 700; color: var(--st-text); font-family: monospace; font-size: 0.95rem;">
                        ${escapeHtml(item.rawTerm)}
                    </div>
                </td>
                <td>${typeBadge}</td>
                <td>
                    <span style="font-size: 0.84rem; color: var(--st-text-muted);">
                        ${escapeHtml(item.contextSource || 'Resume Skills')}
                    </span>
                </td>
                <td>${candidates}</td>
                <td>${statusDisplay}</td>
                <td style="text-align: right; white-space: nowrap;">
                    ${isPending ? `
                        <button type="button" class="st-btn st-btn-primary st-btn-sm" data-action="resolve-item" data-item-id="${item.id}">Resolve</button>
                        <button type="button" class="st-btn st-btn-secondary st-btn-sm" style="color: #dc2626;" data-action="reject-item" data-item-id="${item.id}">Reject</button>
                    ` : `
                        <span style="font-size: 0.8rem; color: var(--st-text-muted);">Resolved</span>
                    `}
                </td>
            </tr>
        `;
    }).join('');

    // Attach actions
    tbody.querySelectorAll('[data-action="resolve-item"]').forEach(btn => {
        btn.addEventListener('click', () => {
            const itemId = btn.getAttribute('data-item-id');
            const item = state.reviewItems.find(i => String(i.id) === String(itemId));
            if (item) openResolveModal(item);
        });
    });

    tbody.querySelectorAll('[data-action="reject-item"]').forEach(btn => {
        btn.addEventListener('click', async () => {
            const itemId = btn.getAttribute('data-item-id');
            const notes = prompt('Reason for rejection (optional):');
            if (notes !== null) {
                try {
                    await skillTaxonomyApi.rejectReviewItem(itemId, { notes });
                    await loadReviewItems();
                    updateKpiMetrics();
                } catch (err) {
                    alert('Failed to reject item: ' + err.message);
                }
            }
        });
    });
}

function updateBadgeReviewsCount() {
    const badge = document.getElementById('st-badge-reviews-count');
    if (badge) badge.textContent = state.reviewsTotalElements;
}

// -------------------------------------------------------------
// KPI Metrics
// -------------------------------------------------------------

function updateKpiMetrics() {
    const totalEl = document.getElementById('st-kpi-total');
    const activeEl = document.getElementById('st-kpi-active');
    const deprecatedEl = document.getElementById('st-kpi-deprecated');
    const reviewsEl = document.getElementById('st-kpi-reviews');

    if (totalEl) totalEl.textContent = state.catalogTotalElements;

    const activeCount = state.skills.filter(s => s.isActive && !s.deprecated).length;
    const deprecatedCount = state.skills.filter(s => s.deprecated).length;

    if (activeEl) activeEl.textContent = activeCount;
    if (deprecatedEl) deprecatedEl.textContent = deprecatedCount;
    if (reviewsEl) reviewsEl.textContent = state.reviewsTotalElements;
}

// -------------------------------------------------------------
// Filters & Search Events
// -------------------------------------------------------------

function initFilterEvents() {
    const searchInput = document.getElementById('st-search-input');
    const categorySelect = document.getElementById('st-category-select');
    const activeOnlyCheckbox = document.getElementById('st-active-only-checkbox');
    const refreshBtn = document.getElementById('st-refresh-btn');

    if (searchInput) {
        searchInput.addEventListener('input', () => {
            clearTimeout(state.searchDebounceTimer);
            state.searchDebounceTimer = setTimeout(() => {
                state.catalogPage = 0;
                loadSkills();
            }, 300);
        });
    }

    if (categorySelect) {
        categorySelect.addEventListener('change', () => {
            state.catalogPage = 0;
            loadSkills();
        });
    }

    if (activeOnlyCheckbox) {
        activeOnlyCheckbox.addEventListener('change', () => {
            state.catalogPage = 0;
            loadSkills();
        });
    }

    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            loadSkills();
        });
    }

    // Review Filters
    const reviewStatusSelect = document.getElementById('st-review-status-select');
    const reviewTypeSelect = document.getElementById('st-review-type-select');
    const refreshReviewsBtn = document.getElementById('st-refresh-reviews-btn');

    if (reviewStatusSelect) {
        reviewStatusSelect.addEventListener('change', () => {
            state.reviewsPage = 0;
            loadReviewItems();
        });
    }

    if (reviewTypeSelect) {
        reviewTypeSelect.addEventListener('change', () => {
            state.reviewsPage = 0;
            loadReviewItems();
        });
    }

    if (refreshReviewsBtn) {
        refreshReviewsBtn.addEventListener('click', () => {
            loadReviewItems();
        });
    }
}

// -------------------------------------------------------------
// Pagination Events
// -------------------------------------------------------------

function initPaginationEvents() {
    const prevBtn = document.getElementById('st-prev-page-btn');
    const nextBtn = document.getElementById('st-next-page-btn');

    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (state.catalogPage > 0) {
                state.catalogPage--;
                loadSkills();
            }
        });
    }

    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (state.catalogPage < state.catalogTotalPages - 1) {
                state.catalogPage++;
                loadSkills();
            }
        });
    }
}

// -------------------------------------------------------------
// Modals & Form Handlers
// -------------------------------------------------------------

function initModalEvents() {
    // 1. Create Skill Modal
    const createBtn = document.getElementById('st-create-skill-btn');
    const skillModal = document.getElementById('st-skill-modal');
    const skillModalClose = document.getElementById('st-modal-close');
    const skillModalCancel = document.getElementById('st-modal-cancel');
    const skillModalSubmit = document.getElementById('st-modal-submit');

    if (createBtn) {
        createBtn.addEventListener('click', () => openCreateSkillModal());
    }
    if (skillModalClose) {
        skillModalClose.addEventListener('click', () => closeSkillModal());
    }
    if (skillModalCancel) {
        skillModalCancel.addEventListener('click', () => closeSkillModal());
    }
    if (skillModalSubmit) {
        skillModalSubmit.addEventListener('click', () => submitSkillForm());
    }

    // 2. Add Alias Modal
    const aliasModalClose = document.getElementById('st-alias-modal-close');
    const aliasModalCancel = document.getElementById('st-alias-cancel');
    const aliasModalSubmit = document.getElementById('st-alias-submit');

    if (aliasModalClose) aliasModalClose.addEventListener('click', () => closeAliasModal());
    if (aliasModalCancel) aliasModalCancel.addEventListener('click', () => closeAliasModal());
    if (aliasModalSubmit) aliasModalSubmit.addEventListener('click', () => submitAliasForm());

    // 3. Deprecate Skill Modal
    const deprecateModalClose = document.getElementById('st-deprecate-modal-close');
    const deprecateModalCancel = document.getElementById('st-deprecate-cancel');
    const deprecateModalSubmit = document.getElementById('st-deprecate-submit');

    if (deprecateModalClose) deprecateModalClose.addEventListener('click', () => closeDeprecateModal());
    if (deprecateModalCancel) deprecateModalCancel.addEventListener('click', () => closeDeprecateModal());
    if (deprecateModalSubmit) deprecateModalSubmit.addEventListener('click', () => submitDeprecateForm());

    // 4. Resolve Review Item Modal
    const resolveModalClose = document.getElementById('st-resolve-modal-close');
    const resolveModalCancel = document.getElementById('st-resolve-cancel');
    const resolveModalSubmit = document.getElementById('st-resolve-submit');

    if (resolveModalClose) resolveModalClose.addEventListener('click', () => closeResolveModal());
    if (resolveModalCancel) resolveModalCancel.addEventListener('click', () => closeResolveModal());
    if (resolveModalSubmit) resolveModalSubmit.addEventListener('click', () => submitResolveForm());

    document.querySelectorAll('input[name="st-resolve-mode"]').forEach(radio => {
        radio.addEventListener('change', (e) => {
            const aliasGroup = document.getElementById('st-resolve-alias-group');
            const createGroup = document.getElementById('st-resolve-create-group');
            if (e.target.value === 'MAP_ALIAS') {
                aliasGroup.style.display = 'block';
                createGroup.style.display = 'none';
            } else {
                aliasGroup.style.display = 'none';
                createGroup.style.display = 'flex';
            }
        });
    });
}

// --- Create / Edit Skill Modal Handlers ---

function openCreateSkillModal() {
    state.editingSkillId = null;
    document.getElementById('st-modal-title').textContent = 'Create Canonical Skill';
    document.getElementById('st-form-name').value = '';
    document.getElementById('st-form-desc').value = '';
    document.getElementById('st-form-aliases').value = '';
    document.getElementById('st-form-category').value = '';
    document.getElementById('st-form-aliases').closest('.st-form-group').style.display = 'block';
    clearAlert('st-modal-alert');
    document.getElementById('st-skill-modal').style.display = 'flex';
}

function openEditSkillModal(skillId) {
    const skill = state.skills.find(s => String(s.id) === String(skillId));
    if (!skill) return;

    state.editingSkillId = skillId;
    document.getElementById('st-modal-title').textContent = `Edit Skill: ${skill.name}`;
    document.getElementById('st-form-name').value = skill.name || '';
    document.getElementById('st-form-desc').value = skill.description || '';
    document.getElementById('st-form-category').value = skill.categoryId || '';
    document.getElementById('st-form-aliases').closest('.st-form-group').style.display = 'none';
    clearAlert('st-modal-alert');
    document.getElementById('st-skill-modal').style.display = 'flex';
}

function closeSkillModal() {
    document.getElementById('st-skill-modal').style.display = 'none';
    state.editingSkillId = null;
}

async function submitSkillForm() {
    const name = document.getElementById('st-form-name').value.trim();
    const categoryId = document.getElementById('st-form-category').value;
    const description = document.getElementById('st-form-desc').value.trim();
    const rawAliases = document.getElementById('st-form-aliases').value.trim();

    if (!name) {
        showAlert('st-modal-alert', 'Skill name is required.', 'error');
        return;
    }
    if (!categoryId) {
        showAlert('st-modal-alert', 'Category is required.', 'error');
        return;
    }

    try {
        if (state.editingSkillId) {
            await skillTaxonomyApi.updateSkill(state.editingSkillId, {
                name,
                categoryId: Number(categoryId),
                description
            });
        } else {
            const created = await skillTaxonomyApi.createSkill({
                name,
                categoryId: Number(categoryId),
                description
            });

            // If initial aliases provided, register them
            if (rawAliases && created?.id) {
                const aliasList = rawAliases.split(',').map(a => a.trim()).filter(Boolean);
                for (const alias of aliasList) {
                    try {
                        await skillTaxonomyApi.addAlias(created.id, alias);
                    } catch (aliasErr) {
                        console.warn(`Could not add alias '${alias}':`, aliasErr);
                    }
                }
            }
        }

        closeSkillModal();
        await loadSkills();
        updateKpiMetrics();
        showAlert('st-global-alert', `Skill "${name}" successfully saved.`, 'success');
    } catch (err) {
        showAlert('st-modal-alert', err.message, 'error');
    }
}

// --- Add Alias Modal Handlers ---

function openAddAliasModal(skillId, skillName) {
    state.aliasTargetSkill = { id: skillId, name: skillName };
    document.getElementById('st-alias-target-name').textContent = `Target Skill: ${skillName}`;
    document.getElementById('st-alias-input').value = '';
    clearAlert('st-alias-alert');
    document.getElementById('st-alias-modal').style.display = 'flex';
}

function closeAliasModal() {
    document.getElementById('st-alias-modal').style.display = 'none';
    state.aliasTargetSkill = null;
}

async function submitAliasForm() {
    const alias = document.getElementById('st-alias-input').value.trim();
    if (!alias) {
        showAlert('st-alias-alert', 'Alias term is required.', 'error');
        return;
    }
    if (!state.aliasTargetSkill) return;

    try {
        await skillTaxonomyApi.addAlias(state.aliasTargetSkill.id, alias);
        closeAliasModal();
        await loadSkills();
        showAlert('st-global-alert', `Alias "${alias}" added to ${state.aliasTargetSkill.name}.`, 'success');
    } catch (err) {
        showAlert('st-alias-alert', err.message, 'error');
    }
}

// --- Deprecate Modal Handlers ---

function openDeprecateModal(skillId, skillName) {
    state.deprecatingSkill = { id: skillId, name: skillName };
    document.getElementById('st-deprecate-skill-name').textContent = `Deprecate: ${skillName}`;
    clearAlert('st-deprecate-alert');

    // Populate replacement options excluding the target skill
    const select = document.getElementById('st-deprecate-replacement-select');
    const otherSkills = state.skills.filter(s => String(s.id) !== String(skillId) && !s.deprecated);
    select.innerHTML = '<option value="">None (No direct successor)</option>' +
        otherSkills.map(s => `<option value="${s.id}">${escapeHtml(s.name)}</option>`).join('');

    document.getElementById('st-deprecate-modal').style.display = 'flex';
}

function closeDeprecateModal() {
    document.getElementById('st-deprecate-modal').style.display = 'none';
    state.deprecatingSkill = null;
}

async function submitDeprecateForm() {
    if (!state.deprecatingSkill) return;
    const replacementId = document.getElementById('st-deprecate-replacement-select').value || null;

    try {
        await skillTaxonomyApi.deprecateSkill(state.deprecatingSkill.id, true, replacementId);
        closeDeprecateModal();
        await loadSkills();
        updateKpiMetrics();
        showAlert('st-global-alert', `Skill "${state.deprecatingSkill.name}" has been deprecated.`, 'success');
    } catch (err) {
        showAlert('st-deprecate-alert', err.message, 'error');
    }
}

// --- Resolve Review Item Modal Handlers ---

function openResolveModal(item) {
    state.resolvingReviewItem = item;
    document.getElementById('st-resolve-term-display').textContent = `Resolve Term: "${item.rawTerm}"`;
    clearAlert('st-resolve-alert');

    // Reset resolution mode to MAP_ALIAS
    const aliasRadio = document.querySelector('input[name="st-resolve-mode"][value="MAP_ALIAS"]');
    if (aliasRadio) aliasRadio.checked = true;
    document.getElementById('st-resolve-alias-group').style.display = 'block';
    document.getElementById('st-resolve-create-group').style.display = 'none';

    // Populate target skill select
    const targetSelect = document.getElementById('st-resolve-target-select');
    targetSelect.innerHTML = '<option value="">Select Target Skill...</option>' +
        state.skills.map(s => `<option value="${s.id}">${escapeHtml(s.name)}</option>`).join('');

    // Pre-fill suggested new name
    document.getElementById('st-resolve-new-name').value = item.rawTerm;
    document.getElementById('st-resolve-new-cat').value = '';

    document.getElementById('st-resolve-modal').style.display = 'flex';
}

function closeResolveModal() {
    document.getElementById('st-resolve-modal').style.display = 'none';
    state.resolvingReviewItem = null;
}

async function submitResolveForm() {
    if (!state.resolvingReviewItem) return;

    const mode = document.querySelector('input[name="st-resolve-mode"]:checked')?.value || 'MAP_ALIAS';

    try {
        if (mode === 'MAP_ALIAS') {
            const targetSkillId = document.getElementById('st-resolve-target-select').value;
            if (!targetSkillId) {
                showAlert('st-resolve-alert', 'Please select a target canonical skill.', 'error');
                return;
            }
            await skillTaxonomyApi.resolveReviewItem(state.resolvingReviewItem.id, {
                action: 'MAP_AS_ALIAS',
                targetSkillId: Number(targetSkillId)
            });
        } else {
            const newSkillName = document.getElementById('st-resolve-new-name').value.trim();
            const newCategoryId = document.getElementById('st-resolve-new-cat').value;
            if (!newSkillName) {
                showAlert('st-resolve-alert', 'New skill name is required.', 'error');
                return;
            }
            if (!newCategoryId) {
                showAlert('st-resolve-alert', 'Category is required.', 'error');
                return;
            }
            await skillTaxonomyApi.resolveReviewItem(state.resolvingReviewItem.id, {
                action: 'CREATE_AS_NEW_SKILL',
                newSkillName,
                newSkillCategoryId: Number(newCategoryId)
            });
        }

        closeResolveModal();
        await Promise.all([
            loadSkills(),
            loadReviewItems()
        ]);
        updateKpiMetrics();
        showAlert('st-global-alert', `Review item "${state.resolvingReviewItem.rawTerm}" resolved successfully.`, 'success');
    } catch (err) {
        showAlert('st-resolve-alert', err.message, 'error');
    }
}

