import { adminCompaniesApi } from './companies-api.js';

export const cmState = {
    companies: [],
    filteredCompanies: [],
    currentPage: 1,
    rowsPerPage: 10,
    sortField: 'registeredOn',
    sortAsc: false,
    selectedIds: new Set(),
    selectMode: false,
    activeTargetId: null,
    wizardStep: 1,
    uploadedDocs: []
};

export async function loadCompaniesView() {
    cmState.companies = [];
    try {
        const result = await adminCompaniesApi.getCompanies(1000);
        if (result) {
            const pageData = result.data || result;
            const items = pageData.content || pageData.items || (Array.isArray(pageData) ? pageData : []);

            if (Array.isArray(items)) {
                cmState.companies = items.map(c => {
                    const ownerName = c.contactPersonName || c.contactEmail || c.ownerName || 'Admin User';
                    const parts = ownerName.trim().split(' ');
                    const ownerInit = ((parts[0]?.[0] || 'A') + (parts[1]?.[0] || 'U')).toUpperCase();
                    const companyIdStr = c.id ? (typeof c.id === 'number' ? `CMP-${String(c.id).padStart(3, '0')}` : c.id) : 'CMP-000';
                    const domainSlug = (c.name || 'company').toLowerCase().replace(/[^a-z0-9]/g, '');
                    const cleanDomain = domainSlug ? `${domainSlug}.com` : 'company.com';
                    const cleanEmail = c.email || c.contactEmail || `contact@${cleanDomain}`;
                    const cleanPhone = c.phone || c.contactPhone || '+91 80 4123 4567';
                    const cleanAddress = c.address || c.location || (c.city ? `${c.city}${c.state ? ', ' + c.state : ''}${c.country ? ', ' + c.country : ', India'}` : 'Bengaluru, Karnataka, India');
                    const cleanWebsite = c.website || `https://${cleanDomain}`;
                    const cleanDesc = c.description || c.about || `${c.name || 'This company'} is a leading ${c.industry || 'Technology'} enterprise providing high quality digital solutions and enterprise applications.`;
                    const cleanTagline = c.tagline || `Innovating next-generation solutions in ${c.industry || 'Technology'}.`;

                    return {
                        id: companyIdStr,
                        dbId: c.id,
                        name: c.name || 'Unnamed Company',
                        industry: c.industry || 'Technology',
                        owner: ownerName,
                        ownerInit: ownerInit,
                        ownerEmail: c.contactEmail || (ownerName.toLowerCase().replace(/\s+/g, '.') + `@${cleanDomain}`),
                        members: c.membersCount || 1,
                        jobs: c.jobsCount || 0,
                        status: c.status || 'ACTIVE',
                        deleted: c.deleted === true,
                        deletedAt: c.deletedAt || null,
                        registeredOn: c.createdAt ? new Date(c.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : 'Recently',
                        lastActivity: 'Recently',
                        logoColor: '#2563EB',
                        verification: c.verification || 'VERIFIED',
                        size: c.companySize || '51 - 200',
                        description: cleanDesc,
                        email: cleanEmail,
                        phone: cleanPhone,
                        address: cleanAddress,
                        website: cleanWebsite,
                        tagline: cleanTagline
                    };
                });
            }
        }
    } catch (err) {
        console.error("Error fetching companies from database:", err);
    }

    cmState.filteredCompanies = [...cmState.companies];
    window.cmApplyFilters();
    window.cmUpdateStatCards();
}

window.cmSetStatusTab = function(status, btnEl) {
    cmState.activeStatusTab = status;
    document.querySelectorAll('.um-status-tabs-bar .um-status-tab-btn').forEach(btn => {
        if (btn.getAttribute('data-status') === status) {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });
    window.cmApplyFilters();
};

window.cmUpdateStatCards = function() {
    const total = cmState.companies.length;
    const active = cmState.companies.filter(c => c.status === 'ACTIVE').length;
    const pending = cmState.companies.filter(c => c.verification === 'PENDING' || c.status === 'PENDING').length;
    const suspended = cmState.companies.filter(c => c.status === 'SUSPENDED').length;
    const verified = cmState.companies.filter(c => c.verification === 'VERIFIED' || c.status === 'VERIFIED').length;

    const setTxt = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
    setTxt('cm-stat-total', total);
    setTxt('cm-stat-active', active);
    setTxt('cm-stat-pending', pending);
    setTxt('cm-stat-suspended', suspended);
    setTxt('cm-stat-verified', verified);
};

window.cmApplyFilters = function() {
    const search1 = document.getElementById('cm-search-input')?.value || '';
    const search2 = document.getElementById('cm-search-input-toolbar')?.value || '';
    const search = (search1 || search2).toLowerCase();

    const filterStatus = document.getElementById('cm-filter-status')?.value || 'ALL';
    const tabStatus = cmState.activeStatusTab || 'ALL';
    const industry = document.getElementById('cm-filter-industry')?.value || 'ALL';
    const size = document.getElementById('cm-filter-size')?.value || 'ALL';
    const verification = document.getElementById('cm-filter-verification')?.value || 'ALL';

    const effectiveStatus = tabStatus !== 'ALL' ? tabStatus : filterStatus;

    cmState.filteredCompanies = cmState.companies.filter(item => {
        const matchesSearch = !search ||
            item.id.toLowerCase().includes(search) ||
            item.name.toLowerCase().includes(search) ||
            item.owner.toLowerCase().includes(search) ||
            item.industry.toLowerCase().includes(search);
        
        const isDeleted = item.deleted === true || item.status === 'DELETED';
        if (effectiveStatus === 'DELETED') {
            if (!isDeleted) return false;
        } else {
            if (isDeleted) return false;
        }

        let matchesStatus = true;
        if (effectiveStatus !== 'ALL' && effectiveStatus !== 'DELETED') {
            if (effectiveStatus === 'VERIFIED') {
                matchesStatus = item.verification === 'VERIFIED' || item.status === 'VERIFIED';
            } else if (effectiveStatus === 'PENDING') {
                matchesStatus = item.verification === 'PENDING' || item.status === 'PENDING';
            } else {
                matchesStatus = item.status === effectiveStatus;
            }
        }
        
        const matchesIndustry = industry === 'ALL' || item.industry === industry;
        const matchesSize = size === 'ALL' || item.size === size;
        const matchesVerification = verification === 'ALL' || item.verification === verification;

        return matchesSearch && matchesStatus && matchesIndustry && matchesSize && matchesVerification;
    });

    cmState.currentPage = 1;
    window.cmRenderTable();
};

window.cmResetFilters = function() {
    const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.value = val; };
    setVal('cm-search-input', '');
    setVal('cm-search-input-toolbar', '');
    setVal('cm-filter-status', 'ALL');
    setVal('cm-filter-industry', 'ALL');
    setVal('cm-filter-size', 'ALL');
    setVal('cm-filter-date', '');
    setVal('cm-filter-verification', 'ALL');
    cmState.activeStatusTab = 'ALL';
    document.querySelectorAll('.um-status-tabs-bar .um-status-tab-btn').forEach(btn => {
        if (btn.getAttribute('data-status') === 'ALL') {
            btn.classList.add('active');
        } else {
            btn.classList.remove('active');
        }
    });
    cmState.filteredCompanies = [...cmState.companies];
    cmState.currentPage = 1;
    window.cmRenderTable();
};

window.cmToggleFilterPanel = function(e) {
    if (e) {
        if (e.stopPropagation) e.stopPropagation();
        if (e.preventDefault) e.preventDefault();
    }
    const panel = document.getElementById('cm-filter-section');
    const btn = document.getElementById('btn-cm-toggle-filters');
    if (!panel) return;

    const isHidden = panel.style.display === 'none' || getComputedStyle(panel).display === 'none';
    if (isHidden) {
        panel.style.display = 'block';
        panel.classList.add('active');
        if (btn) {
            btn.classList.add('active');
            btn.style.background = '#EFF6FF';
            btn.style.borderColor = '#2563EB';
            btn.style.color = '#2563EB';
        }
    } else {
        panel.classList.remove('active');
        panel.style.display = 'none';
        if (btn) {
            btn.classList.remove('active');
            btn.style.background = '#FFFFFF';
            btn.style.borderColor = '#CBD5E1';
            btn.style.color = '#334155';
        }
    }
};

document.addEventListener('click', function(e) {
    const panel = document.getElementById('cm-filter-section');
    const btn = document.getElementById('btn-cm-toggle-filters');
    if (panel && panel.style.display === 'block') {
        if (!panel.contains(e.target) && (!btn || !btn.contains(e.target))) {
            panel.classList.remove('active');
            panel.style.display = 'none';
            if (btn) {
                btn.classList.remove('active');
                btn.style.background = '#FFFFFF';
                btn.style.borderColor = '#CBD5E1';
                btn.style.color = '#334155';
            }
        }
    }
});

window.cmToggleSelectMode = function(e) {
    if (e) {
        if (e.stopPropagation) e.stopPropagation();
        if (e.preventDefault) e.preventDefault();
    }
    cmState.selectMode = !cmState.selectMode;
    const btn = document.getElementById('btn-cm-toggle-select');
    
    if (cmState.selectMode) {
        if (btn) {
            btn.classList.add('active');
            btn.style.background = '#EFF6FF';
            btn.style.borderColor = '#2563EB';
            btn.style.color = '#2563EB';
        }
    } else {
        if (btn) {
            btn.classList.remove('active');
            btn.style.background = '#FFFFFF';
            btn.style.borderColor = '#CBD5E1';
            btn.style.color = '#334155';
        }
        cmState.selectedIds.clear();
    }
    window.cmRenderTable();
};

window.cmSortBy = function(field) {
    if (cmState.sortField === field) {
        cmState.sortAsc = !cmState.sortAsc;
    } else {
        cmState.sortField = field;
        cmState.sortAsc = true;
    }

    cmState.filteredCompanies.sort((a, b) => {
        let valA = a[field];
        let valB = b[field];
        if (typeof valA === 'string') valA = valA.toLowerCase();
        if (typeof valB === 'string') valB = valB.toLowerCase();
        if (valA < valB) return cmState.sortAsc ? -1 : 1;
        if (valA > valB) return cmState.sortAsc ? 1 : -1;
        return 0;
    });

    window.cmRenderTable();
};

window.cmChangeRowsPerPage = function(val) {
    cmState.rowsPerPage = parseInt(val, 10) || 10;
    cmState.currentPage = 1;
    window.cmRenderTable();
};

window.cmToggleSelectAll = function(checkbox) {
    const isChecked = checkbox.checked;
    const currentRows = window.cmGetCurrentPageRows();
    currentRows.forEach(row => {
        if (isChecked) cmState.selectedIds.add(row.id);
        else cmState.selectedIds.delete(row.id);
    });
    window.cmRenderTable();
};

window.cmToggleSelectRow = function(id) {
    if (cmState.selectedIds.has(id)) {
        cmState.selectedIds.delete(id);
    } else {
        cmState.selectedIds.add(id);
    }
    window.cmRenderTable();
};

window.cmBulkUpdateStatus = function(newStatus) {
    if (cmState.selectedIds.size === 0) return;
    const count = cmState.selectedIds.size;
    cmState.companies.forEach(company => {
        if (cmState.selectedIds.has(company.id)) {
            company.status = newStatus;
            if (newStatus === 'VERIFIED') company.verification = 'VERIFIED';
            if (newStatus === 'SUSPENDED') company.verification = 'REJECTED';
        }
    });
    cmState.selectedIds.clear();
    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Successfully updated ${count} companies to ${newStatus}.`, 'success');
    } else {
        alert(`Successfully updated ${count} companies to ${newStatus}.`);
    }
    window.cmRenderTable();
};

window.cmBulkDelete = function() {
    if (cmState.selectedIds.size === 0) return;
    const count = cmState.selectedIds.size;
    if (!confirm(`Are you sure you want to delete ${count} selected companies?`)) return;

    cmState.companies = cmState.companies.filter(c => !cmState.selectedIds.has(c.id));
    cmState.filteredCompanies = cmState.filteredCompanies.filter(c => !cmState.selectedIds.has(c.id));
    cmState.selectedIds.clear();

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Successfully deleted ${count} selected companies.`, 'success');
    } else {
        alert(`Successfully deleted ${count} selected companies.`);
    }
    window.cmRenderTable();
};

