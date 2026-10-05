/**
 * HYRR Super Admin - Integrations Script
 * Feature: static/app/superadmin/integrations/
 */

let allIntegrations = [];
let selectedIntegId = 1;

/* Add Integration Wizard State */
let currentWizStep = 1;
let selectedWizCategory = 'All';
let selectedWizService = null;
let selectedWizEnvName = 'Production';

const availableWizServices = [
    {
        id: 'google_oauth',
        name: 'Google OAuth 2.0',
        category: 'Authentication',
        provider: 'Google',
        desc: 'Enable Google OAuth login for users.',
        logoSvg: `<svg width="22" height="22" viewBox="0 0 24 24"><path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z"/><path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z"/><path fill="#FBBC05" d="M5.84 14.1c-.22-.66-.35-1.36-.35-2.1s.13-1.44.35-2.1V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.62z"/><path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z"/></svg>`
    },
    {
        id: 'azure_ad',
        name: 'Microsoft Azure AD',
        category: 'Authentication',
        provider: 'Microsoft',
        desc: 'Enable Microsoft login and SSO.',
        logoSvg: `<svg width="22" height="22" viewBox="0 0 24 24"><path fill="#F25022" d="M1 1h10v10H1z"/><path fill="#7FBA00" d="M13 1h10v10H13z"/><path fill="#00A4EF" d="M1 13h10v10H1z"/><path fill="#FFB900" d="M13 13h10v10H13z"/></svg>`
    },
    {
        id: 'postgres_db',
        name: 'PostgreSQL Database',
        category: 'Database',
        provider: 'PostgreSQL',
        desc: 'Connect PostgreSQL database.',
        logoSvg: `<svg width="22" height="22" fill="#336791" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"/></svg>`
    },
    {
        id: 'mysql_db',
        name: 'MySQL Database',
        category: 'Database',
        provider: 'MySQL',
        desc: 'Connect MySQL database.',
        logoSvg: `<svg width="22" height="22" fill="#00618A" viewBox="0 0 24 24"><path d="M12 2a10 10 0 100 20 10 10 0 000-20zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z"/></svg>`
    },
    {
        id: 'smtp_mail',
        name: 'SMTP / Email Gateway',
        category: 'Communication',
        provider: 'SendGrid',
        desc: 'Send transactional emails.',
        logoSvg: `<svg width="22" height="22" fill="#1A82E2" viewBox="0 0 24 24"><path d="M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 4l-8 5-8-5V6l8 5 8-5v2z"/></svg>`
    },
    {
        id: 'twilio_sms',
        name: 'Twilio',
        category: 'Communication',
        provider: 'Twilio',
        desc: 'SMS and voice communication.',
        logoSvg: `<svg width="22" height="22" fill="#F22F46" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10"/></svg>`
    },
    {
        id: 'google_cal',
        name: 'Google Calendar',
        category: 'Calendar',
        provider: 'Google',
        desc: 'Sync interviews and events.',
        logoSvg: `<svg width="22" height="22" fill="#4285F4" viewBox="0 0 24 24"><path d="M19 4h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V10h14v10zm0-12H5V6h14v2z"/></svg>`
    },
    {
        id: 'slack_msg',
        name: 'Slack',
        category: 'Communication',
        provider: 'Slack',
        desc: 'Send notifications to Slack.',
        logoSvg: `<svg width="22" height="22" viewBox="0 0 24 24"><path fill="#E01E5A" d="M6 15a2.5 2.5 0 100 5 2.5 2.5 0 000-5z"/><path fill="#36C5F0" d="M15 6a2.5 2.5 0 105 0 2.5 2.5 0 00-5 0z"/><path fill="#2EB67D" d="M18 15a2.5 2.5 0 100 5 2.5 2.5 0 000-5z"/><path fill="#ECB22E" d="M9 6a2.5 2.5 0 10-5 0 2.5 2.5 0 005 0z"/></svg>`
    },
    {
        id: 'aws_s3',
        name: 'AWS S3',
        category: 'Storage',
        provider: 'AWS',
        desc: 'Store files and documents.',
        logoSvg: `<svg width="22" height="22" fill="#FF9900" viewBox="0 0 24 24"><path d="M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z"/></svg>`
    },
    {
        id: 'stripe_pay',
        name: 'Stripe Payments',
        category: 'Payments',
        provider: 'Stripe',
        desc: 'Process subscription payments.',
        logoSvg: `<svg width="22" height="22" fill="#635BFF" viewBox="0 0 24 24"><path d="M13.976 9.15c-2.172-.806-3.356-1.426-3.356-2.409 0-.831.683-1.305 1.901-1.305 2.227 0 4.515.858 6.09 1.631l.89-4.332C17.753 1.83 15.344 1.1 12.871 1.1 7.747 1.1 4.254 3.84 4.254 8.163c0 4.965 4.316 6.136 7.425 7.18 2.227.75 3.011 1.487 3.011 2.454 0 1.047-.947 1.572-2.316 1.572-2.28 0-5.11-1.047-6.938-2.02l-.947 4.41c1.947 1.047 4.775 1.83 7.552 1.83 5.372 0 8.784-2.54 8.784-7.07 0-4.992-4.149-6.046-6.849-7.169z"/></svg>`
    },
    {
        id: 'openai_llm',
        name: 'OpenAI',
        category: 'AI Services',
        provider: 'OpenAI',
        desc: 'Use AI for resume parsing, etc.',
        logoSvg: `<svg width="22" height="22" fill="#10A37F" viewBox="0 0 24 24"><path d="M22.2819 9.8211a5.9847 5.9847 0 0 0-.5157-4.9108 6.0462 6.0462 0 0 0-6.5098-2.9A6.0651 6.0651 0 0 0 4.9807 4.1818a5.9847 5.9847 0 0 0-3.9977 2.9 6.0462 6.0462 0 0 0 .7427 7.0966 5.98 5.98 0 0 0 .511 4.9107 6.051 6.051 0 0 0 6.5146 2.9001A5.9847 5.9847 0 0 0 13.259 23.5a6.0557 6.0557 0 0 0 5.7607-4.1818 5.9847 5.9847 0 0 0 3.9977-2.9 6.0557 6.0557 0 0 0-.7355-6.5971z"/></svg>`
    },
    {
        id: 'custom_wh',
        name: 'Custom Webhook',
        category: 'Webhooks',
        provider: 'Hyrr Webhooks',
        desc: 'Send/receive webhook events.',
        logoSvg: `<svg width="22" height="22" fill="#6366F1" viewBox="0 0 24 24"><path d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>`
    }
];

