/**
 * HYRR Super Admin - Reports Script
 * Feature: static/app/superadmin/reports/
 */
let allReports = [];

document.addEventListener('DOMContentLoaded', async () => {
    await loadReports();
    initReportFilters();
});

async function loadReports() {
    allReports = await window.ReportsAPI.fetchReportsList();
    renderReportsTable(allReports);
}

function renderReportsTable(reports) {
    const tbody = document.getElementById('reportsTableBody');
    if (!tbody) return;

    if (!reports || reports.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:2rem; color:#64748b;">No reports found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = reports.map((rep, index) => {
        let statusClass = 'completed';
        if (rep.status === 'In Progress') statusClass = 'in-progress';
        if (rep.status === 'Pending') statusClass = 'pending';
        if (rep.status === 'Failed') statusClass = 'failed';

        let actionBtnHtml = `<button class="sa-btn-tb-download" onclick="exportReport('${rep.type}', '${rep.format.toLowerCase()}')">Download</button>`;
        if (rep.status === 'In Progress' || rep.status === 'Pending') {
            actionBtnHtml = `<button class="sa-btn-tb-view">View</button>`;
        } else if (rep.status === 'Failed') {
            actionBtnHtml = `<button class="sa-btn-tb-retry" onclick="exportReport('${rep.type}', '${rep.format.toLowerCase()}')">Retry</button>`;
        }

        return `
            <tr>
                <td><input type="checkbox" ${index < 5 ? 'checked' : ''}></td>
                <td style="color:#64748b; font-weight:600;">${rep.id}</td>
                <td class="sa-report-name-cell">${rep.name}</td>
                <td style="color:#475569;">${rep.type}</td>
                <td style="color:#64748b; font-weight:500;">${rep.format}</td>
                <td><span class="sa-status-pill-rep ${statusClass}">${rep.status}</span></td>
                <td style="color:#475569;">${rep.generatedBy}</td>
                <td style="color:#64748b; font-size:0.75rem;">${rep.createdAt}</td>
                <td>
                    <div style="display:flex; align-items:center; gap:0.4rem;">
                        ${actionBtnHtml}
                        <button class="sa-btn-tb-more">&bull;&bull;&bull;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function initReportFilters() {
    const searchInput = document.getElementById('searchReportsInput');
    const typeSelect = document.getElementById('filterReportType');
    const statusSelect = document.getElementById('filterReportStatus');

    const filterHandler = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedType = typeSelect ? typeSelect.value : 'ALL';
        const selectedStatus = statusSelect ? statusSelect.value : 'ALL';

        const filtered = allReports.filter(rep => {
            const matchesQuery = !query || rep.name.toLowerCase().includes(query) || rep.type.toLowerCase().includes(query);
            const matchesType = selectedType === 'ALL' || rep.type === selectedType;
            const matchesStatus = selectedStatus === 'ALL' || rep.status === selectedStatus;
            return matchesQuery && matchesType && matchesStatus;
        });

        renderReportsTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (typeSelect) typeSelect.addEventListener('change', filterHandler);
    if (statusSelect) statusSelect.addEventListener('change', filterHandler);
}

async function exportReport(type, format) {
    await window.ReportsAPI.generateReport(type, format);
}