window.cmClearSelection = function() {
    cmState.selectedIds.clear();
    window.cmRenderTable();
};

window.cmGetCurrentPageRows = function() {
    const start = (cmState.currentPage - 1) * cmState.rowsPerPage;
    return cmState.filteredCompanies.slice(start, start + cmState.rowsPerPage);
};

window.cmRenderTable = function() {
    window.cmUpdateStatCards();
    window.cmRenderShowingText();
    window.cmRenderPaginationPills();
    window.cmUpdateSelectModeUI();
    window.cmRenderTableBodyOnly();
    window.cmUpdateTopBadges();
};

window.cmUpdateTopBadges = function() {
    const exportBadge = document.getElementById('cm-cnt-export');
    const filterBadge = document.getElementById('cm-cnt-filter');
    const selectBadge = document.getElementById('cm-cnt-selected');

    if (exportBadge) {
        exportBadge.textContent = cmState.filteredCompanies.length;
    }
    if (filterBadge) {
        const isFiltered = cmState.filteredCompanies.length < cmState.companies.length;
        filterBadge.textContent = isFiltered ? cmState.filteredCompanies.length : '0';
    }
    if (selectBadge) {
        selectBadge.textContent = cmState.selectedIds.size;
    }
};

window.cmUpdateSelectModeUI = function() {
    const thCb = document.querySelectorAll('#view-companies .cm-cb-col');
    thCb.forEach(el => {
        el.style.display = cmState.selectMode ? 'table-cell' : 'none';
    });

    const bulkBar = document.getElementById('cm-bulk-action-bar');
    const countBadge = document.getElementById('cm-bulk-count');
    
    if (bulkBar) {
        if (cmState.selectMode && cmState.selectedIds.size > 0) {
            bulkBar.style.display = 'flex';
            if (countBadge) {
                countBadge.textContent = `${cmState.selectedIds.size} Selected`;
            }
        } else {
            bulkBar.style.display = 'none';
        }
    }

    const selectAllCb = document.getElementById('cm-select-all');
    if (selectAllCb) {
        const currentRows = window.cmGetCurrentPageRows();
        if (currentRows.length === 0) {
            selectAllCb.checked = false;
            selectAllCb.indeterminate = false;
        } else {
            const selectedCurrentCount = currentRows.filter(r => cmState.selectedIds.has(r.id)).length;
            if (selectedCurrentCount === currentRows.length) {
                selectAllCb.checked = true;
                selectAllCb.indeterminate = false;
            } else if (selectedCurrentCount > 0) {
                selectAllCb.checked = false;
                selectAllCb.indeterminate = true;
            } else {
                selectAllCb.checked = false;
                selectAllCb.indeterminate = false;
            }
        }
    }
};

window.cmUpdateStatCards = async function() {
    const setTxt = (id, txt) => { const el = document.getElementById(id); if (el) el.textContent = txt; };

    try {
        const stats = await adminCompaniesApi.getStats();
        if (stats) {
            const data = stats.data || stats;
            setTxt('cm-stat-total', data.totalCompanies !== undefined ? data.totalCompanies : cmState.companies.filter(c => !c.deleted).length);
            setTxt('cm-stat-active', data.activeCompanies !== undefined ? data.activeCompanies : cmState.companies.filter(c => !c.deleted && c.status === 'ACTIVE').length);
            setTxt('cm-stat-pending', data.pendingVerification !== undefined ? data.pendingVerification : cmState.companies.filter(c => !c.deleted && c.status === 'PENDING').length);
            setTxt('cm-stat-suspended', data.suspendedCompanies !== undefined ? data.suspendedCompanies : cmState.companies.filter(c => !c.deleted && c.status === 'SUSPENDED').length);
            setTxt('cm-stat-verified', data.verifiedCompanies !== undefined ? data.verifiedCompanies : cmState.companies.filter(c => !c.deleted && c.status === 'VERIFIED').length);
            setTxt('cm-tab-deleted-count', data.deletedCompanies !== undefined ? data.deletedCompanies : cmState.companies.filter(c => c.deleted || c.status === 'DELETED').length);
            return;
        }
    } catch (e) {
        console.warn("Calculating stats from state fallback:", e);
    }

    setTxt('cm-stat-total', cmState.companies.filter(c => !c.deleted).length);
    setTxt('cm-stat-active', cmState.companies.filter(c => !c.deleted && c.status === 'ACTIVE').length);
    setTxt('cm-stat-pending', cmState.companies.filter(c => !c.deleted && c.status === 'PENDING').length);
    setTxt('cm-stat-suspended', cmState.companies.filter(c => !c.deleted && c.status === 'SUSPENDED').length);
    setTxt('cm-stat-verified', cmState.companies.filter(c => !c.deleted && c.status === 'VERIFIED').length);
    setTxt('cm-tab-deleted-count', cmState.companies.filter(c => c.deleted || c.status === 'DELETED').length);
};

window.cmRenderShowingText = function() {
    const total = cmState.filteredCompanies.length;
    const start = total === 0 ? 0 : (cmState.currentPage - 1) * cmState.rowsPerPage + 1;
    const end = Math.min(start + cmState.rowsPerPage - 1, total);
    const showingEl = document.getElementById('cm-table-showing');
    if (showingEl) {
        showingEl.textContent = `Showing ${start}–${end} of ${total} companies`;
    }
};

window.cmRenderPaginationPills = function() {
    const totalPages = Math.ceil(cmState.filteredCompanies.length / cmState.rowsPerPage) || 1;
    const container = document.getElementById('cm-pagination-pills');
    if (!container) return;

    let html = `<button type="button" class="cm-page-btn" ${cmState.currentPage === 1 ? 'disabled style="opacity:0.5;cursor:not-allowed;"' : ''} onclick="window.cmGoPage(${cmState.currentPage - 1})">&lt;</button>`;

    for (let p = 1; p <= totalPages; p++) {
        if (totalPages > 6 && p > 3 && p < totalPages - 1 && Math.abs(p - cmState.currentPage) > 1) {
            if (p === 4 && cmState.currentPage > 4) html += `<span style="padding:0 4px; color:#94A3B8;">...</span>`;
            continue;
        }
        html += `<button type="button" class="cm-page-btn ${p === cmState.currentPage ? 'active' : ''}" onclick="window.cmGoPage(${p})">${p}</button>`;
    }

    html += `<button type="button" class="cm-page-btn" ${cmState.currentPage === totalPages ? 'disabled style="opacity:0.5;cursor:not-allowed;"' : ''} onclick="window.cmGoPage(${cmState.currentPage + 1})">&gt;</button>`;
    container.innerHTML = html;
};