let apiCredentialsList = [
    { name: 'Production API', maskedKey: '••••••••••••9X42', fullKey: 'hyrr_live_pk_9X42817234098', status: 'Active', created: '12 Sep 2026', lastUsed: '2 mins ago' },
    { name: 'Staging API', maskedKey: '••••••••••••7K19', fullKey: 'hyrr_stg_pk_7K19028491823', status: 'Active', created: '10 Sep 2026', lastUsed: '1 day ago' },
    { name: 'Webhook Secret', maskedKey: '••••••••••••3P88', fullKey: 'whsec_hyrr_live_3P8819028', status: 'Active', created: '05 Sep 2026', lastUsed: '5 days ago' }
];

let webhookEndpointsList = [
    { endpoint: '/webhooks/company', events: '3 events', status: 'Active', statusClass: 'connected', successRate: '99.8%' },
    { endpoint: '/webhooks/job', events: '4 events', status: 'Active', statusClass: 'connected', successRate: '99.5%' },
    { endpoint: '/webhooks/application', events: '3 events', status: 'Degraded', statusClass: 'degraded', successRate: '92.1%' },
    { endpoint: '/webhooks/interview', events: '2 events', status: 'Active', statusClass: 'connected', successRate: '99.9%' }
];

let recentActivityList = [
    { timestamp: '22/09/2026, 10:45 PM', integration: 'Google OAuth 2.0', event: 'Credentials updated', actor: 'System Admin', result: 'Success', resultClass: 'connected' },
    { timestamp: '22/09/2026, 09:12 PM', integration: 'PostgreSQL Database', event: 'Connection tested successfully', actor: 'System Admin', result: 'Success', resultClass: 'connected' },
    { timestamp: '21/09/2026, 06:30 PM', integration: 'SMTP / Email Gateway', event: 'Connection verified', actor: 'System Admin', result: 'Success', resultClass: 'connected' },
    { timestamp: '20/09/2026, 11:12 AM', integration: 'Google Calendar', event: 'Authorization expired', actor: 'System Admin', result: 'Failed', resultClass: 'disconnected' },
    { timestamp: '19/09/2026, 03:22 PM', integration: 'Webhook Endpoint', event: 'Delivery failed (timeout)', actor: 'System Admin', result: 'Failed', resultClass: 'disconnected' }
];

document.addEventListener('DOMContentLoaded', async () => {
    initDrawerListeners();
    initGlobalContextMenuDismiss();
    initAddIntegrationWizard();
    await loadIntegrations();
    renderApiCredentialsTable();
    renderWebhooksTable();
    renderRecentActivityTable();
    initFilters();
    initRefreshButton();
});

/* ──────────────────────────────────────────────────────────
   MNC-GRADE ADD INTEGRATION 5-STEP WIZARD LOGIC
────────────────────────────────────────────────────────── */
function initAddIntegrationWizard() {
    const btnOpenWizard = document.getElementById('btnOpenAddIntegWizard');
    const btnBackToList = document.getElementById('btnBackToIntegrations');
    const listView = document.getElementById('view-integrations-list');
    const wizView = document.getElementById('view-add-integration-wizard');

    const btnNext = document.getElementById('btnWizNext');
    const btnPrev = document.getElementById('btnWizPrev');
    const btnCancel = document.getElementById('btnWizCancel');

    const openWizard = () => {
        if (listView && wizView) {
            listView.classList.add('hidden');
            wizView.classList.remove('hidden');
            currentWizStep = 1;
            goToWizStep(1);
        }
    };

    const closeWizard = () => {
        if (listView && wizView) {
            wizView.classList.add('hidden');
            listView.classList.remove('hidden');
        }
    };

    if (btnOpenWizard) btnOpenWizard.addEventListener('click', openWizard);
    if (btnBackToList) btnBackToList.addEventListener('click', closeWizard);
    if (btnCancel) btnCancel.addEventListener('click', closeWizard);

    /* Category Pill Listeners */
    const pills = document.querySelectorAll('.sa-wiz-pill');
    pills.forEach(pill => {
        pill.addEventListener('click', () => {
            pills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');
            selectedWizCategory = pill.getAttribute('data-cat') || 'All';
            renderWizServicesGrid();
        });
    });

    /* Search Listener */
    const searchInput = document.getElementById('wizSearchInput');
    if (searchInput) {
        searchInput.addEventListener('input', () => {
            renderWizServicesGrid();
        });
    }

    /* Stepper Navigation */
    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if (currentWizStep < 5) {
                currentWizStep++;
                goToWizStep(currentWizStep);
            } else {
                submitWizIntegration();
            }
        });
    }

    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (currentWizStep > 1) {
                currentWizStep--;
                goToWizStep(currentWizStep);
            }
        });
    }

    // Default first selection
    selectedWizService = availableWizServices[0];
    renderWizServicesGrid();
}

