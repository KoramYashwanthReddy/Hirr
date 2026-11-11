/**
 * Operations Dashboard UI logic for Module 32 — Recruitment Event Integration & Reliable Event Processing
 */
import RecruitmentEventsApi from './recruitment-events.api.js';

export class RecruitmentEventsDashboard {
    constructor(containerElement, options = {}) {
        this.container = containerElement;
        this.options = options;
        this.api = options.api || RecruitmentEventsApi;
        this.metrics = null;
        this.failures = [];
        this.showResolved = false;
        this.pollInterval = null;
    }

    async init() {
        this.bindEvents();
        await this.loadAll();
        if (this.options.autoRefresh) {
            this.pollInterval = setInterval(() => this.loadAll(), this.options.refreshIntervalMs || 10000);
        }
    }

    destroy() {
        if (this.pollInterval) {
            clearInterval(this.pollInterval);
            this.pollInterval = null;
        }
    }

    bindEvents() {
        const refreshBtn = this.container.querySelector('#btn-refresh');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', () => this.loadAll());
        }

        const dispatchBtn = this.container.querySelector('#btn-dispatch-pending');
        if (dispatchBtn) {
            dispatchBtn.addEventListener('click', () => this.handleDispatchPending());
        }

        const chkResolved = this.container.querySelector('#chk-show-resolved');
        if (chkResolved) {
            chkResolved.addEventListener('change', (e) => {
                this.showResolved = e.target.checked;
                this.loadFailures();
            });
        }