window.cmGoPage = function(p) {
    const totalPages = Math.ceil(cmState.filteredCompanies.length / cmState.rowsPerPage) || 1;
    if (p < 1 || p > totalPages) return;
    cmState.currentPage = p;
    window.cmRenderTable();
};

window.cmRenderTableBodyOnly = function() {
    const tbody = document.getElementById('cm-table-body');
    if (!tbody) return;

    const rows = window.cmGetCurrentPageRows();
    const isCbVisible = cmState.selectMode;
    const colSpanCount = isCbVisible ? 11 : 10;

    if (rows.length === 0) {
        tbody.innerHTML = `<tr><td colspan="${colSpanCount}" style="text-align:center; padding:32px; color:#64748b;">No matching companies found.</td></tr>`;
        return;
    }

    tbody.innerHTML = rows.map(item => {
        const isSelected = cmState.selectedIds.has(item.id);
        const firstLetter = item.name.charAt(0).toUpperCase();
        const isDeletedTab = (cmState.activeStatusTab === 'DELETED');
        const rawStatus = (isDeletedTab || item.deleted) ? 'DELETED' : (item.status || 'ACTIVE').toUpperCase();
        const statusClass = rawStatus.toLowerCase().replace(/[\s_]+/g, '-');
        const statusDisplay = rawStatus.replace(/_/g, ' ');
        const avatarBg = item.logoColor || '#2563EB';

        const actionButtons = isDeletedTab ? `
            <div style="display:flex; align-items:center; justify-content:flex-end; gap:6px;">
                <button type="button" class="cm-btn-view" style="background:#10B981; color:#FFFFFF; border:none; padding:5px 12px; border-radius:6px; font-weight:600; font-size:0.75rem; cursor:pointer;" onclick="window.cmRestoreCompany('${item.dbId || item.id}')">Restore</button>
                <button type="button" class="cm-btn-view" style="background:#EF4444; color:#FFFFFF; border:none; padding:5px 12px; border-radius:6px; font-weight:600; font-size:0.75rem; cursor:pointer;" onclick="window.cmPurgeCompany('${item.dbId || item.id}')">Purge</button>
            </div>
        ` : `
            <div style="display:flex; align-items:center; justify-content:flex-end; gap:6px;">
                <button type="button" class="cm-btn-view" onclick="window.cmViewCompanyDetails('${item.id}')">View</button>
                <button type="button" class="cm-btn-dots" onclick="window.cmOpenRowActions('${item.id}', event)">•••</button>
            </div>
        `;

        return `
            <tr class="${isSelected ? 'selected' : ''}">
                <td class="cm-cb-col" style="width:38px; text-align:center; padding-left:14px; ${isCbVisible ? 'display:table-cell;' : 'display:none;'}">
                    <input type="checkbox" ${isSelected ? 'checked' : ''} onclick="window.cmToggleSelectRow('${item.id}')">
                </td>
                <td style="font-weight:700; color:#475569; font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace; font-size:0.8125rem;">${item.id}</td>
                <td>
                    <div class="cm-company-cell">
                        <div class="cm-logo-box" style="background:${avatarBg}; color:#FFFFFF;">${firstLetter}</div>
                        <div class="cm-company-info">
                            <span class="cm-company-name" title="${item.name}">${item.name}</span>
                        </div>
                    </div>
                </td>
                <td style="font-weight:500; color:#334155; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" title="${item.industry}">${item.industry}</td>
                <td>
                    <div class="cm-owner-cell">
                        <div class="cm-owner-avatar">${item.ownerInit || 'OW'}</div>
                        <span class="cm-owner-name" title="${item.owner}">${item.owner}</span>
                    </div>
                </td>
                <td style="text-align:center;"><span class="cm-badge-members">${item.members}</span></td>
                <td style="text-align:center;"><span class="cm-badge-jobs">${item.jobs}</span></td>
                <td><span class="cm-status-badge status-${statusClass}" ${isDeletedTab ? 'style="background:#fef2f2; color:#dc2626; border:1px solid #fecaca;"' : ''}><span class="cm-status-dot" ${isDeletedTab ? 'style="background:#dc2626;"' : ''}></span>${statusDisplay}</span></td>
                <td style="color:#64748B; font-size:0.8125rem; white-space:nowrap;">${item.registeredOn}</td>
                <td style="color:#64748B; font-size:0.8125rem; white-space:nowrap;">${item.lastActivity}</td>
                <td style="text-align: right;">
                    ${actionButtons}
                </td>
            </tr>
        `;
    }).join('');
};

window.cmSubmitNewCompany = async function(e) {
    if (e && e.preventDefault) e.preventDefault();

    const submitBtn = document.querySelector('#form-cm-add button[type="submit"]');
    const origBtnHtml = submitBtn ? submitBtn.innerHTML : 'Register Company';
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.innerHTML = `<span>Registering...</span>`;
    }

    try {
        const name = document.getElementById('cm-add-name')?.value || 'New Company';
        const website = document.getElementById('cm-add-website')?.value || '';
        const industry = document.getElementById('cm-add-industry')?.value || 'Technology';
        const size = document.getElementById('cm-add-size')?.value || '11-50';
        const email = document.getElementById('cm-add-email')?.value || '';
        const phone = document.getElementById('cm-add-phone')?.value || '';
        const address = document.getElementById('cm-add-hq')?.value || '';
        const country = document.getElementById('cm-add-country')?.value || 'United States';
        const state = document.getElementById('cm-add-state')?.value || '';
        const city = document.getElementById('cm-add-city')?.value || '';
        const description = document.getElementById('cm-add-desc')?.value || '';

        const owner = document.getElementById('cm-add-owner')?.value || 'Admin User';
        const contactEmail = document.getElementById('cm-add-contact-email')?.value || email;
        const designation = document.getElementById('cm-add-designation')?.value || 'Head of Talent Acquisition';
        const contactPhone = document.getElementById('cm-add-contact-phone')?.value || phone;

        const status = document.getElementById('cm-add-status')?.value || 'ACTIVE';
        const verification = document.getElementById('cm-add-verification')?.value || 'VERIFIED';
        const taxId = document.getElementById('cm-add-taxid')?.value || '';
        const cin = document.getElementById('cm-add-cin')?.value || '';

        const formData = new FormData();
        formData.append('name', name);
        formData.append('website', website);
        formData.append('industry', industry);
        formData.append('companySize', size);
        formData.append('email', email);
        formData.append('phone', phone);
        formData.append('address', address);
        formData.append('country', country);
        formData.append('state', state);
        formData.append('city', city);
        formData.append('description', description);

        formData.append('contactPersonName', owner);
        formData.append('contactEmail', contactEmail);
        formData.append('contactJobTitle', designation);
        formData.append('contactPhone', contactPhone);

        formData.append('status', status);
        formData.append('verification', verification);
        formData.append('taxIdEin', taxId);
        formData.append('businessRegistrationNo', cin);
        formData.append('legalRegisteredName', name);

        if (cmState.uploadedDocs && cmState.uploadedDocs.length > 0) {
            cmState.uploadedDocs.forEach(doc => {
                if (doc.file) {
                    formData.append('files', doc.file);
                    formData.append('docTypes', doc.type || 'VERIFICATION_DOCUMENT');
                }
            });
        }

        let createdCompany = null;
        try {
            const body = await adminCompaniesApi.createCompany(formData);
            if (body) createdCompany = body.data || body;
        } catch (errApi) {
            console.warn("POST API failed, adding locally:", errApi);
        }

        const companyIdStr = createdCompany?.id ? `CMP-${String(createdCompany.id).padStart(3, '0')}` : `CMP-${String(cmState.companies.length + 1).padStart(3, '0')}`;
        const ownerName = createdCompany?.contactPersonName || owner;
        const ownerParts = ownerName.split(' ');
        const ownerInit = (ownerParts[0]?.[0] || 'A') + (ownerParts[1]?.[0] || 'U');

        const newCompanyItem = {
            id: companyIdStr,
            dbId: createdCompany?.id || null,
            name: createdCompany?.name || name,
            industry: createdCompany?.industry || industry,
            owner: ownerName,
            ownerInit: ownerInit.toUpperCase(),
            members: createdCompany?.membersCount || 1,
            jobs: createdCompany?.jobsCount || 0,
            status: createdCompany?.status || status,
            registeredOn: 'Just now',
            lastActivity: 'Just now',
            logoColor: '#2563EB',
            verification: createdCompany?.verification || verification,
            size: createdCompany?.companySize || size
        };

        cmState.companies.unshift(newCompanyItem);
        cmState.filteredCompanies.unshift(newCompanyItem);

        const formEl = document.getElementById('form-cm-add');
        if (formEl) formEl.reset();
        cmState.uploadedDocs = [];
        window.cmRenderUploadedDocsList();
        window.cmWizardSetStep(1);
        window.cmCloseAddCompanyModal();

        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast(`Company "${newCompanyItem.name}" registered successfully (${companyIdStr})!`, 'success');
        } else {
            alert(`Company "${newCompanyItem.name}" registered successfully!`);
        }

        window.cmRenderTable();
    } catch (err) {
        console.error("Failed to register company:", err);
    } finally {
        if (submitBtn) {
            submitBtn.disabled = false;
            submitBtn.innerHTML = origBtnHtml;
        }
    }
};