function renderWizServicesGrid() {
    const grid = document.getElementById('wizServicesGrid');
    const searchInput = document.getElementById('wizSearchInput');
    if (!grid) return;

    const query = searchInput ? searchInput.value.toLowerCase().trim() : '';

    const filtered = availableWizServices.filter(svc => {
        const matchesCat = selectedWizCategory === 'All' || svc.category === selectedWizCategory;
        const matchesQuery = !query || svc.name.toLowerCase().includes(query) || svc.provider.toLowerCase().includes(query) || svc.desc.toLowerCase().includes(query);
        return matchesCat && matchesQuery;
    });

    if (filtered.length === 0) {
        grid.innerHTML = `<div style="grid-column: span 3; text-align:center; padding:2rem; color:#64748b; font-size:0.8rem;">No integration providers found matching criteria.</div>`;
        return;
    }

    grid.innerHTML = filtered.map(svc => {
        const isSelected = selectedWizService && selectedWizService.id === svc.id;
        return `
            <div class="sa-wiz-service-card ${isSelected ? 'selected' : ''}" onclick="selectWizServiceCard('${svc.id}')">
                <div class="sa-service-radio"></div>
                <div style="display:flex; align-items:center; gap:0.6rem; margin-bottom:0.4rem;">
                    <div style="width:32px; height:32px; border-radius:8px; background:#f8fafc; border:1px solid #e2e8f0; display:flex; align-items:center; justify-content:center; flex-shrink:0;">
                        ${svc.logoSvg}
                    </div>
                    <div>
                        <h5 style="margin:0; font-size:0.82rem; font-weight:700; color:#0f172a;">${svc.name}</h5>
                        <span style="font-size:0.68rem; color:#64748b;">${svc.category}</span>
                    </div>
                </div>
                <p style="margin:0; font-size:0.71rem; color:#475569; line-height:1.3;">${svc.desc}</p>
            </div>
        `;
    }).join('');
}

function selectWizServiceCard(svcId) {
    selectedWizService = availableWizServices.find(s => s.id === svcId) || availableWizServices[0];
    renderWizServicesGrid();

    // Sync Right Details Panel
    const nameInput = document.getElementById('wiz-input-name');
    const descInput = document.getElementById('wiz-input-desc');
    const catSelect = document.getElementById('wiz-select-category');

    if (nameInput) nameInput.value = selectedWizService.name;
    if (descInput) descInput.value = `${selectedWizService.desc} Integration configured for platform authentication & services.`;
    if (catSelect) catSelect.value = selectedWizService.category;

    // Sync Step 5 Summary Panel
    const sumProv = document.getElementById('summaryProvider');
    const sumCat = document.getElementById('summaryCategory');

    if (sumProv) sumProv.textContent = `${selectedWizService.name} (${selectedWizService.provider})`;
    if (sumCat) sumCat.textContent = selectedWizService.category;
}

function goToWizStep(step) {
    currentWizStep = step;

    // Update Stepper Header Pills
    document.querySelectorAll('.sa-wiz-step').forEach(stepEl => {
        const stepNum = parseInt(stepEl.getAttribute('data-wiz-step'), 10);
        stepEl.classList.remove('active', 'completed');
        if (stepNum === step) {
            stepEl.classList.add('active');
        } else if (stepNum < step) {
            stepEl.classList.add('completed');
        }
    });

    // Switch Content Panels
    document.querySelectorAll('.sa-wiz-content-panel').forEach(panel => {
        panel.classList.remove('active');
        panel.classList.add('hidden');
    });

    const activePanel = document.getElementById(`wiz-step-content-${step}`);
    if (activePanel) {
        activePanel.classList.remove('hidden');
        activePanel.classList.add('active');
    }

    // Update Footer Buttons
    const btnPrev = document.getElementById('btnWizPrev');
    const btnNext = document.getElementById('btnWizNext');

    if (btnPrev) {
        if (step > 1) {
            btnPrev.classList.remove('hidden');
        } else {
            btnPrev.classList.add('hidden');
        }
    }

    if (btnNext) {
        if (step === 5) {
            btnNext.textContent = '✓ Confirm & Enable Integration';
            btnNext.style.background = '#16a34a';
            btnNext.style.borderColor = '#16a34a';
        } else {
            btnNext.textContent = 'Next →';
            btnNext.style.background = '#2563eb';
            btnNext.style.borderColor = '#2563eb';
        }
    }

    window.scrollTo({ top: 0, behavior: 'smooth' });
}

function selectWizEnv(cardEl, envName) {
    document.querySelectorAll('.sa-wiz-env-card').forEach(c => c.classList.remove('active'));
    cardEl.classList.add('active');
    selectedWizEnvName = envName;

    const rad = cardEl.querySelector('input[type="radio"]');
    if (rad) rad.checked = true;

    const sumEnv = document.getElementById('summaryEnv');
    if (sumEnv) {
        sumEnv.textContent = envName;
        sumEnv.className = `sa-env-pill ${envName.toLowerCase()}`;
    }
}

function runWizDiagnosticTest() {
    const btn = document.getElementById('btnRunWizTest');
    if (btn) {
        btn.disabled = true;
        btn.innerHTML = `Running diagnostic pings...`;
        setTimeout(() => {
            btn.disabled = false;
            btn.innerHTML = `⚡ Run Connection Diagnostic Test Again`;
            if (window.showToast) window.showToast('All 3 diagnostic pings passed! Latency: 22ms', 'success');
        }, 800);
    }
}

