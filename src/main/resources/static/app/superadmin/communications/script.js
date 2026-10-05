/**
 * HYRR Super Admin - Communications Script
 * Feature: static/app/superadmin/communications/
 */
let allTemplates = [];

document.addEventListener('DOMContentLoaded', async () => {
    initCommModals();
    await loadTemplates();
    initCommCharts();
    initCommFilters();
});

function initCommModals() {
    const createModal = document.getElementById('comm-create-modal');
    const catModal = document.getElementById('comm-category-modal');

    const btnOpenCreate = document.querySelector('.sa-header-actions button:first-child');
    const btnOpenCat = document.querySelector('.sa-header-actions button:last-child');

    const btnCloseCreate = document.getElementById('btnCloseCreateCommModal');
    const btnCancelCreate = document.getElementById('btnCancelCreateCommModal');
    const btnSubmitCreate = document.getElementById('btnSubmitCreateComm');

    const btnCloseCat = document.getElementById('btnCloseCatModal');
    const btnDoneCat = document.getElementById('btnDoneCatModal');

    const openModal = (m) => {
        if (m) {
            m.classList.remove('hidden');
            m.classList.add('active', 'show');
        }
    };

    const closeModal = (m) => {
        if (m) {
            m.classList.remove('active', 'show');
            m.classList.add('hidden');
        }
    };

    if (btnOpenCreate) btnOpenCreate.addEventListener('click', () => openModal(createModal));
    if (btnCloseCreate) btnCloseCreate.addEventListener('click', () => closeModal(createModal));
    if (btnCancelCreate) btnCancelCreate.addEventListener('click', () => closeModal(createModal));

    if (btnOpenCat) btnOpenCat.addEventListener('click', () => openModal(catModal));
    if (btnCloseCat) btnCloseCat.addEventListener('click', () => closeModal(catModal));
    if (btnDoneCat) btnDoneCat.addEventListener('click', () => closeModal(catModal));

    if (btnSubmitCreate) {
        btnSubmitCreate.addEventListener('click', () => {
            const name = document.getElementById('add-tpl-name')?.value || 'NEW_TEMPLATE';
            const category = document.getElementById('add-tpl-category')?.value || 'Authentication';
            const subject = document.getElementById('add-tpl-subject')?.value || 'Notification';
            const key = name.toUpperCase().replace(/[^A-Z0-9]+/g, '_');

            const newTpl = {
                id: Date.now(),
                templateKey: key,
                subject,
                category,
                status: 'Active',
                updatedAt: 'Just now'
            };

            allTemplates.unshift(newTpl);
            renderTemplatesTable(allTemplates);
            closeModal(createModal);
        });
    }
}

async function loadTemplates() {
    allTemplates = await window.CommunicationsAPI.fetchTemplates();
    renderTemplatesTable(allTemplates);
}

function renderTemplatesTable(list) {
    const tbody = document.getElementById('commTableBody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:2rem; color:#64748b;">No email templates found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = list.map((t, idx) => {
        const isSelected = t.templateKey === 'OTP_VERIFICATION';
        let statusClass = 'active';
        if (t.status === 'Draft') statusClass = 'draft';

        return `
            <tr class="${isSelected ? 'selected-row' : ''}">
                <td><input type="checkbox" ${isSelected ? 'checked' : ''}></td>
                <td class="sa-template-key-cell">${t.templateKey}</td>
                <td class="sa-template-subject-cell">${t.subject}</td>
                <td style="color:#475569;">${t.category}</td>
                <td><span class="sa-status-pill-comm ${statusClass}">${t.status}</span></td>
                <td style="color:#64748b; font-size:0.75rem;">${t.updatedAt}</td>
                <td>
                    <div style="display:flex; align-items:center; gap:0.4rem;">
                        <button class="sa-btn-edit-sm">Edit</button>
                        <button class="sa-btn-tb-more">&bull;&bull;&bull;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function initCommFilters() {
    const searchInput = document.getElementById('searchCommInput');
    const catSelect = document.getElementById('filterCommCategory');
    const statusSelect = document.getElementById('filterCommStatus');
    const btnReset = document.getElementById('btnResetCommFilters');

    const filterHandler = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedCat = catSelect ? catSelect.value : 'ALL';
        const selectedStatus = statusSelect ? statusSelect.value : 'ALL';

        const filtered = allTemplates.filter(t => {
            const matchesQuery = !query || t.templateKey.toLowerCase().includes(query) || t.subject.toLowerCase().includes(query);
            const matchesCat = selectedCat === 'ALL' || t.category === selectedCat;
            const matchesStatus = selectedStatus === 'ALL' || t.status === selectedStatus;
            return matchesQuery && matchesCat && matchesStatus;
        });

        renderTemplatesTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (catSelect) catSelect.addEventListener('change', filterHandler);
    if (statusSelect) statusSelect.addEventListener('change', filterHandler);

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (catSelect) catSelect.value = 'ALL';
            if (statusSelect) statusSelect.value = 'ALL';
            renderTemplatesTable(allTemplates);
        });
    }
}

function initCommCharts() {
    // Template Stats (Doughnut Chart)
    const ctxStats = document.getElementById('chartTemplateStats');
    if (ctxStats) {
        new Chart(ctxStats, {
            type: 'doughnut',
            data: {
                labels: ['Active', 'Draft', 'Inactive'],
                datasets: [{
                    data: [83.3, 8.3, 8.3],
                    backgroundColor: ['#10b981', '#eab308', '#ef4444'],
                    borderWidth: 2,
                    borderColor: '#ffffff'
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                cutout: '72%',
                plugins: {
                    legend: { display: false }
                }
            }
        });
    }
}