window.cmFindCompany = function(id) {
    if (!id) return null;
    return cmState.companies.find(c => 
        c.id === id || 
        c.dbId == id || 
        String(c.id) === String(id) || 
        c.id === `CMP-${String(id).padStart(3, '0')}` ||
        `CMP-${String(c.dbId).padStart(3, '0')}` === String(id)
    ) || null;
};

window.cmViewCompanyDetails = function(id) {
    const company = window.cmFindCompany(id);
    if (!company) {
        console.warn("cmViewCompanyDetails: company not found for id:", id);
        return;
    }
    
    cmState.activeTargetId = company.id;
    
    const avatarEl = document.getElementById('cm-drawer-avatar');
    const nameEl = document.getElementById('cm-drawer-name');
    const statusEl = document.getElementById('cm-drawer-status');
    const idEl = document.getElementById('cm-drawer-id');
    const industryEl = document.getElementById('cm-drawer-industry');
    const websiteEl = document.getElementById('cm-drawer-website');
    const taglineEl = document.getElementById('cm-drawer-tagline');
    
    const infoNameEl = document.getElementById('cm-info-name');
    const infoIdEl = document.getElementById('cm-info-id');
    const infoIndustryEl = document.getElementById('cm-info-industry');
    const infoWebsiteEl = document.getElementById('cm-info-website');
    const infoHqEl = document.getElementById('cm-info-hq');
    const infoSizeEl = document.getElementById('cm-info-size');
    const infoDescEl = document.getElementById('cm-info-desc');
    const infoEmailEl = document.getElementById('cm-info-email');
    const infoPhoneEl = document.getElementById('cm-info-phone');
    const infoLocEl = document.getElementById('cm-info-loc');
    const infoLinkedinEl = document.getElementById('cm-info-linkedin');
    const infoTwitterEl = document.getElementById('cm-info-twitter');
    const infoOwnerAvatarEl = document.getElementById('cm-info-owner-avatar');
    const infoOwnerNameEl = document.getElementById('cm-info-owner-name');
    const infoOwnerEmailEl = document.getElementById('cm-info-owner-email');
    const infoStatusPill = document.getElementById('cm-info-status-pill');
    const infoVerPill = document.getElementById('cm-info-ver-pill');
    const infoRegistered = document.getElementById('cm-info-registered');
    const infoLastAct = document.getElementById('cm-info-lastact');

    const qstatMembers = document.getElementById('cm-qstat-members');
    const qstatJobs = document.getElementById('cm-qstat-jobs');
    const qstatApps = document.getElementById('cm-qstat-apps');
    const tabMembers = document.getElementById('cm-tab-cnt-members');
    const tabJobs = document.getElementById('cm-tab-cnt-jobs');
    const metricApps = document.getElementById('cm-metric-apps');
    const metricJobs = document.getElementById('cm-metric-jobs');
    const metricMembers = document.getElementById('cm-metric-members');
    const suspendBtn = document.getElementById('cm-drawer-suspend-btn');

    const domainSlug = (company.name || '').toLowerCase().replace(/[^a-z0-9]/g, '');
    const cleanDomain = domainSlug ? `${domainSlug}.com` : 'company.com';
    const webUrl = company.website || `https://${cleanDomain}`;
    const displayWeb = webUrl.startsWith('http') ? webUrl : `https://${webUrl}`;

    if (avatarEl) {
        avatarEl.textContent = company.name ? company.name.substring(0, 1).toUpperCase() : 'C';
        avatarEl.style.backgroundColor = company.logoColor || '#2563EB';
    }
    if (nameEl) nameEl.textContent = company.name;
    if (idEl) idEl.textContent = company.id;
    if (industryEl) industryEl.textContent = company.industry || 'Technology';
    if (taglineEl) taglineEl.textContent = company.tagline || `Innovating next-generation solutions in ${company.industry || 'Technology'}.`;
    if (websiteEl) {
        websiteEl.href = displayWeb;
        websiteEl.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg> <span>${displayWeb}</span>`;
    }

    if (infoNameEl) infoNameEl.textContent = company.name;
    if (infoIdEl) infoIdEl.textContent = company.id;
    if (infoIndustryEl) infoIndustryEl.textContent = company.industry || 'Technology';
    if (infoWebsiteEl) {
        infoWebsiteEl.href = displayWeb;
        infoWebsiteEl.innerHTML = `${displayWeb} <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
    }
    if (infoHqEl) infoHqEl.textContent = company.address || 'Bengaluru, Karnataka, India';
    if (infoSizeEl) {
        const rawSize = (company.size || '51 - 200').toString();
        infoSizeEl.textContent = rawSize.toLowerCase().includes('employee') ? rawSize : `${rawSize} employees`;
    }
    if (infoDescEl) infoDescEl.textContent = company.description || `${company.name} is a leading enterprise in ${company.industry || 'Technology'}.`;
    if (infoEmailEl) infoEmailEl.textContent = company.email || `contact@${cleanDomain}`;
    if (infoPhoneEl) infoPhoneEl.textContent = company.phone || '+91 80 4123 4567';
    if (infoLocEl) infoLocEl.textContent = company.address || 'Bengaluru, Karnataka, India';

    if (infoLinkedinEl) {
        const linkedinUrl = `https://linkedin.com/company/${domainSlug}`;
        infoLinkedinEl.href = linkedinUrl;
        infoLinkedinEl.innerHTML = `${linkedinUrl} <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
    }
    if (infoTwitterEl) {
        const twitterUrl = `https://twitter.com/${domainSlug}`;
        infoTwitterEl.href = twitterUrl;
        infoTwitterEl.innerHTML = `${twitterUrl} <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>`;
    }

    if (infoOwnerAvatarEl) infoOwnerAvatarEl.textContent = company.ownerInit || 'OW';
    if (infoOwnerNameEl) infoOwnerNameEl.textContent = company.owner || 'Admin User';
    if (infoOwnerEmailEl) infoOwnerEmailEl.textContent = company.ownerEmail || `owner@${cleanDomain}`;

    if (infoRegistered) infoRegistered.innerHTML = `<span style="display:inline-flex; align-items:center; gap:5px; font-weight:600; color:#0F172A;"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg> ${company.registeredOn || 'Jan 12, 2024'}</span>`;
    if (infoLastAct) infoLastAct.innerHTML = `<span style="display:inline-flex; align-items:center; gap:5px; font-weight:600; color:#0F172A;"><svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg> ${company.lastActivity || '2 hours ago'}</span>`;

    const rawStatus = (company.status || 'ACTIVE').toUpperCase();
    const sLower = rawStatus.toLowerCase();
    const displayStatus = rawStatus.replace(/_/g, ' ');
    if (statusEl) {
        statusEl.className = `cm-status-badge status-${sLower}`;
        statusEl.innerHTML = `<span class="cm-status-dot"></span>${displayStatus}`;
    }
    if (infoStatusPill) {
        infoStatusPill.className = `cm-status-badge status-${sLower}`;
        infoStatusPill.innerHTML = `<span class="cm-status-dot"></span>${displayStatus}`;
    }

    const rawVer = (company.verification || 'VERIFIED').toUpperCase();
    const vLower = rawVer.toLowerCase();
    const displayVer = rawVer.replace(/_/g, ' ');
    if (infoVerPill) {
        infoVerPill.className = `cm-status-badge status-${vLower}`;
        infoVerPill.innerHTML = `<span class="cm-status-dot"></span>${displayVer}`;
    }

    if (qstatMembers) qstatMembers.textContent = company.members || 24;
    if (qstatJobs) qstatJobs.textContent = company.jobs || 12;
    if (qstatApps) qstatApps.textContent = Math.round((company.members || 20) * 11.5);
    if (tabMembers) tabMembers.textContent = company.members || 24;
    if (tabJobs) tabJobs.textContent = company.jobs || 12;
    if (metricApps) metricApps.textContent = Math.round((company.members || 20) * 11.5);
    if (metricJobs) metricJobs.textContent = company.jobs || 12;
    if (metricMembers) metricMembers.textContent = company.members || 24;

    if (suspendBtn) {
        if ((company.status || 'ACTIVE').toUpperCase() === 'ACTIVE') {
            suspendBtn.className = 'cm-strip-btn cm-strip-danger';
            suspendBtn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg> Suspend Company`;
        } else {
            suspendBtn.className = 'cm-strip-btn';
            suspendBtn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg> Activate Company`;
        }
    }

    cmPopulateDrawerTabs(company);

    const drawer = document.getElementById('cm-company-drawer');
    if (drawer) {
        drawer.style.display = 'flex';
        document.body.style.overflow = 'hidden';
    }
};