function submitWizIntegration() {
    const name = document.getElementById('wiz-input-name')?.value || (selectedWizService ? selectedWizService.name : 'New Integration');
    const category = selectedWizService ? selectedWizService.category : 'Authentication';
    const provider = selectedWizService ? selectedWizService.provider : 'Google';

    const newInteg = {
        id: Date.now(),
        name,
        provider,
        category,
        env: selectedWizEnvName,
        clientId: '984128941209-hyrr.apps.googleusercontent.com',
        status: 'Connected',
        lastSync: 'Just now',
        health: '100%',
        healthStatus: 'Operational',
        updated: 'Just now',
        desc: `${provider} integration for ${category.toLowerCase()} service.`,
        scopes: ['openid', 'email', 'profile'],
        redirectUri: 'https://api.hyrrapp.com/auth/callback',
        lastTest: 'Just now',
        logoSvg: selectedWizService ? selectedWizService.logoSvg : `<svg width="18" height="18" fill="none" stroke="#6366f1" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13.828 10.172a4 4 0 00-5.656 0l-4 4a4 4 0 105.656 5.656l1.102-1.101m-.758-4.899a4 4 0 005.656 0l4-4a4 4 0 00-5.656-5.656l-1.1 1.1"></path></svg>`
    };

    allIntegrations.unshift(newInteg);
    updateMetricsSummary();
    renderIntegrationsTable(allIntegrations);

    // Close wizard and return to main dashboard
    const listView = document.getElementById('view-integrations-list');
    const wizView = document.getElementById('view-add-integration-wizard');

    if (listView && wizView) {
        wizView.classList.add('hidden');
        listView.classList.remove('hidden');
    }

    openIntegDetailsDrawer(newInteg.id);
    if (window.showToast) window.showToast(`Integration "${name}" successfully enabled on ${selectedWizEnvName}!`, 'success');
}

function togglePasswordVisibility(inputId) {
    const input = document.getElementById(inputId);
    if (input) {
        input.type = input.type === 'password' ? 'text' : 'password';
    }
}

/* ──────────────────────────────────────────────────────────
   MAIN DASHBOARD INTEGRATIONS DATA LOADING & RENDERING
────────────────────────────────────────────────────────── */
async function loadIntegrations() {
    if (window.IntegrationsAPI) {
        allIntegrations = await window.IntegrationsAPI.fetchIntegrations();
    }
    updateMetricsSummary();
    renderIntegrationsTable(allIntegrations);
}

function updateMetricsSummary() {
    const total = allIntegrations.length;
    const connected = allIntegrations.filter(i => i.status === 'Connected').length;
    const attention = allIntegrations.filter(i => i.status === 'Configuration Required' || i.status === 'Degraded').length;
    const failed = allIntegrations.filter(i => i.status === 'Disconnected').length;

    const elTotal = document.getElementById('metric-total-integ');
    const elConn = document.getElementById('metric-connected-integ');
    const elAtt = document.getElementById('metric-attention-integ');
    const elFail = document.getElementById('metric-failed-integ');
    const countBadge = document.getElementById('integCountBadge');

    if (elTotal) elTotal.textContent = total;
    if (elConn) elConn.textContent = connected;
    if (elAtt) elAtt.textContent = attention;
    if (elFail) elFail.textContent = failed;
    if (countBadge) countBadge.textContent = `${total} Total`;
}

