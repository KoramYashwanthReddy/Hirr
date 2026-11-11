import { ledgerApi } from './ledger.api.js';

let currentCompanyId = 1;
let selectedJournal = null;

document.addEventListener('DOMContentLoaded', async () => {
    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.has('companyId')) {
        currentCompanyId = parseInt(urlParams.get('companyId'), 10);
    }

    bindEvents();
    await loadBalances();
    await loadJournals();
});

function bindEvents() {
    // Tabs
    document.getElementById('tab-btn-journals')?.addEventListener('click', () => switchTab('journals'));
    document.getElementById('tab-btn-accounts')?.addEventListener('click', () => switchTab('accounts'));
    document.getElementById('tab-btn-mappings')?.addEventListener('click', () => switchTab('mappings'));

    // Refresh
    document.getElementById('btn-refresh')?.addEventListener('click', async () => {
        await loadBalances();
        await loadJournals();
        await loadAccounts();
        await loadMappings();
    });

    // Journal Filters
    document.getElementById('filter-status')?.addEventListener('change', loadJournals);
    document.getElementById('filter-module')?.addEventListener('change', loadJournals);

    // Modals
    document.getElementById('modal-close-btn')?.addEventListener('click', closeModal);
    document.getElementById('modal-close-action')?.addEventListener('click', closeModal);
    document.getElementById('modal-compensate-btn')?.addEventListener('click', handleCompensate);

    // Create Account Modal
    document.getElementById('btn-create-account')?.addEventListener('click', () => {
        document.getElementById('account-modal').style.display = 'flex';
    });
    document.getElementById('account-modal-close')?.addEventListener('click', () => {
        document.getElementById('account-modal').style.display = 'none';
    });
    document.getElementById('btn-cancel-account')?.addEventListener('click', () => {
        document.getElementById('account-modal').style.display = 'none';
    });
    document.getElementById('create-account-form')?.addEventListener('submit', handleCreateAccount);

    // Create Mapping Modal
    document.getElementById('btn-create-mapping')?.addEventListener('click', () => {
        document.getElementById('mapping-modal').style.display = 'flex';
    });
    document.getElementById('mapping-modal-close')?.addEventListener('click', () => {
        document.getElementById('mapping-modal').style.display = 'none';
    });
    document.getElementById('btn-cancel-mapping')?.addEventListener('click', () => {
        document.getElementById('mapping-modal').style.display = 'none';
    });
    document.getElementById('create-mapping-form')?.addEventListener('submit', handleCreateMapping);

    // Post Transaction Modal
    document.getElementById('btn-quick-post')?.addEventListener('click', () => {
        document.getElementById('post-idempotency').value = 'TXN-' + Date.now();
        document.getElementById('post-txn-modal').style.display = 'flex';
    });
    document.getElementById('post-txn-modal-close')?.addEventListener('click', () => {
        document.getElementById('post-txn-modal').style.display = 'none';
    });
    document.getElementById('btn-cancel-post-txn')?.addEventListener('click', () => {
        document.getElementById('post-txn-modal').style.display = 'none';
    });
    document.getElementById('post-txn-form')?.addEventListener('submit', handlePostTransaction);
}

function switchTab(tab) {
    document.querySelectorAll('.tab-btn').forEach(btn => btn.classList.remove('active'));
    document.querySelectorAll('.ledger-view').forEach(view => {
        view.classList.remove('active');
        view.style.display = 'none';
    });

    if (tab === 'journals') {
        document.getElementById('tab-btn-journals').classList.add('active');
        document.getElementById('view-journals').style.display = 'block';
        loadJournals();
    } else if (tab === 'accounts') {
        document.getElementById('tab-btn-accounts').classList.add('active');
        document.getElementById('view-accounts').style.display = 'block';
        loadAccounts();
    } else if (tab === 'mappings') {
        document.getElementById('tab-btn-mappings').classList.add('active');
        document.getElementById('view-mappings').style.display = 'block';
        loadMappings();
    }
}