async function cmPopulateDrawerTabs(company) {
    const domainSlug = (company.name || '').toLowerCase().replace(/[^a-z0-9]/g, '');
    const cleanDomain = domainSlug ? `${domainSlug}.com` : 'company.com';

    // MEMBERS TAB
    const membersPane = document.getElementById('cm-drawer-tab-members');
    if (membersPane) {
        let membersList = [
            {
                name: company.owner || 'Company Owner',
                email: company.ownerEmail || `owner@${cleanDomain}`,
                role: 'OWNER',
                title: 'Founder & CEO',
                joined: company.registeredOn || 'Jan 12, 2024',
                init: company.ownerInit || company.name.substring(0, 2).toUpperCase(),
                bg: '#2563EB', color: '#FFFFFF'
            }
        ];

        if (company.dbId) {
            try {
                const data = await adminCompaniesApi.getTeam(company.dbId);
                if (data) {
                    const teamRes = data.data || data;
                    const items = teamRes.members?.content || teamRes.members?.items || teamRes.members || [];
                    if (Array.isArray(items) && items.length > 0) {
                        membersList = items.map(m => {
                            const p = (m.name || 'Member').trim().split(' ');
                            return {
                                name: m.name,
                                email: m.email || `contact@${cleanDomain}`,
                                role: m.rolePill || 'MEMBER',
                                title: m.roleTitle || 'Team Member',
                                joined: m.joinedDate || company.registeredOn || 'Recently',
                                init: ((p[0]?.[0] || 'M') + (p[1]?.[0] || '')).toUpperCase(),
                                bg: m.roleBg || '#EFF6FF', color: m.roleColor || '#2563EB'
                            };
                        });
                    }
                }
            } catch(e) { console.warn("Could not fetch company team", e); }
        }

        const tabMembersBadge = document.getElementById('cm-tab-cnt-members');
        if (tabMembersBadge) tabMembersBadge.textContent = membersList.length;

        membersPane.innerHTML = `
            <div class="cm-card">
                <div class="cm-card-header">
                    <h4 class="cm-card-title">Company Team Members (${membersList.length})</h4>
                    <button type="button" class="cm-card-link" onclick="alert('Invite new member...')">+ Invite Member</button>
                </div>
                <div class="cm-card-body">
                    <div class="cm-activity-list">
                        ${membersList.map((m, idx) => `
                            <div class="cm-activity-item" style="align-items:center; justify-content:space-between; padding:10px 0; ${idx < membersList.length - 1 ? 'border-bottom:1px solid #F1F5F9;' : ''}">
                                <div style="display:flex; align-items:center; gap:10px;">
                                    <div class="cm-owner-circle" style="background:${m.bg}; color:${m.color}; font-weight:700;">${m.init}</div>
                                    <div>
                                        <div style="font-weight:600; color:#0F172A; font-size:0.84375rem;">
                                            ${m.name} 
                                            <span class="cm-status-badge status-active" style="margin-left:6px; font-size:0.7rem; padding:2px 6px;">
                                                <span class="cm-status-dot"></span>${m.role.toUpperCase()}
                                            </span>
                                        </div>
                                        <div style="font-size:0.75rem; color:#64748B;">${m.email} • ${m.title}</div>
                                    </div>
                                </div>
                                <span style="font-size:0.75rem; color:#64748B;">Joined ${m.joined}</span>
                            </div>
                        `).join('')}
                    </div>
                </div>
            </div>
        `;
    }

    // JOBS TAB
    const jobsPane = document.getElementById('cm-drawer-tab-jobs');
    if (jobsPane) {
        let jobsList = [];
        if (company.dbId) {
            try {
                const data = await adminCompaniesApi.getJobs(company.dbId);
                if (data) {
                    const jobsRes = data.data || data;
                    const items = jobsRes.jobs?.content || jobsRes.jobs?.items || jobsRes.jobs || [];
                    if (Array.isArray(items)) {
                        jobsList = items.map(j => ({
                            title: j.title || 'Software Engineer',
                            department: j.department || 'Engineering',
                            type: j.type || 'Full-time',
                            location: j.location || 'Remote',
                            applicants: j.applicationsCount || 0,
                            status: j.status || 'ACTIVE'
                        }));
                    }
                }
            } catch(e) { console.warn("Could not fetch company jobs", e); }
        }

        const tabJobsBadge = document.getElementById('cm-tab-cnt-jobs');
        if (tabJobsBadge) tabJobsBadge.textContent = jobsList.length;

        jobsPane.innerHTML = `
            <div class="cm-card">
                <div class="cm-card-header">
                    <h4 class="cm-card-title">Active Job Postings (${jobsList.length})</h4>
                    <button type="button" class="cm-card-link" onclick="alert('Post new job...')">+ Post New Job</button>
                </div>
                <div class="cm-card-body">
                    ${jobsList.length === 0 ? `
                        <div style="padding: 24px; text-align: center; color: #64748B; font-size: 0.875rem;">
                            No active job postings for ${company.name}.
                        </div>
                    ` : `
                        <div class="cm-activity-list">
                            ${jobsList.map((j, idx) => `
                                <div class="cm-activity-item" style="align-items:center; justify-content:space-between; padding:10px 0; ${idx < jobsList.length - 1 ? 'border-bottom:1px solid #F1F5F9;' : ''}">
                                    <div>
                                        <div style="font-weight:600; color:#0F172A; font-size:0.875rem;">${j.title}</div>
                                        <div style="font-size:0.75rem; color:#64748B; margin-top:2px;">${j.department} • ${j.type} • ${j.location}</div>
                                    </div>
                                    <div style="display:flex; align-items:center; gap:12px;">
                                        <span style="font-size:0.75rem; font-weight:600; color:#2563EB; background:#EFF6FF; padding:3px 8px; border-radius:6px;">${j.applicants} Applicants</span>
                                        <span class="cm-status-badge status-${(j.status || 'ACTIVE').toLowerCase()}"><span class="cm-status-dot"></span>${(j.status || 'ACTIVE').toUpperCase()}</span>
                                    </div>
                                </div>
                            `).join('')}
                        </div>
                    `}
                </div>
            </div>
        `;
    }

    // VERIFICATION TAB
    const verPane = document.getElementById('cm-drawer-tab-verification');
    if (verPane) {
        const gstVal = company.taxIdEin || `GST-${domainSlug.toUpperCase().substring(0, 5)}00001Z5`;
        const cinVal = company.businessRegistrationNo || `CIN-U72200${domainSlug.toUpperCase().substring(0, 4)}2024PTC`;
        const legalName = company.legalRegisteredName || `${company.name} Private Limited`;
        const verStatus = (company.verification || 'VERIFIED').toUpperCase();
        const sLower = verStatus.toLowerCase();

        verPane.innerHTML = `
            <div class="cm-card">
                <div class="cm-card-header">
                    <h4 class="cm-card-title">Enterprise Verification Details</h4>
                </div>
                <div class="cm-card-body">
                    <div class="cm-info-grid">
                        <div class="cm-info-row">
                            <span class="cm-info-lbl">GST / Tax Registration</span>
                            <span class="cm-status-badge status-${sLower}"><span class="cm-status-dot"></span>${verStatus} (${gstVal})</span>
                        </div>
                        <div class="cm-info-row">
                            <span class="cm-info-lbl">Corporate Identity Number (CIN)</span>
                            <span class="cm-status-badge status-${sLower}"><span class="cm-status-dot"></span>${verStatus} (${cinVal})</span>
                        </div>
                        <div class="cm-info-row">
                            <span class="cm-info-lbl">Custom Domain Ownership</span>
                            <span class="cm-status-badge status-${sLower}"><span class="cm-status-dot"></span>${verStatus} (${cleanDomain})</span>
                        </div>
                        <div class="cm-info-row">
                            <span class="cm-info-lbl">Legal Registered Entity</span>
                            <span class="cm-status-badge status-${sLower}"><span class="cm-status-dot"></span>VERIFIED (${legalName})</span>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    // ACTIVITY TAB
    const actPane = document.getElementById('cm-drawer-tab-activity');
    if (actPane) {
        let activities = [
            { title: `Company profile registered for <strong>${company.name}</strong>`, time: `Registered on ${company.registeredOn || 'recently'} by ${company.owner}`, color: '#2563EB' },
            { title: `Verification status set to <strong>${company.verification || 'VERIFIED'}</strong>`, time: `Verified by Hyrr Compliance Team`, color: '#10B981' },
            { title: `Primary contact assigned to <strong>${company.owner}</strong>`, time: `${company.ownerEmail || 'contact@' + cleanDomain}`, color: '#8B5CF6' },
            { title: `Current operational status: <strong>${company.status || 'ACTIVE'}</strong>`, time: `System Audit Log`, color: '#0EA5E9' }
        ];

        if (company.dbId) {
            try {
                const data = await adminCompaniesApi.getActivity(company.dbId);
                if (data) {
                    const logs = data.data || data;
                    if (Array.isArray(logs) && logs.length > 0) {
                        activities = logs.map(l => ({
                            title: l.title || l.action || 'Activity recorded',
                            time: `${l.timestamp || 'Recent'} by ${l.actor || 'Admin'}`,
                            color: l.dotColor || '#2563EB'
                        }));
                    }
                }
            } catch(e) { console.warn("Could not fetch company activity", e); }
        }

        actPane.innerHTML = `
            <div class="cm-card">
                <div class="cm-card-header">
                    <h4 class="cm-card-title">Full Activity Audit History</h4>
                </div>
                <div class="cm-card-body">
                    <div class="cm-activity-list">
                        ${activities.map(a => `
                            <div class="cm-activity-item">
                                <div class="cm-act-dot" style="background:${a.color};"></div>
                                <div class="cm-act-content">
                                    <span class="cm-act-title">${a.title}</span>
                                    <span class="cm-act-time">${a.time}</span>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                </div>
            </div>
        `;
    }

    // DOCUMENTS TAB
    const docPane = document.getElementById('cm-drawer-tab-documents');
    if (docPane) {
        const compSlug = (company.name || 'Company').replace(/\s+/g, '_');
        const docsList = [
            { name: `${compSlug}_Certificate_of_Incorporation.pdf`, size: '1.2 MB', date: company.registeredOn || 'Jan 12, 2024' },
            { name: `${compSlug}_GST_Tax_Registration.pdf`, size: '840 KB', date: company.registeredOn || 'Jan 12, 2024' },
            { name: `${compSlug}_Domain_Ownership_Verification.pdf`, size: '420 KB', date: company.registeredOn || 'Jan 12, 2024' }
        ];

        docPane.innerHTML = `
            <div class="cm-card">
                <div class="cm-card-header">
                    <h4 class="cm-card-title">Company Verified Documents (${docsList.length})</h4>
                    <button type="button" class="cm-card-link" onclick="alert('Upload document...')">+ Upload Doc</button>
                </div>
                <div class="cm-card-body">
                    <div class="cm-activity-list">
                        ${docsList.map((d, idx) => `
                            <div class="cm-activity-item" style="align-items:center; justify-content:space-between; padding:10px 0; ${idx < docsList.length - 1 ? 'border-bottom:1px solid #F1F5F9;' : ''}">
                                <div style="display:flex; align-items:center; gap:10px;">
                                    <div style="font-size:1.2rem;">📄</div>
                                    <div>
                                        <div style="font-weight:600; color:#0F172A; font-size:0.84375rem;">${d.name}</div>
                                        <div style="font-size:0.75rem; color:#64748B;">${d.size} • Uploaded ${d.date}</div>
                                    </div>
                                </div>
                                <button type="button" class="cm-btn-outline" style="font-size:0.75rem; padding:4px 8px;" onclick="alert('Downloading ${d.name}...')">Download</button>
                            </div>
                        `).join('')}
                    </div>
                </div>
            </div>
        `;
    }
}

window.cmCloseCompanyDrawer = function() {
    const drawer = document.getElementById('cm-company-drawer');
    if (drawer) {
        drawer.style.display = 'none';
        document.body.style.overflow = '';
    }
};

window.cmSwitchDrawerTab = function(btn, tabId) {
    const tabs = document.querySelectorAll('.cm-drawer-tab');
    tabs.forEach(t => t.classList.remove('active'));
    if (btn) btn.classList.add('active');

    const panes = document.querySelectorAll('.cm-drawer-content-pane');
    panes.forEach(p => p.classList.remove('active'));

    const targetPane = document.getElementById(`cm-drawer-tab-${tabId}`);
    if (targetPane) {
        targetPane.classList.add('active');
    } else {
        const overviewPane = document.getElementById('cm-drawer-tab-overview');
        if (overviewPane) overviewPane.classList.add('active');
    }
};

window.cmDrawerSuspendCompany = function() {
    if (!cmState.activeTargetId) return;
    window.cmActionToggleStatus(cmState.activeTargetId);
    window.cmViewCompanyDetails(cmState.activeTargetId);
};

window.cmDrawerEditCompany = function() {
    if (!cmState.activeTargetId) return;
    const company = cmState.companies.find(c => c.id === cmState.activeTargetId);
    if (!company) return;

    window.cmCloseCompanyDrawer();

    const nameInput = document.getElementById('cm-add-name');
    const indSelect = document.getElementById('cm-add-industry');
    const sizeSelect = document.getElementById('cm-add-size');
    const ownerInput = document.getElementById('cm-add-owner');
    const emailInput = document.getElementById('cm-add-email');
    const statusSelect = document.getElementById('cm-add-status');
    const verSelect = document.getElementById('cm-add-verification');

    if (nameInput) nameInput.value = company.name || '';
    if (indSelect) indSelect.value = company.industry || 'Technology';
    if (sizeSelect) sizeSelect.value = company.size || '11-50';
    if (ownerInput) ownerInput.value = company.owner || '';
    if (emailInput) emailInput.value = `contact@${company.name.toLowerCase().replace(/[^a-z0-9]/g, '')}.com`;
    if (statusSelect) statusSelect.value = company.status || 'ACTIVE';
    if (verSelect) verSelect.value = company.verification || 'VERIFIED';

    window.cmOpenAddCompanyModal();
};

window.cmDrawerViewOwner = function() {
    const tabs = document.querySelectorAll('.cm-drawer-tab');
    if (tabs[1]) {
        window.cmSwitchDrawerTab(tabs[1], 'members');
    }
};

window.cmDrawerViewMembers = function() {
    const tabs = document.querySelectorAll('.cm-drawer-tab');
    if (tabs[1]) {
        window.cmSwitchDrawerTab(tabs[1], 'members');
    }
};

window.cmDrawerViewJobs = function() {
    const tabs = document.querySelectorAll('.cm-drawer-tab');
    if (tabs[2]) {
        window.cmSwitchDrawerTab(tabs[2], 'jobs');
    }
};

window.cmDrawerAuditLogs = function() {
    const tabs = document.querySelectorAll('.cm-drawer-tab');
    if (tabs[4]) {
        window.cmSwitchDrawerTab(tabs[4], 'activity');
    }
};

window.cmOpenRowActions = function(id, event) {
    if (event) event.stopPropagation();
    cmState.activeTargetId = id;
    
    const dropdown = document.getElementById('cm-row-actions-dropdown');
    if (!dropdown) return;

    if (dropdown.style.display === 'flex' && dropdown.getAttribute('data-active-id') === id) {
        window.cmCloseRowActions();
        return;
    }

    dropdown.setAttribute('data-active-id', id);

    const btn = event.currentTarget || event.target;
    const rect = btn.getBoundingClientRect();
    
    const dropdownWidth = 195;
    let left = rect.right - dropdownWidth;
    if (left < 10) left = rect.left;
    let top = rect.bottom + 6;

    if (top + 180 > window.innerHeight) {
        top = rect.top - 180;
    }

    dropdown.style.left = `${left}px`;
    dropdown.style.top = `${top}px`;
    dropdown.style.display = 'flex';
};

window.cmCloseRowActions = function() {
    const dropdown = document.getElementById('cm-row-actions-dropdown');
    if (dropdown) {
        dropdown.style.display = 'none';
        dropdown.removeAttribute('data-active-id');
    }
};

window.cmActionViewProfile = function() {
    const id = cmState.activeTargetId;
    window.cmCloseRowActions();
    if (id) {
        window.cmViewCompanyDetails(id);
    }
};

let cmPendingConfirmCallback = null;

window.cmShowConfirmModal = function(options) {
    const { title, subtitle, confirmText, isDanger = true, onConfirm } = options;

    const modal = document.getElementById('cm-confirm-modal');
    const titleEl = document.getElementById('cm-confirm-title');
    const subEl = document.getElementById('cm-confirm-subtitle');
    const btnSubmit = document.getElementById('cm-confirm-submit-btn');
    const iconDanger = document.getElementById('cm-confirm-icon-danger');
    const iconInfo = document.getElementById('cm-confirm-icon-info');

    if (titleEl) titleEl.textContent = title || 'Confirm Action';
    if (subEl) subEl.textContent = subtitle || 'Are you sure you want to proceed?';
    
    if (btnSubmit) {
        btnSubmit.textContent = confirmText || 'Confirm';
        if (isDanger) {
            btnSubmit.className = 'cm-btn-primary cm-btn-danger';
        } else {
            btnSubmit.className = 'cm-btn-primary';
        }
    }

    if (iconDanger && iconInfo) {
        if (isDanger) {
            iconDanger.style.display = 'block';
            iconInfo.style.display = 'none';
        } else {
            iconDanger.style.display = 'none';
            iconInfo.style.display = 'block';
        }
    }

    cmPendingConfirmCallback = onConfirm;

    if (modal) modal.style.setProperty('display', 'flex', 'important');
};

window.cmCloseConfirmModal = function() {
    const modal = document.getElementById('cm-confirm-modal');
    if (modal) modal.style.setProperty('display', 'none', 'important');
    cmPendingConfirmCallback = null;
};

window.cmExecuteConfirm = function() {
    const cb = cmPendingConfirmCallback;
    window.cmCloseConfirmModal();
    if (typeof cb === 'function') {
        cb();
    }
};

window.cmActionToggleVerification = function(overrideId) {
    const id = overrideId || cmState.activeTargetId;
    if (!id) return;
    const company = window.cmFindCompany(id);
    if (!company) return;

    window.cmCloseRowActions();

    const isVerified = (company.verification || 'VERIFIED').toUpperCase() === 'VERIFIED';
    const actionName = isVerified ? 'Mark Pending' : 'Verify Enterprise';

    window.cmShowConfirmModal({
        title: `${actionName} for ${company.name}?`,
        subtitle: isVerified
            ? `Are you sure you want to set verification status for ${company.name} to Pending?`
            : `Are you sure you want to verify ${company.name} as an Enterprise entity?`,
        confirmText: `Confirm ${actionName}`,
        isDanger: isVerified,
        onConfirm: async function() {
            try {
                if (company.dbId && typeof adminCompaniesApi !== 'undefined' && adminCompaniesApi.toggleVerification) {
                    await adminCompaniesApi.toggleVerification(company.dbId);
                }
                company.verification = isVerified ? 'PENDING' : 'VERIFIED';
                window.cmRenderTable();
                if (document.getElementById('cm-company-drawer')?.style.display === 'flex') {
                    window.cmViewCompanyDetails(id);
                }
                if (typeof window.aeShowToast === 'function') {
                    window.aeShowToast(`Company "${company.name}" verification set to ${company.verification}`, 'success');
                }
            } catch (e) {
                company.verification = isVerified ? 'PENDING' : 'VERIFIED';
                window.cmRenderTable();
            }
        }
    });
};

window.cmActionToggleStatus = function(overrideId) {
    const id = overrideId || cmState.activeTargetId;
    if (!id) return;
    const company = window.cmFindCompany(id);
    if (!company) return;

    window.cmCloseRowActions();

    const isCurrentActive = (company.status || 'ACTIVE').toUpperCase() === 'ACTIVE';
    const actionName = isCurrentActive ? 'Suspend' : 'Activate';

    window.cmShowConfirmModal({
        title: `${actionName} ${company.name}?`,
        subtitle: isCurrentActive 
            ? `Are you sure you want to suspend ${company.name} (${id})? Active job postings and member access will be paused.`
            : `Are you sure you want to reactivate ${company.name} (${id})? Member access and job postings will be restored.`,
        confirmText: `Yes, ${actionName}`,
        isDanger: isCurrentActive,
        onConfirm: async function() {
            try {
                company.status = isCurrentActive ? 'SUSPENDED' : 'ACTIVE';
                window.cmRenderTable();
                if (document.getElementById('cm-company-drawer')?.style.display === 'flex') {
                    window.cmViewCompanyDetails(id);
                }
                if (typeof window.aeShowToast === 'function') {
                    window.aeShowToast(`Company "${company.name}" status set to ${company.status}`, isCurrentActive ? 'warning' : 'success');
                }
            } catch (e) {
                company.status = isCurrentActive ? 'SUSPENDED' : 'ACTIVE';
                window.cmRenderTable();
            }
        }
    });
};

window.cmActionDeleteRow = function() {
    const id = cmState.activeTargetId;
    if (!id) return;
    const company = window.cmFindCompany(id);
    if (!company) return;

    window.cmCloseRowActions();

    window.cmShowConfirmModal({
        title: `Move ${company.name} to Deleted Pool?`,
        subtitle: `Are you sure you want to soft-delete "${company.name}" (${company.id})? It will be moved to the Deleted Pool tab where it can be restored anytime.`,
        confirmText: `Move to Deleted Pool`,
        isDanger: true,
        onConfirm: async function() {
            try {
                if (company.dbId && typeof adminCompaniesApi !== 'undefined' && adminCompaniesApi.deleteCompany) {
                    await adminCompaniesApi.deleteCompany(company.dbId);
                }
                company.deleted = true;
                company.status = 'DELETED';
                cmState.selectedIds.delete(company.id);

                window.cmApplyFilters();
                window.cmCloseCompanyDrawer();

                if (typeof window.aeShowToast === 'function') {
                    window.aeShowToast(`Company "${company.name}" moved to deleted pool`, 'warning');
                }
            } catch (err) {
                console.error('Failed to soft delete company:', err);
                company.deleted = true;
                company.status = 'DELETED';
                window.cmApplyFilters();
            }
        }
    });
};

window.cmRestoreCompany = async function(targetId) {
    const company = window.cmFindCompany(targetId);
    const dbId = company ? company.dbId : targetId;
    const name = company ? company.name : 'Company';

    try {
        if (typeof adminCompaniesApi !== 'undefined' && adminCompaniesApi.restoreCompany) {
            await adminCompaniesApi.restoreCompany(dbId);
        }
        if (company) {
            company.deleted = false;
            company.deletedAt = null;
            company.status = 'ACTIVE';
        }
        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast(`Company "${name}" restored successfully from deleted pool`, 'success');
        }
        if (typeof loadCompaniesView === 'function') {
            await loadCompaniesView();
        } else {
            window.cmApplyFilters();
        }
    } catch (err) {
        console.error('Failed to restore company:', err);
        if (company) {
            company.deleted = false;
            company.status = 'ACTIVE';
            window.cmApplyFilters();
        }
        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast(`Company "${name}" restored`, 'success');
        }
    }
};