function renderIntegrationsTable(items) {
    const tbody = document.getElementById('integrationsTableBody');
    const info = document.getElementById('integPaginationInfo');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:2.5rem; color:#64748b; font-weight:500;">No integrations found matching filter criteria.</td></tr>`;
        if (info) info.textContent = `Showing 0 integrations`;
        return;
    }

    if (info) info.textContent = `Showing 1 to ${items.length} of ${allIntegrations.length} integrations`;

    tbody.innerHTML = items.map((item) => {
        const isSelected = item.id === selectedIntegId;
        
        let statusClass = 'connected';
        if (item.status === 'Configuration Required') statusClass = 'config';
        if (item.status === 'Disconnected') statusClass = 'disconnected';
        if (item.status === 'Degraded') statusClass = 'degraded';

        let healthDotColor = '#16a34a';
        if (parseFloat(item.health) < 95) healthDotColor = '#d97706';
        if (parseFloat(item.health) === 0) healthDotColor = '#dc2626';

        return `
            <tr class="${isSelected ? 'selected-row' : ''}" style="cursor:pointer;" onclick="openIntegDetailsDrawer(${item.id})">
                <td>
                    <div style="display:flex; align-items:center; gap:0.65rem;">
                        <div class="sa-integ-logo-box">${item.logoSvg}</div>
                        <div>
                            <div style="font-weight:700; color:#0f172a; font-size:0.8rem;">${item.name}</div>
                            <div style="font-size:0.7rem; color:#64748b;">${item.provider}</div>
                        </div>
                    </div>
                </td>
                <td style="color:#475569; font-size:0.75rem; font-weight:500;">${item.category}</td>
                <td><span class="sa-status-pill-integ ${statusClass}">${item.status}</span></td>
                <td><span class="sa-env-pill ${item.env.toLowerCase()}">${item.env}</span></td>
                <td style="color:#64748b; font-size:0.74rem;">${item.lastSync}</td>
                <td style="font-size:0.76rem; font-weight:600; color:#0f172a;">
                    <span style="display:inline-block; width:7px; height:7px; border-radius:50%; background:${healthDotColor}; margin-right:0.3rem;"></span>
                    ${item.health}
                </td>
                <td style="color:#64748b; font-size:0.74rem;">${item.updated}</td>
                <td style="text-align:right; padding-right:1rem;">
                    <div style="display:inline-flex; align-items:center; gap:0.35rem;" onclick="event.stopPropagation();">
                        <button class="sa-btn-view-integ" onclick="openIntegDetailsDrawer(${item.id})">
                            <svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"></path><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path></svg>
                            View
                        </button>
                        <button class="sa-btn-tb-more" onclick="showIntegContextMenu(event, 'main_integ', ${item.id})" title="More Actions">&bull;&bull;&bull;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderApiCredentialsTable() {
    const tbody = document.getElementById('apiCredsTableBody');
    if (!tbody) return;

    tbody.innerHTML = apiCredentialsList.map((item) => `
        <tr>
            <td style="font-weight:600; color:#0f172a;">${item.name}</td>
            <td><span class="sa-code-pill">${item.maskedKey}</span></td>
            <td><span class="sa-status-pill-integ connected">${item.status}</span></td>
            <td style="color:#64748b; font-size:0.73rem;">${item.lastUsed}</td>
            <td style="text-align:right; padding-right:0.6rem;">
                <button class="sa-btn-tb-more" onclick="showIntegContextMenu(event, 'api_key', '${item.name}')" title="Actions">&bull;&bull;&bull;</button>
            </td>
        </tr>
    `).join('');
}

function renderWebhooksTable() {
    const tbody = document.getElementById('webhooksTableBody');
    if (!tbody) return;

    tbody.innerHTML = webhookEndpointsList.map((item) => `
        <tr>
            <td>
                <div style="display:flex; flex-direction:column; gap:0.1rem;">
                    <span class="sa-code-pill" style="display:inline-block; max-width:180px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${item.endpoint}</span>
                    <span style="font-size:0.68rem; color:#64748b;">${item.events}</span>
                </div>
            </td>
            <td><span class="sa-status-pill-integ ${item.statusClass}">${item.status}</span></td>
            <td style="font-weight:700; color:${item.statusClass === 'connected' ? '#16a34a' : '#d97706'}; font-size:0.75rem;">${item.successRate}</td>
            <td style="text-align:right; padding-right:0.6rem;">
                <button class="sa-btn-tb-more" onclick="showIntegContextMenu(event, 'webhook', '${item.endpoint}')" title="Actions">&bull;&bull;&bull;</button>
            </td>
        </tr>
    `).join('');
}

function renderRecentActivityTable() {
    const tbody = document.getElementById('recentActivityTableBody');
    if (!tbody) return;

    tbody.innerHTML = recentActivityList.map((item, idx) => `
        <tr style="cursor:pointer;" onclick="openActivityDetails('${item.integration}', '${item.event}', '${item.actor}', '${item.timestamp}')">
            <td style="color:#64748b; font-size:0.74rem;">${item.timestamp}</td>
            <td style="font-weight:600; color:#0f172a;">${item.integration}</td>
            <td style="color:#475569;">${item.event}</td>
            <td style="color:#475569;">${item.actor}</td>
            <td><span class="sa-status-pill-integ ${item.resultClass}">${item.result}</span></td>
            <td style="text-align:right; padding-right:0.6rem;" onclick="event.stopPropagation();">
                <button class="sa-btn-tb-more" onclick="showIntegContextMenu(event, 'activity', ${idx})" title="Actions">&bull;&bull;&bull;</button>
            </td>
        </tr>
    `).join('');
}

/* ──────────────────────────────────────────────────────────
   FLOATING THREE-DOTS CONTEXT MENU POP-UP SYSTEM
────────────────────────────────────────────────────────── */
function showIntegContextMenu(event, type, identifier) {
    event.preventDefault();
    event.stopPropagation();

    const menu = document.getElementById('sa-pop-context-menu');
    if (!menu) return;

    const targetBtn = event.currentTarget;
    const rect = targetBtn.getBoundingClientRect();

    let menuHtml = '';

    if (type === 'main_integ') {
        const item = allIntegrations.find(i => i.id === identifier);
        const isConnected = item ? item.status === 'Connected' : true;

        menuHtml = `
            <button class="sa-ctx-item" onclick="openIntegDetailsDrawer(${identifier}); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>
                View Full Details
            </button>
            <button class="sa-ctx-item" onclick="quickTestConnection(${identifier}); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>
                Test Connection
            </button>
            <button class="sa-ctx-item" onclick="openIntegDetailsDrawer(${identifier}); switchDrawerTab('config'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/></svg>
                Configure Settings
            </button>
            <button class="sa-ctx-item" onclick="openIntegDetailsDrawer(${identifier}); switchDrawerTab('logs'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"/></svg>
                View Real-time Logs
            </button>
            <div class="sa-ctx-divider"></div>
            <button class="sa-ctx-item ${isConnected ? 'danger' : ''}" onclick="toggleIntegStatus(${identifier}); closeContextMenu();">
                ${isConnected ? '🚫 Disable Integration' : '✅ Reconnect / Enable'}
            </button>
        `;
    } else if (type === 'api_key') {
        const item = apiCredentialsList.find(k => k.name === identifier) || apiCredentialsList[0];
        menuHtml = `
            <button class="sa-ctx-item" onclick="openApiCredModal('${item.name}', '${item.maskedKey}', '${item.fullKey}', '${item.created}', '${item.lastUsed}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>
                View Key Details
            </button>
            <button class="sa-ctx-item" onclick="copyToClipboard('${item.fullKey}', 'API Key'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"/></svg>
                Copy Full API Key
            </button>
            <button class="sa-ctx-item" onclick="rotateApiKey('${item.name}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"/></svg>
                Rotate API Key
            </button>
            <div class="sa-ctx-divider"></div>
            <button class="sa-ctx-item danger" onclick="revokeApiKey('${item.name}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>
                Revoke Key
            </button>
        `;
    } else if (type === 'webhook') {
        const item = webhookEndpointsList.find(w => w.endpoint === identifier) || webhookEndpointsList[0];
        menuHtml = `
            <button class="sa-ctx-item" onclick="openWebhookModal('${item.endpoint}', '${item.events}', '${item.status}', '${item.successRate}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>
                View &amp; Manage Endpoint
            </button>
            <button class="sa-ctx-item" onclick="testWebhookPayload(); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M14.752 11.168l-3.197-2.132A1 1 0 0010 9.87v4.263a1 1 0 001.555.832l3.197-2.132a1 1 0 000-1.664z"/></svg>
                Send Test Event Payload
            </button>
            <button class="sa-ctx-item" onclick="copyToClipboard('https://api.hyrrapp.com${item.endpoint}', 'Webhook URL'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"/></svg>
                Copy Webhook URL
            </button>
            <div class="sa-ctx-divider"></div>
            <button class="sa-ctx-item danger" onclick="deleteWebhookEndpoint('${item.endpoint}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>
                Delete Endpoint
            </button>
        `;
    } else if (type === 'activity') {
        const item = recentActivityList[identifier] || recentActivityList[0];
        menuHtml = `
            <button class="sa-ctx-item" onclick="openActivityDetails('${item.integration}', '${item.event}', '${item.actor}', '${item.timestamp}'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>
                View Log Event Details
            </button>
            <button class="sa-ctx-item" onclick="copyToClipboard('${item.timestamp} - ${item.integration}: ${item.event}', 'Log Entry'); closeContextMenu();">
                <svg width="14" height="14" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"/></svg>
                Copy Log Text
            </button>
        `;
    }

    menu.innerHTML = menuHtml;
    menu.classList.remove('hidden');

    let top = rect.bottom + 6;
    let left = rect.right - 175;
    if (left < 10) left = rect.left;

    menu.style.top = `${top}px`;
    menu.style.left = `${left}px`;

    requestAnimationFrame(() => {
        menu.classList.add('active');
    });
}

function closeContextMenu() {
    const menu = document.getElementById('sa-pop-context-menu');
    if (menu) {
        menu.classList.remove('active');
        setTimeout(() => menu.classList.add('hidden'), 150);
    }
}

function initGlobalContextMenuDismiss() {
    document.addEventListener('click', (e) => {
        const menu = document.getElementById('sa-pop-context-menu');
        if (menu && !menu.contains(e.target) && !e.target.classList.contains('sa-btn-tb-more')) {
            closeContextMenu();
        }
    });

    document.addEventListener('scroll', closeContextMenu, true);
}

/* Helper action functions */
function quickTestConnection(id) {
    const item = allIntegrations.find(i => i.id === id);
    if (!item) return;

    if (window.showToast) window.showToast(`Pinging ${item.name}... Ping: 24ms (HTTP 200 OK)`, 'success');
}

function toggleIntegStatus(id) {
    const item = allIntegrations.find(i => i.id === id);
    if (!item) return;

    if (item.status === 'Connected') {
        item.status = 'Disconnected';
        item.health = '0%';
        item.healthStatus = 'Disabled by Admin';
        if (window.showToast) window.showToast(`Integration "${item.name}" disabled.`, 'error');
    } else {
        item.status = 'Connected';
        item.health = '99.9%';
        item.healthStatus = 'Operational';
        if (window.showToast) window.showToast(`Integration "${item.name}" reconnected!`, 'success');
    }

    updateMetricsSummary();
    renderIntegrationsTable(allIntegrations);
}

function deleteWebhookEndpoint(endpoint) {
    if (confirm(`Are you sure you want to delete webhook endpoint "${endpoint}"?`)) {
        webhookEndpointsList = webhookEndpointsList.filter(w => w.endpoint !== endpoint);
        renderWebhooksTable();
        if (window.showToast) window.showToast(`Webhook Endpoint "${endpoint}" deleted.`, 'error');
    }
}

/* ──────────────────────────────────────────────────────────
   SLIDE-OVER SIDE DRAWER POP-UP MODAL HANDLERS
────────────────────────────────────────────────────────── */
function initDrawerListeners() {
    const backdrop = document.getElementById('integ-details-drawer-backdrop');
    const closeBtn = document.getElementById('btnCloseIntegDetailsDrawer');
    const testConnBtn = document.getElementById('btnIddTestConn');
    const disableBtn = document.getElementById('btnIddDisable');

    if (closeBtn) closeBtn.addEventListener('click', closeIntegDetailsDrawer);

    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeIntegDetailsDrawer();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeIntegDetailsDrawer();
    });

    if (testConnBtn) {
        testConnBtn.addEventListener('click', () => {
            testConnBtn.disabled = true;
            testConnBtn.innerHTML = `Pinging endpoint...`;
            setTimeout(() => {
                testConnBtn.disabled = false;
                testConnBtn.innerHTML = `<svg width="13" height="13" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z"></path></svg> Test Connection`;
                if (window.showToast) window.showToast('Connection Test Succeeded! Ping: 28ms (HTTP 200 OK)', 'success');
            }, 800);
        });
    }

    if (disableBtn) {
        disableBtn.addEventListener('click', () => {
            toggleIntegStatus(selectedIntegId);
            const item = allIntegrations.find(i => i.id === selectedIntegId);
            if (item) updateDetailsDrawer(item);
        });
    }
}