        const closeModalBtn = this.container.querySelector('#btn-close-modal');
        if (closeModalBtn) {
            closeModalBtn.addEventListener('click', () => this.hideModal());
        }
    }

    async loadAll() {
        await Promise.all([
            this.loadMetrics(),
            this.loadFailures()
        ]);
    }

    async loadMetrics() {
        try {
            const data = await this.api.getMetrics();
            this.metrics = data;
            this.renderMetrics(data);
        } catch (err) {
            console.error('Failed to load recruitment event metrics:', err);
        }
    }

    renderMetrics(metrics) {
        if (!metrics) return;
        const setVal = (id, val) => {
            const el = this.container.querySelector(`#${id}`);
            if (el) el.textContent = val !== undefined ? val : '0';
        };

        setVal('val-pending', metrics.pendingOutboxCount);
        setVal('val-dispatched', metrics.dispatchedOutboxCount);
        setVal('val-failed', metrics.failedOutboxCount);
        setVal('val-dead-letter', metrics.deadLetterCount);
        setVal('val-unresolved', metrics.unresolvedFailuresCount);
    }

    async loadFailures() {
        try {
            const resolvedParam = this.showResolved ? null : false;
            const pageData = await this.api.getFailures(resolvedParam, 0, 50);
            this.failures = pageData && pageData.content ? pageData.content : [];
            this.renderFailures(this.failures);
        } catch (err) {
            console.error('Failed to load recruitment event failures:', err);
            const tbody = this.container.querySelector('#failures-table-body');
            if (tbody) {
                tbody.innerHTML = `<tr><td colspan="8" class="empty-state">Failed to load failures: ${err.message}</td></tr>`;
            }
        }
    }

    renderFailures(failures) {
        const tbody = this.container.querySelector('#failures-table-body');
        if (!tbody) return;

        if (!failures || failures.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" class="empty-state">No quarantined event failures found. All delivery streams healthy.</td></tr>';
            return;
        }

        tbody.innerHTML = failures.map(f => `
            <tr data-failure-id="${f.id}">
                <td><code>${f.eventId || ''}</code></td>
                <td><strong>${f.eventType || ''}</strong></td>
                <td><span class="badge ${this.getClassificationBadgeClass(f.failureClassification)}">${f.failureClassification || 'UNKNOWN'}</span></td>
                <td>${f.attemptCount || 1}</td>
                <td>${this.escapeHtml((f.errorMessage || '').substring(0, 80))}${f.errorMessage && f.errorMessage.length > 80 ? '...' : ''}</td>
                <td>${this.formatDate(f.createdAt)}</td>
                <td>
                    <span class="badge ${f.resolved ? 'badge-resolved' : 'badge-unresolved'}">
                        ${f.resolved ? 'RESOLVED' : 'ACTIVE'}
                    </span>
                </td>
                <td>
                    <div style="display: flex; gap: 6px;">
                        <button class="btn btn-secondary btn-sm btn-inspect" data-id="${f.id}">Inspect</button>
                        ${!f.resolved ? `<button class="btn btn-primary btn-sm btn-retry" data-id="${f.id}">Retry</button>` : ''}
                    </div>
                </td>
            </tr>
        `).join('');

        tbody.querySelectorAll('.btn-inspect').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.target.getAttribute('data-id');
                this.inspectFailure(id);
            });
        });

        tbody.querySelectorAll('.btn-retry').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.target.getAttribute('data-id');
                this.retryFailure(id);
            });
        });
    }

    async inspectFailure(id) {
        try {
            const failure = await this.api.getFailureById(id);
            this.showModal(`
                <div>
                    <p><strong>Event ID:</strong> <code>${failure.eventId}</code></p>
                    <p><strong>Type:</strong> ${failure.eventType} (Aggregate: ${failure.aggregateType} #${failure.aggregateId || 'N/A'})</p>
                    <p><strong>Classification:</strong> <span class="badge ${this.getClassificationBadgeClass(failure.failureClassification)}">${failure.failureClassification}</span></p>
                    <p><strong>Attempts:</strong> ${failure.attemptCount}</p>
                    <p><strong>Error Message:</strong></p>
                    <div class="code-block">${this.escapeHtml(failure.errorMessage || 'N/A')}</div>
                    ${failure.payloadSnapshot ? `
                        <p style="margin-top: 12px;"><strong>Payload Snapshot:</strong></p>
                        <div class="code-block">${this.escapeHtml(failure.payloadSnapshot)}</div>
                    ` : ''}
                    ${failure.stackTrace ? `
                        <p style="margin-top: 12px;"><strong>Stack Trace:</strong></p>
                        <div class="code-block">${this.escapeHtml(failure.stackTrace)}</div>
                    ` : ''}
                </div>
            `);
        } catch (err) {
            alert('Failed to load failure details: ' + err.message);
        }
    }

    async retryFailure(id) {
        const confirmRetry = confirm(`Trigger manual retry for event failure #${id}?`);
        if (!confirmRetry) return;

        try {
            const res = await this.api.retryFailure(id, { resolutionNotes: 'Authorized manual operational retry' });
            alert(`Retry executed. Result status: ${res.status} (${res.message})`);
            await this.loadAll();
        } catch (err) {
            alert('Retry failed: ' + err.message);
        }
    }

    async handleDispatchPending() {
        try {
            const res = await this.api.dispatchPending(50);
            alert(`Dispatched ${res.dispatchedCount} events (${res.scannedCount} scanned, ${res.failedCount} failed) in ${res.executionTimeMs}ms`);
            await this.loadAll();
        } catch (err) {
            alert('Manual dispatch failed: ' + err.message);
        }
    }

    showModal(htmlContent) {
        const modal = this.container.querySelector('#diagnostic-modal');
        const body = this.container.querySelector('#modal-body-content');
        if (modal && body) {
            body.innerHTML = htmlContent;
            modal.style.display = 'flex';
        }
    }

    hideModal() {
        const modal = this.container.querySelector('#diagnostic-modal');
        if (modal) modal.style.display = 'none';
    }

    getClassificationBadgeClass(classification) {
        switch (classification) {
            case 'TRANSIENT': return 'badge-transient';
            case 'PERMANENT': return 'badge-permanent';
            case 'BUSINESS_CONFLICT': return 'badge-conflict';
            default: return 'badge-transient';
        }
    }

    formatDate(dateStr) {
        if (!dateStr) return '';
        try {
            const d = new Date(dateStr);
            return d.toLocaleString();
        } catch (_) {
            return dateStr;
        }
    }

    escapeHtml(str) {
        if (!str) return '';
        return str
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { RecruitmentEventsDashboard };
}

export default RecruitmentEventsDashboard;