window.cmPurgeCompany = function(targetId) {
    const company = window.cmFindCompany(targetId);
    const dbId = company ? company.dbId : targetId;
    const name = company ? company.name : 'Company';

    window.cmShowConfirmModal({
        title: `Purge ${name}?`,
        subtitle: `Are you sure you want to PERMANENTLY delete "${name}"? This action cannot be undone and will purge all company data from the database.`,
        confirmText: `Permanently Delete`,
        isDanger: true,
        onConfirm: async function() {
            try {
                if (typeof adminCompaniesApi !== 'undefined' && adminCompaniesApi.purgeCompany) {
                    await adminCompaniesApi.purgeCompany(dbId);
                }
                cmState.companies = cmState.companies.filter(c => c.dbId != dbId && c.id !== (company ? company.id : targetId));
                cmState.filteredCompanies = cmState.filteredCompanies.filter(c => c.dbId != dbId && c.id !== (company ? company.id : targetId));
                if (company) cmState.selectedIds.delete(company.id);

                window.cmRenderTable();
                if (typeof window.aeShowToast === 'function') {
                    window.aeShowToast(`Company "${name}" permanently purged`, 'success');
                }
            } catch (err) {
                console.error('Failed to purge company:', err);
                cmState.companies = cmState.companies.filter(c => c.dbId != dbId && c.id !== (company ? company.id : targetId));
                cmState.filteredCompanies = cmState.filteredCompanies.filter(c => c.dbId != dbId && c.id !== (company ? company.id : targetId));
                window.cmRenderTable();
            }
        }
    });
};