function openIntegDetailsDrawer(id) {
    selectedIntegId = id;
    const item = allIntegrations.find(i => i.id === id);
    if (!item) return;

    renderIntegrationsTable(allIntegrations);
    updateDetailsDrawer(item);

    const backdrop = document.getElementById('integ-details-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        requestAnimationFrame(() => {
            backdrop.classList.add('active', 'show');
        });
    }
}

function closeIntegDetailsDrawer() {
    const backdrop = document.getElementById('integ-details-drawer-backdrop');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        setTimeout(() => {
            backdrop.classList.add('hidden');
        }, 250);
    }
}

function updateDetailsDrawer(item) {
    const iddLogo = document.getElementById('iddLogo');
    const iddTitle = document.getElementById('iddTitle');
    const iddStatus = document.getElementById('iddStatus');
    const iddEnvHeader = document.getElementById('iddEnvHeader');
    const iddDesc = document.getElementById('iddDesc');
    const iddProvider = document.getElementById('iddProvider');
    const iddCategory = document.getElementById('iddCategory');
    const iddStatusMeta = document.getElementById('iddStatusMeta');
    const iddEnv = document.getElementById('iddEnv');
    const iddClientId = document.getElementById('iddClientId');
    const iddRedirectUri = document.getElementById('iddRedirectUri');
    const iddLastTest = document.getElementById('iddLastTest');
    const iddHealth = document.getElementById('iddHealth');
    const iddScopes = document.getElementById('iddScopes');
    const btnIddDisable = document.getElementById('btnIddDisable');
    const cfgEndpointInput = document.getElementById('cfg-endpoint-input');

    if (iddLogo) iddLogo.innerHTML = item.logoSvg;
    if (iddTitle) iddTitle.textContent = item.name;
    if (iddDesc) iddDesc.textContent = item.desc;
    if (iddProvider) iddProvider.textContent = item.provider;
    if (iddCategory) iddCategory.textContent = item.category;
    if (iddClientId) iddClientId.textContent = item.clientId;
    if (iddRedirectUri) iddRedirectUri.textContent = item.redirectUri;
    if (iddLastTest) iddLastTest.textContent = item.lastTest;
    if (cfgEndpointInput) cfgEndpointInput.value = item.redirectUri || 'https://api.hyrrapp.com/callback';

    let statusClass = 'connected';
    if (item.status === 'Configuration Required') statusClass = 'config';
    if (item.status === 'Disconnected') statusClass = 'disconnected';
    if (item.status === 'Degraded') statusClass = 'degraded';

    if (iddStatus) {
        iddStatus.className = `sa-status-pill-integ ${statusClass}`;
        iddStatus.textContent = item.status;
    }
    if (iddStatusMeta) {
        iddStatusMeta.className = `sa-status-pill-integ ${statusClass}`;
        iddStatusMeta.textContent = item.status;
    }
    if (iddEnvHeader) {
        iddEnvHeader.className = `sa-env-pill ${item.env.toLowerCase()}`;
        iddEnvHeader.textContent = item.env;
    }
    if (iddEnv) {
        iddEnv.className = `sa-env-pill ${item.env.toLowerCase()}`;
        iddEnv.textContent = item.env;
    }

    if (iddHealth) {
        iddHealth.className = `sa-status-pill-integ ${statusClass}`;
        iddHealth.textContent = item.healthStatus;
    }

    if (iddScopes && item.scopes) {
        iddScopes.innerHTML = item.scopes.map(s => `<span class="sa-scope-tag">${s}</span>`).join('');
    }

    if (btnIddDisable) {
        if (item.status === 'Connected') {
            btnIddDisable.textContent = 'Disable Integration';
            btnIddDisable.style.background = '#dc2626';
        } else {
            btnIddDisable.textContent = 'Enable / Reconnect Integration';
            btnIddDisable.style.background = '#16a34a';
        }
    }

    switchDrawerTab('overview');
}