async function loadBalances() {
    try {
        const response = await ledgerApi.getAccountBalances(currentCompanyId);
        const balances = response?.data || [];

        let cash = 0, funding = 0, reward = 0, tax = 0;
        balances.forEach(b => {
            if (b.accountCode.includes('1010')) cash = b.netBalance;
            if (b.accountCode.includes('2010')) funding = Math.abs(b.netBalance);
            if (b.accountCode.includes('2020')) reward = Math.abs(b.netBalance);
            if (b.accountCode.includes('2030')) tax = Math.abs(b.netBalance);
        });

        document.getElementById('bal-cash').textContent = formatCurrency(cash);
        document.getElementById('bal-funding-liability').textContent = formatCurrency(funding);
        document.getElementById('bal-reward-payable').textContent = formatCurrency(reward);
        document.getElementById('bal-tax-withholding').textContent = formatCurrency(tax);
    } catch (e) {
        console.warn('Could not load ledger balances:', e);
    }
}

async function loadJournals() {
    const tbody = document.getElementById('journals-tbody');
    const status = document.getElementById('filter-status').value;
    const sourceModule = document.getElementById('filter-module').value;

    tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 24px; color: #94a3b8;">Loading journals...</td></tr>`;

    try {
        const response = await ledgerApi.getJournals(currentCompanyId, { status, sourceModule, page: 0, size: 50 });
        const data = response?.data?.content || response?.data || [];

        document.getElementById('journal-count').textContent = `Total: ${data.length} journals`;

        if (!data || data.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 32px; color: #94a3b8;">No posted journal records found.</td></tr>`;
            return;
        }

        tbody.innerHTML = data.map(j => `
            <tr>
                <td><strong>${escapeHtml(j.journalNumber)}</strong></td>
                <td>${formatDate(j.postedAt)}</td>
                <td><span style="font-family: monospace; font-size: 12px;">${escapeHtml(j.sourceModule)}</span></td>
                <td>${escapeHtml(j.sourceEventReference)}</td>
                <td style="color: #0369a1; font-weight: 600;">${formatNumber(j.totalDebitAmount)}</td>
                <td style="color: #86198f; font-weight: 600;">${formatNumber(j.totalCreditAmount)}</td>
                <td><strong>${escapeHtml(j.currency)}</strong></td>
                <td>${renderStatusBadge(j.postingStatus)}</td>
                <td>
                    <button class="btn-secondary btn-view-journal" data-id="${j.id}">View Details</button>
                </td>
            </tr>
        `).join('');

        document.querySelectorAll('.btn-view-journal').forEach(btn => {
            btn.addEventListener('click', () => openJournalModal(btn.dataset.id));
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align: center; padding: 24px; color: #dc2626;">Failed to load journals: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadAccounts() {
    const tbody = document.getElementById('accounts-tbody');
    tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #94a3b8;">Loading chart of accounts...</td></tr>`;

    try {
        const response = await ledgerApi.getAccounts(currentCompanyId);
        const accounts = response?.data || [];

        if (accounts.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 32px; color: #94a3b8;">No accounts configured.</td></tr>`;
            return;
        }

        tbody.innerHTML = accounts.map(a => `
            <tr>
                <td><code>${escapeHtml(a.accountCode)}</code></td>
                <td><strong>${escapeHtml(a.accountName)}</strong></td>
                <td><span class="badge ${getAccountTypeBadge(a.accountType)}">${escapeHtml(a.accountType)}</span></td>
                <td>${escapeHtml(a.accountSubtype || '-')}</td>
                <td>${a.isPostingAllowed ? '<span style="color:#15803d; font-weight:600;">Yes</span>' : '<span style="color:#64748b;">No (Grouping)</span>'}</td>
                <td><strong>${escapeHtml(a.currency)}</strong></td>
                <td>${renderStatusBadge(a.status)}</td>
                <td>${a.companyId ? 'Company' : '<span style="color:#6366f1; font-weight:600;">Platform</span>'}</td>
            </tr>
        `).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #dc2626;">Failed to load accounts: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function loadMappings() {
    const tbody = document.getElementById('mappings-tbody');
    tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #94a3b8;">Loading mappings...</td></tr>`;

    try {
        const response = await ledgerApi.getMappings(currentCompanyId);
        const mappings = response?.data || [];

        if (mappings.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 32px; color: #94a3b8;">No mappings configured.</td></tr>`;
            return;
        }

        tbody.innerHTML = mappings.map(m => `
            <tr>
                <td><strong>${escapeHtml(m.classificationCode)}</strong></td>
                <td>v${m.versionNumber}</td>
                <td><code>${escapeHtml(m.debitAccountCode)}</code></td>
                <td><code>${escapeHtml(m.creditAccountCode)}</code></td>
                <td><strong>${escapeHtml(m.currency)}</strong></td>
                <td>${formatDate(m.effectiveFrom)}</td>
                <td>${renderStatusBadge(m.status)}</td>
                <td>
                    ${m.status === 'ACTIVE' ? `<button class="btn-danger btn-retire-map" data-id="${m.id}">Retire</button>` : '-'}
                </td>
            </tr>
        `).join('');

        document.querySelectorAll('.btn-retire-map').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (confirm('Are you sure you want to retire this account mapping version?')) {
                    try {
                        await ledgerApi.retireMapping(currentCompanyId, btn.dataset.id);
                        loadMappings();
                    } catch (err) {
                        alert('Failed to retire mapping: ' + err.message);
                    }
                }
            });
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; padding: 24px; color: #dc2626;">Failed to load mappings: ${escapeHtml(e.message)}</td></tr>`;
    }
}

async function handleCreateAccount(e) {
    e.preventDefault();
    const data = {
        accountCode: document.getElementById('acct-code').value.trim(),
        accountName: document.getElementById('acct-name').value.trim(),
        accountType: document.getElementById('acct-type').value,
        accountSubtype: document.getElementById('acct-subtype').value.trim() || null,
        currency: document.getElementById('acct-currency').value.trim().toUpperCase(),
        isPostingAllowed: document.getElementById('acct-posting-allowed').checked
    };

    try {
        await ledgerApi.createAccount(currentCompanyId, data);
        alert('Account created successfully');
        document.getElementById('account-modal').style.display = 'none';
        document.getElementById('create-account-form').reset();
        loadAccounts();
    } catch (err) {
        alert('Failed to create account: ' + err.message);
    }
}

async function handleCreateMapping(e) {
    e.preventDefault();
    const data = {
        classificationCode: document.getElementById('map-classification').value.trim().toUpperCase(),
        debitAccountCode: document.getElementById('map-debit').value.trim().toUpperCase(),
        creditAccountCode: document.getElementById('map-credit').value.trim().toUpperCase(),
        currency: document.getElementById('map-currency').value.trim().toUpperCase()
    };

    try {
        await ledgerApi.createMapping(currentCompanyId, data);
        alert('Account mapping created successfully');
        document.getElementById('mapping-modal').style.display = 'none';
        document.getElementById('create-mapping-form').reset();
        loadMappings();
    } catch (err) {
        alert('Failed to create mapping: ' + err.message);
    }
}

async function openJournalModal(journalId) {
    try {
        const response = await ledgerApi.getJournal(currentCompanyId, journalId);
        selectedJournal = response?.data;
        if (!selectedJournal) return;

        document.getElementById('modal-journal-title').textContent = `Journal: ${selectedJournal.journalNumber}`;

        const metaGrid = document.getElementById('modal-meta-grid');
        metaGrid.innerHTML = `
            <div class="journal-meta-item"><strong>Status:</strong> ${renderStatusBadge(selectedJournal.postingStatus)}</div>
            <div class="journal-meta-item"><strong>Posted Date:</strong> ${formatDate(selectedJournal.postedAt)}</div>
            <div class="journal-meta-item"><strong>Source Module:</strong> ${escapeHtml(selectedJournal.sourceModule)}</div>
            <div class="journal-meta-item"><strong>Event Reference:</strong> ${escapeHtml(selectedJournal.sourceEventReference)}</div>
            <div class="journal-meta-item"><strong>Idempotency Key:</strong> <span style="font-size: 11px; font-family: monospace;">${escapeHtml(selectedJournal.idempotencyKey)}</span></div>
            <div class="journal-meta-item"><strong>Total Balanced:</strong> ${formatNumber(selectedJournal.totalDebitAmount)} ${escapeHtml(selectedJournal.currency)}</div>
            ${selectedJournal.reversalOfJournalId ? `<div class="journal-meta-item" style="grid-column: span 2; color: #b45309;"><strong>Reversal Of Journal ID:</strong> ${selectedJournal.reversalOfJournalId}</div>` : ''}
            ${selectedJournal.reversedByJournalId ? `<div class="journal-meta-item" style="grid-column: span 2; color: #b45309;"><strong>Reversed By Journal ID:</strong> ${selectedJournal.reversedByJournalId} (Reason: ${escapeHtml(selectedJournal.compensationReason || 'N/A')})</div>` : ''}
        `;

        const entriesTbody = document.getElementById('modal-entries-tbody');
        entriesTbody.innerHTML = (selectedJournal.entries || []).map(e => `
            <tr>
                <td>${e.entrySequence}</td>
                <td><code>${escapeHtml(e.accountCode)}</code></td>
                <td>${escapeHtml(e.accountName)}</td>
                <td><span class="badge ${e.direction === 'DEBIT' ? 'badge-debit' : 'badge-credit'}">${e.direction}</span></td>
                <td style="font-weight: 600;">${formatNumber(e.amount)}</td>
                <td>${escapeHtml(e.currency)}</td>
                <td style="color: #64748b;">${escapeHtml(e.memo || '-')}</td>
            </tr>
        `).join('');

        const compensateBtn = document.getElementById('modal-compensate-btn');
        if (selectedJournal.postingStatus === 'POSTED' && !selectedJournal.reversedByJournalId) {
            compensateBtn.style.display = 'inline-block';
        } else {
            compensateBtn.style.display = 'none';
        }

        document.getElementById('journal-modal').style.display = 'flex';
    } catch (e) {
        alert('Failed to load journal details: ' + e.message);
    }
}

async function handleCompensate() {
    if (!selectedJournal) return;

    const reason = prompt(`Enter compensation / reversal reason for journal ${selectedJournal.journalNumber}:`);
    if (!reason || reason.trim().length === 0) return;

    try {
        await ledgerApi.compensateJournal(currentCompanyId, selectedJournal.id, reason.trim());
        alert('Compensating journal successfully created and posted.');
        closeModal();
        await loadBalances();
        await loadJournals();
    } catch (e) {
        alert('Compensation failed: ' + e.message);
    }
}

function closeModal() {
    document.getElementById('journal-modal').style.display = 'none';
    selectedJournal = null;
}

function renderStatusBadge(status) {
    if (status === 'POSTED' || status === 'ACTIVE') return '<span class="badge badge-posted">' + status + '</span>';
    if (status === 'COMPENSATED' || status === 'RETIRED') return '<span class="badge badge-compensated">' + status + '</span>';
    return `<span class="badge badge-failed">${escapeHtml(status)}</span>`;
}

async function handlePostTransaction(e) {
    e.preventDefault();
    const classificationCode = document.getElementById('post-classification').value;
    const amount = parseFloat(document.getElementById('post-amount').value);
    const currency = document.getElementById('post-currency').value.trim();
    const sourceEventReference = document.getElementById('post-event-ref').value.trim();
    const idempotencyKey = document.getElementById('post-idempotency').value.trim();
    const description = document.getElementById('post-description').value.trim();

    try {
        const payload = {
            classificationCode,
            amount,
            currency,
            sourceModule: 'REFERRAL_MANAGEMENT',
            sourceEventReference,
            idempotencyKey,
            description
        };

        const res = await ledgerApi.postClassifiedTransaction(currentCompanyId, payload);
        if (res?.data) {
            alert('Journal posted successfully! Reference: ' + (res.data.journalNumber || 'Success'));
            document.getElementById('post-txn-modal').style.display = 'none';
            document.getElementById('post-txn-form').reset();
            await loadBalances();
            await loadJournals();
        }
    } catch (err) {
        alert('Failed to post transaction: ' + (err.response?.data?.message || err.message));
    }
}

function getAccountTypeBadge(type) {
    switch (type) {
        case 'ASSET': return 'badge-debit';
        case 'LIABILITY': return 'badge-credit';
        case 'EQUITY': return 'badge-credit';
        case 'REVENUE': return 'badge-posted';
        case 'EXPENSE': return 'badge-failed';
        default: return 'badge-debit';
    }
}

function formatCurrency(amount, currency = 'USD') {
    return new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(amount || 0);
}

function formatNumber(amount) {
    return new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 4 }).format(amount || 0);
}

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        return new Date(isoStr).toLocaleString();
    } catch {
        return isoStr;
    }
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}