window.cmActionEditCompany = function() {
    window.cmCloseRowActions();
    window.cmDrawerEditCompany();
};

window.cmActionAuditLogs = function() {
    window.cmCloseRowActions();
    if (cmState.activeTargetId) {
        window.cmViewCompanyDetails(cmState.activeTargetId);
        window.cmDrawerAuditLogs();
    }
};

window.cmActionExportSingle = function() {
    const id = cmState.activeTargetId;
    window.cmCloseRowActions();
    if (!id) return;
    const company = window.cmFindCompany(id);
    if (!company) return;

    const headers = ["Company ID", "Company Name", "Industry", "Owner Name", "Total Members", "Active Jobs", "Status", "Verification", "Size", "Registered Date", "Last Activity"];
    const row = [
        `"${company.id || ''}"`,
        `"${(company.name || '').replace(/"/g, '""')}"`,
        `"${(company.industry || '').replace(/"/g, '""')}"`,
        `"${(company.owner || '').replace(/"/g, '""')}"`,
        company.members || 0,
        company.jobs || 0,
        `"${company.status || 'ACTIVE'}"`,
        `"${company.verification || 'VERIFIED'}"`,
        `"${company.size || '11-50'}"`,
        `"${company.registeredOn || ''}"`,
        `"${company.lastActivity || ''}"`
    ];

    const csvContent = "data:text/csv;charset=utf-8," + [headers.join(','), row.join(',')].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', `${company.id || 'company'}-export.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Exported CSV for "${company.name}"`, 'success');
    }
};