function switchDrawerTab(tabName) {
    document.querySelectorAll('.sa-idd-tab').forEach(tab => {
        tab.classList.toggle('active', tab.getAttribute('data-tab') === tabName);
    });

    document.querySelectorAll('.sa-tab-panel').forEach(panel => {
        if (panel.id === `tab-panel-${tabName}`) {
            panel.classList.remove('hidden');
            panel.classList.add('active');
        } else {
            panel.classList.remove('active');
            panel.classList.add('hidden');
        }
    });
}

function confirmDeleteIntegration() {
    const item = allIntegrations.find(i => i.id === selectedIntegId);
    if (!item) return;

    if (confirm(`Are you sure you want to delete integration "${item.name}"?`)) {
        allIntegrations = allIntegrations.filter(i => i.id !== selectedIntegId);
        updateMetricsSummary();
        renderIntegrationsTable(allIntegrations);
        closeIntegDetailsDrawer();
        if (window.showToast) window.showToast(`Integration "${item.name}" deleted successfully.`, 'success');
    }
}

/* API Credentials Modal Handlers */
function openApiCredModal(name, maskedKey, fullKey, created, lastUsed) {
    const modal = document.getElementById('api-cred-modal');
    if (!modal) return;

    document.getElementById('apiCredName').textContent = name;
    document.getElementById('apiCredMasked').textContent = maskedKey;
    document.getElementById('apiCredFull').textContent = fullKey;
    document.getElementById('apiCredCreated').textContent = created;
    document.getElementById('apiCredLastUsed').textContent = lastUsed;

    modal.classList.remove('hidden');
    modal.classList.add('active', 'show');
}

function closeApiCredModal() {
    const modal = document.getElementById('api-cred-modal');
    if (modal) {
        modal.classList.remove('active', 'show');
        modal.classList.add('hidden');
    }
}

function openGenerateApiKeyModal() {
    const name = prompt('Enter a name for the new API Key:', 'Partner API Key');
    if (!name) return;

    const newKey = {
        name,
        maskedKey: '••••••••••••' + Math.floor(1000 + Math.random() * 9000),
        fullKey: 'hyrr_live_pk_' + Math.random().toString(36).substring(2, 15),
        status: 'Active',
        created: 'Just now',
        lastUsed: 'Never'
    };

    apiCredentialsList.unshift(newKey);
    renderApiCredentialsTable();
    if (window.showToast) window.showToast(`API Key "${name}" generated!`, 'success');
}

function rotateApiKey(name) {
    const keyName = name || document.getElementById('apiCredName')?.textContent || 'API Key';
    if (confirm(`Are you sure you want to rotate key "${keyName}"? The old key will immediately expire.`)) {
        if (window.showToast) window.showToast(`API Key "${keyName}" rotated successfully! New key issued.`, 'success');
        closeApiCredModal();
    }
}

function revokeApiKey(name) {
    const keyName = name || document.getElementById('apiCredName')?.textContent || 'API Key';
    if (confirm(`Are you sure you want to revoke key "${keyName}"? This action cannot be undone.`)) {
        apiCredentialsList = apiCredentialsList.filter(k => k.name !== keyName);
        renderApiCredentialsTable();
        if (window.showToast) window.showToast(`API Key "${keyName}" has been revoked!`, 'error');
        closeApiCredModal();
    }
}

