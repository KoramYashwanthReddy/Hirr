document.addEventListener('DOMContentLoaded', async function() {
    const companyId = localStorage.getItem('current_company_id') || 100;

    const loadingEl = document.getElementById('exceptions-loading');
    const contentEl = document.getElementById('exceptions-content');
    const tableBody = document.getElementById('exceptions-table-body');
    const emptyEl = document.getElementById('exceptions-empty');
    const filterStatus = document.getElementById('filter-status');

    // KPI Elements
    const kpiActiveCount = document.getElementById('kpi-active-count');
    const kpiGracePeriod = document.getElementById('kpi-grace-period');
    const kpiGraceSub = document.getElementById('kpi-grace-period-sub');
    const kpiEffectiveSeats = document.getElementById('kpi-effective-seats');
    const kpiSuspensionExempt = document.getElementById('kpi-suspension-exempt');

    // Banner Elements
    const bannerTitle = document.getElementById('effective-banner-title');
    const bannerDesc = document.getElementById('effective-banner-desc');
    const bannerTags = document.getElementById('effective-tags');

    // Modal Elements
    const btnOpenModal = document.getElementById('btn-open-request-modal');
    const modalRequest = document.getElementById('modal-request-exception');
    const btnCloseModal = document.getElementById('btn-close-request-modal');
    const btnCancelModal = document.getElementById('btn-cancel-request-modal');
    const formRequest = document.getElementById('form-request-exception');
    const selectType = document.getElementById('req-exception-type');
    const groupFeature = document.getElementById('group-feature');
    const groupQuota = document.getElementById('group-quota');
    const groupSeats = document.getElementById('group-seats');

    // Prepopulate date fields
    const now = new Date();
    document.getElementById('req-effective-from').value = now.toISOString().slice(0, 16);
    const thirtyDays = new Date(now.getTime() + (30 * 24 * 60 * 60 * 1000));
    document.getElementById('req-effective-to').value = thirtyDays.toISOString().slice(0, 16);

    // Dynamic resource inputs in modal
    selectType.addEventListener('change', function() {
        const val = this.value;
        groupFeature.style.display = (val === 'FEATURE_GRANT') ? 'block' : 'none';
        groupQuota.style.display = (val === 'QUOTA_INCREASE') ? 'block' : 'none';
        groupSeats.style.display = (val === 'SEAT_LIMIT_EXCEPTION') ? 'block' : 'none';
    });

    btnOpenModal.addEventListener('click', () => modalRequest.style.display = 'flex');
    btnCloseModal.addEventListener('click', () => modalRequest.style.display = 'none');
    btnCancelModal.addEventListener('click', () => modalRequest.style.display = 'none');

    // Form submit
    formRequest.addEventListener('submit', async function(e) {
        e.preventDefault();
        const payload = {
            exceptionType: selectType.value,
            title: document.getElementById('req-title').value.trim(),
            justification: document.getElementById('req-justification').value.trim(),
            targetFeatureCode: document.getElementById('req-feature-code').value.trim() || null,
            requestedQuotaLimit: document.getElementById('req-quota-limit').value ? parseFloat(document.getElementById('req-quota-limit').value) : null,
            requestedSeatLimit: document.getElementById('req-seat-limit').value ? parseInt(document.getElementById('req-seat-limit').value) : null,
            effectiveFrom: document.getElementById('req-effective-from').value,
            effectiveTo: document.getElementById('req-effective-to').value || null
        };

        try {
            await ExceptionsApi.requestException(companyId, payload);
            modalRequest.style.display = 'none';
            formRequest.reset();
            alert('Exception request submitted successfully!');
            await loadData();
        } catch (err) {
            alert('Error: ' + err.message);
        }
    });

    filterStatus.addEventListener('change', () => loadExceptions());

    async function loadData() {
        try {
            loadingEl.style.display = 'block';
            contentEl.style.display = 'none';

            // 1. Load Effective Access
            const access = await ExceptionsApi.getEffectiveAccess(companyId);
            renderEffectiveAccess(access);

            // 2. Load Exceptions List
            await loadExceptions();

            loadingEl.style.display = 'none';
            contentEl.style.display = 'block';
        } catch (err) {
            loadingEl.innerHTML = `<p style="color:#ef4444;">Failed to load data: ${err.message}</p>`;
        }
    }

    function renderEffectiveAccess(access) {
        bannerTitle.textContent = `Effective Subscription State: ${access.effectiveStatus}`;
        bannerDesc.textContent = access.explanation || 'Standard subscription policy applies.';

        bannerTags.innerHTML = '';
        if (access.suspensionExempt) {
            bannerTags.innerHTML += '<span class="co-tag" style="background:rgba(234,179,8,0.2);color:#FACC15;">SUSPENSION EXEMPT</span>';
        }
        if (access.effectiveStatus === 'ACCESS_EXTENDED') {
            bannerTags.innerHTML += '<span class="co-tag" style="background:rgba(59,130,246,0.2);color:#60A5FA;">ACCESS EXTENDED</span>';
        }
        bannerTags.innerHTML += '<span class="co-tag" style="background:rgba(34,197,94,0.15);color:#4ADE80;">FINANCIAL INTEGRITY VERIFIED</span>';

        kpiActiveCount.textContent = access.activeExceptionCount || 0;
        kpiGracePeriod.textContent = access.effectiveGracePeriodEndDate
            ? new Date(access.effectiveGracePeriodEndDate).toLocaleDateString()
            : '—';
        kpiGraceSub.textContent = access.effectiveGracePeriodEndDate !== access.standardGracePeriodEndDate
            ? 'Extended by exception'
            : 'Standard policy';

        kpiEffectiveSeats.textContent = access.effectiveSeatLimit || access.standardSeatLimit || '—';
        kpiSuspensionExempt.textContent = access.suspensionExempt ? 'YES' : 'NO';
        kpiSuspensionExempt.style.color = access.suspensionExempt ? '#FACC15' : '#F8FAFC';
    }

    async function loadExceptions() {
        const status = filterStatus.value || null;
        const page = await ExceptionsApi.listExceptions(companyId, status);
        const items = page.content || [];

        tableBody.innerHTML = '';
        if (items.length === 0) {
            emptyEl.style.display = 'block';
            return;
        }
        emptyEl.style.display = 'none';

        items.forEach(item => {
            const tr = document.createElement('tr');

            const windowText = item.effectiveFrom
                ? `${new Date(item.effectiveFrom).toLocaleDateString()} &rarr; ${item.effectiveTo ? new Date(item.effectiveTo).toLocaleDateString() : 'Permanent'}`
                : '—';

            let resourceText = '—';
            if (item.targetFeatureCode) resourceText = `Feature: <strong>${item.targetFeatureCode}</strong>`;
            else if (item.requestedSeatLimit) resourceText = `Seats: <strong>${item.requestedSeatLimit}</strong>`;
            else if (item.requestedQuotaLimit) resourceText = `Quota: <strong>${item.requestedQuotaLimit}</strong>`;

            let actionHtml = '—';
            if (item.status === 'DRAFT' || item.status === 'PENDING_APPROVAL' || item.status === 'PENDING_REVIEW') {
                actionHtml = `<button class="co-btn-secondary btn-cancel-exc" data-id="${item.id}" style="padding:4px 8px;font-size:0.75rem;">Cancel</button>`;
            }

            tr.innerHTML = `
                <td><strong>${item.exceptionNumber}</strong></td>
                <td>
                    <div><span class="co-tag">${item.category}</span></div>
                    <small style="color:#94a3b8;">${item.exceptionType}</small>
                </td>
                <td>
                    <div style="font-weight:600;color:#F8FAFC;">${item.title}</div>
                    <div style="font-size:0.8rem;color:#94a3b8;">${item.justification || ''}</div>
                </td>
                <td>${resourceText}</td>
                <td><small>${windowText}</small></td>
                <td><span class="co-badge-status status-${item.status}">${item.status}</span></td>
                <td>${actionHtml}</td>
            `;
            tableBody.appendChild(tr);
        });

        document.querySelectorAll('.btn-cancel-exc').forEach(btn => {
            btn.addEventListener('click', async function() {
                const id = this.getAttribute('data-id');
                if (confirm('Cancel this exception request?')) {
                    try {
                        await ExceptionsApi.cancelException(companyId, id);
                        await loadData();
                    } catch (err) {
                        alert('Error: ' + err.message);
                    }
                }
            });
        });
    }

    await loadData();
});