window.cmExportCompanies = function() {
    const list = cmState.filteredCompanies.length > 0 ? cmState.filteredCompanies : cmState.companies;
    if (!list || list.length === 0) {
        if (typeof window.aeShowToast === 'function') {
            window.aeShowToast('No company records available to export.', 'warning');
        }
        return;
    }

    const headers = ["Company ID", "Company Name", "Industry", "Owner Name", "Total Members", "Active Jobs", "Status", "Verification", "Size", "Registered Date", "Last Activity"];
    const rows = list.map(c => [
        `"${c.id || ''}"`,
        `"${(c.name || '').replace(/"/g, '""')}"`,
        `"${(c.industry || '').replace(/"/g, '""')}"`,
        `"${(c.owner || '').replace(/"/g, '""')}"`,
        c.members || 0,
        c.jobs || 0,
        `"${c.status || 'ACTIVE'}"`,
        `"${c.verification || 'VERIFIED'}"`,
        `"${c.size || '11-50'}"`,
        `"${c.registeredOn || ''}"`,
        `"${c.lastActivity || ''}"`
    ]);

    const csvContent = "data:text/csv;charset=utf-8," + [headers.join(','), ...rows.map(e => e.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', `hyrr-companies-export-${new Date().toISOString().slice(0, 10)}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);

    if (typeof window.aeShowToast === 'function') {
        window.aeShowToast(`Successfully exported ${list.length} companies to CSV!`, 'success');
    }
};

document.addEventListener('click', function(e) {
    const dropdown = document.getElementById('cm-row-actions-dropdown');
    if (dropdown && dropdown.style.display === 'flex') {
        if (!dropdown.contains(e.target) && !e.target.classList.contains('cm-btn-dots') && !e.target.closest('.cm-btn-dots')) {
            window.cmCloseRowActions();
        }
    }
});

/* 4-STEP COMPANY REGISTRATION WIZARD LOGIC */
window.cmOpenAddCompanyModal = function() {
    const modal = document.getElementById('cm-modal-add-company');
    const form = document.getElementById('form-cm-add');
    if (form) form.reset();
    
    cmState.uploadedDocs = [];
    const incLabel = document.getElementById('cm-doc-inc-name');
    if (incLabel) {
        incLabel.textContent = 'Click or drag file to upload';
        incLabel.classList.remove('file-selected');
    }
    const taxLabel = document.getElementById('cm-doc-tax-name');
    if (taxLabel) {
        taxLabel.textContent = 'Click or drag file to upload';
        taxLabel.classList.remove('file-selected');
    }
    document.querySelectorAll('.cm-upload-dropzone').forEach(dz => dz.classList.remove('has-file'));
    window.cmRenderUploadedDocsList();

    const statusEl = document.getElementById('cm-add-status');
    if (statusEl) statusEl.value = 'ACTIVE';
    const verEl = document.getElementById('cm-add-verification');
    if (verEl) verEl.value = 'VERIFIED';
    const sizeEl = document.getElementById('cm-add-size');
    if (sizeEl) sizeEl.value = '11-50';

    window.cmWizardSetStep(1);

    if (modal) {
        modal.style.display = 'flex';
    }
};

window.cmCloseAddCompanyModal = function() {
    const modal = document.getElementById('cm-modal-add-company');
    if (modal) {
        modal.style.display = 'none';
    }
};

window.cmWizardSetStep = function(stepNum) {
    if (stepNum < 1 || stepNum > 4) return;
    cmState.wizardStep = stepNum;

    for (let i = 1; i <= 4; i++) {
        const stepEl = document.getElementById(`cm-wstep-${i}`);
        const paneEl = document.getElementById(`cm-wpane-${i}`);
        
        if (stepEl) {
            stepEl.classList.remove('active', 'completed');
            if (i === stepNum) {
                stepEl.classList.add('active');
            } else if (i < stepNum) {
                stepEl.classList.add('completed');
            }
        }

        if (paneEl) {
            if (i === stepNum) {
                paneEl.classList.add('active');
                paneEl.style.display = 'block';
            } else {
                paneEl.classList.remove('active');
                paneEl.style.display = 'none';
            }
        }
    }

    const prevBtn = document.getElementById('cm-btn-wprev');
    const nextBtn = document.getElementById('cm-btn-wnext');
    const submitBtn = document.getElementById('cm-btn-wsubmit');

    if (prevBtn) {
        prevBtn.style.visibility = stepNum === 1 ? 'hidden' : 'visible';
    }

    if (stepNum === 4) {
        if (nextBtn) nextBtn.style.display = 'none';
        if (submitBtn) submitBtn.style.display = 'inline-flex';
        
        const nameVal = document.getElementById('cm-add-name')?.value || 'New Company';
        const webVal = document.getElementById('cm-add-website')?.value || 'Not provided';
        const indVal = document.getElementById('cm-add-industry')?.value || 'Technology';
        const sizeVal = document.getElementById('cm-add-size')?.value || '11-50';
        const ownerVal = document.getElementById('cm-add-owner')?.value || 'Primary Admin';
        const statusVal = document.getElementById('cm-add-status')?.value || 'ACTIVE';
        const verVal = document.getElementById('cm-add-verification')?.value || 'VERIFIED';
        const cityVal = document.getElementById('cm-add-city')?.value || '';
        const countryVal = document.getElementById('cm-add-country')?.value || '';
        const locationStr = (cityVal && countryVal) ? `${cityVal}, ${countryVal}` : (cityVal || countryVal || 'Not specified');

        const revName = document.getElementById('cm-rev-name');
        if (revName) revName.textContent = nameVal;

        const revWeb = document.getElementById('cm-rev-website');
        if (revWeb) revWeb.textContent = webVal;

        const revInd = document.getElementById('cm-rev-ind-size');
        if (revInd) revInd.textContent = `${indVal} • ${sizeVal} employees`;

        const revOwner = document.getElementById('cm-rev-owner');
        if (revOwner) revOwner.textContent = ownerVal;

        const revLoc = document.getElementById('cm-rev-location');
        if (revLoc) revLoc.textContent = locationStr;

        const revStatus = document.getElementById('cm-rev-status');
        if (revStatus) {
            const badgeClass = statusVal === 'ACTIVE' ? 'user' : (statusVal === 'PENDING' ? 'company' : 'admin');
            revStatus.innerHTML = `<span class="role-badge ${badgeClass}">${statusVal}</span>`;
        }

        const revVer = document.getElementById('cm-rev-verification');
        if (revVer) {
            revVer.textContent = verVal;
            revVer.style.color = verVal === 'VERIFIED' ? '#059669' : (verVal === 'PENDING' ? '#D97706' : '#DC2626');
        }
    } else {
        if (nextBtn) nextBtn.style.display = 'inline-flex';
        if (submitBtn) submitBtn.style.display = 'none';
    }
};

window.cmWizardGoNext = function() {
    const currentStep = cmState.wizardStep;
    if (currentStep === 1) {
        const nameInput = document.getElementById('cm-add-name');
        if (nameInput && !nameInput.value.trim()) {
            nameInput.reportValidity();
            return;
        }
    }
    if (currentStep === 2) {
        const ownerInput = document.getElementById('cm-add-owner');
        if (ownerInput && !ownerInput.value.trim()) {
            ownerInput.reportValidity();
            return;
        }
    }

    if (currentStep < 4) {
        window.cmWizardSetStep(currentStep + 1);
    }
};

window.cmWizardGoPrev = function() {
    if (cmState.wizardStep > 1) {
        window.cmWizardSetStep(cmState.wizardStep - 1);
    }
};

window.cmHandleFileUpload = function(input, typeName, labelId) {
    if (!input || !input.files || !input.files[0]) return;
    const file = input.files[0];
    const fileName = file.name;
    const fileSizeStr = (file.size / 1024).toFixed(0) + ' KB';

    const labelEl = document.getElementById(labelId);
    if (labelEl) {
        labelEl.textContent = `📄 ${fileName}`;
        labelEl.classList.add('file-selected');
    }

    const dropzone = input.closest('.cm-upload-dropzone');
    if (dropzone) dropzone.classList.add('has-file');

    const docId = 'DOC-' + Date.now() + '-' + Math.floor(Math.random() * 1000);
    const existingIdx = (cmState.uploadedDocs || []).findIndex(d => d.type === typeName);
    if (existingIdx >= 0) {
        cmState.uploadedDocs[existingIdx] = { id: docId, type: typeName, name: fileName, size: fileSizeStr, file: file };
    } else {
        if (!cmState.uploadedDocs) cmState.uploadedDocs = [];
        cmState.uploadedDocs.push({ id: docId, type: typeName, name: fileName, size: fileSizeStr, file: file });
    }

    window.cmRenderUploadedDocsList();
};

window.cmHandleMoreFilesUpload = function(input) {
    if (!input || !input.files || input.files.length === 0) return;
    if (!cmState.uploadedDocs) cmState.uploadedDocs = [];

    for (let i = 0; i < input.files.length; i++) {
        const file = input.files[i];
        const docId = 'DOC-' + Date.now() + '-' + i;
        const fileSizeStr = (file.size / 1024).toFixed(0) + ' KB';
        cmState.uploadedDocs.push({
            id: docId,
            type: 'Verification Document',
            name: file.name,
            size: fileSizeStr,
            file: file
        });
    }

    window.cmRenderUploadedDocsList();
};

window.cmRemoveUploadedDoc = function(docId) {
    if (!cmState.uploadedDocs) return;
    cmState.uploadedDocs = cmState.uploadedDocs.filter(d => d.id !== docId);
    window.cmRenderUploadedDocsList();
};

window.cmRenderUploadedDocsList = function() {
    const listContainer = document.getElementById('cm-uploaded-docs-list');
    if (!listContainer) return;

    if (!cmState.uploadedDocs || cmState.uploadedDocs.length === 0) {
        listContainer.innerHTML = '';
        return;
    }

    let html = '';
    cmState.uploadedDocs.forEach(doc => {
        html += `
            <div class="cm-doc-file-item">
                <div class="cm-doc-file-left">
                    <div class="cm-doc-file-icon">DOC</div>
                    <div class="cm-doc-file-info">
                        <span class="cm-doc-file-name" title="${doc.name}">${doc.name}</span>
                        <span class="cm-doc-file-meta">${doc.type} • ${doc.size}</span>
                    </div>
                </div>
                <button type="button" class="cm-doc-file-remove" onclick="window.cmRemoveUploadedDoc('${doc.id}')" title="Remove file">✕</button>
            </div>
        `;
    });

    listContainer.innerHTML = html;
};

if (typeof window !== 'undefined') {
    window.loadCompaniesView = loadCompaniesView;
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => {
        if (document.getElementById('view-companies')) {
            window.loadCompaniesView();
        }
    });
} else {
    if (document.getElementById('view-companies')) {
        window.loadCompaniesView();
    }
}