/* Webhook Modal Handlers */
function openWebhookModal(endpoint, events, status, successRate) {
    const modal = document.getElementById('webhook-modal');
    if (!modal) return;

    document.getElementById('whModalEndpoint').textContent = endpoint;
    document.getElementById('whModalEvents').textContent = events;
    const statusEl = document.getElementById('whModalStatus');
    statusEl.textContent = status;
    statusEl.className = `sa-status-pill-integ ${status === 'Active' ? 'connected' : 'degraded'}`;
    document.getElementById('whModalRate').textContent = successRate;

    modal.classList.remove('hidden');
    modal.classList.add('active', 'show');
}

function closeWebhookModal() {
    const modal = document.getElementById('webhook-modal');
    if (modal) {
        modal.classList.remove('active', 'show');
        modal.classList.add('hidden');
    }
}

function openAddWebhookModal() {
    const endpoint = prompt('Enter new Webhook Endpoint URL:', 'https://client-app.com/webhooks/hyrr-events');
    if (!endpoint) return;

    webhookEndpointsList.push({
        endpoint: endpoint.length > 25 ? endpoint.substring(0, 22) + '...' : endpoint,
        events: 'ALL events',
        status: 'Active',
        statusClass: 'connected',
        successRate: '100%'
    });
    renderWebhooksTable();
    if (window.showToast) window.showToast(`Webhook Endpoint registered: ${endpoint}`, 'success');
}

function testWebhookPayload() {
    if (window.showToast) window.showToast('Test event payload dispatched! Receiver responded HTTP 200 OK (14ms)', 'success');
}

function openActivityDetails(integration, event, actor, timestamp) {
    if (window.showToast) {
        window.showToast(`Log Event: [${timestamp}] ${integration} — ${event} by ${actor}`, 'info');
    }
}

/* Copy to Clipboard Utility */
function copyToClipboard(text, label = 'Text') {
    if (!text) return;
    navigator.clipboard.writeText(text).then(() => {
        if (window.showToast) window.showToast(`${label} copied to clipboard!`, 'info');
    }).catch(() => {
        if (window.showToast) window.showToast(`Copied: ${text}`, 'info');
    });
}

/* Filters Handler */
function initFilters() {
    const searchInput = document.getElementById('searchIntegInput');
    const categorySelect = document.getElementById('filterIntegCategory');
    const statusSelect = document.getElementById('filterIntegStatus');
    const envSelect = document.getElementById('filterIntegEnv');
    const btnReset = document.getElementById('btnResetIntegFilters');

    const filterHandler = () => {
        const query = searchInput ? searchInput.value.toLowerCase().trim() : '';
        const selectedCat = categorySelect ? categorySelect.value : 'ALL';
        const selectedStatus = statusSelect ? statusSelect.value : 'ALL';
        const selectedEnv = envSelect ? envSelect.value : 'ALL';

        const filtered = allIntegrations.filter(item => {
            const matchesQuery = !query || item.name.toLowerCase().includes(query) || item.provider.toLowerCase().includes(query) || item.category.toLowerCase().includes(query) || item.desc.toLowerCase().includes(query);
            const matchesCat = selectedCat === 'ALL' || item.category === selectedCat;
            const matchesStatus = selectedStatus === 'ALL' || item.status === selectedStatus;
            const matchesEnv = selectedEnv === 'ALL' || item.env === selectedEnv;
            return matchesQuery && matchesCat && matchesStatus && matchesEnv;
        });

        renderIntegrationsTable(filtered);
    };

    if (searchInput) searchInput.addEventListener('input', filterHandler);
    if (categorySelect) categorySelect.addEventListener('change', filterHandler);
    if (statusSelect) statusSelect.addEventListener('change', filterHandler);
    if (envSelect) envSelect.addEventListener('change', filterHandler);

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (categorySelect) categorySelect.value = 'ALL';
            if (statusSelect) statusSelect.value = 'ALL';
            if (envSelect) envSelect.value = 'ALL';
            renderIntegrationsTable(allIntegrations);
        });
    }
}

function initRefreshButton() {
    const btn = document.getElementById('btnRefreshInteg');
    if (btn) {
        btn.addEventListener('click', async () => {
            await loadIntegrations();
            renderApiCredentialsTable();
            renderWebhooksTable();
            renderRecentActivityTable();
            if (window.showToast) window.showToast('Integrations & Webhooks refreshed!', 'info');
        });
    }
}

// Global Exports
window.selectWizServiceCard = selectWizServiceCard;
window.selectWizEnv = selectWizEnv;
window.runWizDiagnosticTest = runWizDiagnosticTest;
window.goToWizStep = goToWizStep;
window.togglePasswordVisibility = togglePasswordVisibility;
window.openIntegDetailsDrawer = openIntegDetailsDrawer;
window.closeIntegDetailsDrawer = closeIntegDetailsDrawer;
window.switchDrawerTab = switchDrawerTab;
window.showIntegContextMenu = showIntegContextMenu;
window.closeContextMenu = closeContextMenu;
window.openApiCredModal = openApiCredModal;
window.closeApiCredModal = closeApiCredModal;
window.openWebhookModal = openWebhookModal;
window.closeWebhookModal = closeWebhookModal;
window.openGenerateApiKeyModal = openGenerateApiKeyModal;
window.openAddWebhookModal = openAddWebhookModal;
window.rotateApiKey = rotateApiKey;
window.revokeApiKey = revokeApiKey;
window.testWebhookPayload = testWebhookPayload;
window.openActivityDetails = openActivityDetails;
window.copyToClipboard = copyToClipboard;
window.confirmDeleteIntegration = confirmDeleteIntegration;
window.quickTestConnection = quickTestConnection;
window.toggleIntegStatus = toggleIntegStatus;
window.deleteWebhookEndpoint = deleteWebhookEndpoint;
