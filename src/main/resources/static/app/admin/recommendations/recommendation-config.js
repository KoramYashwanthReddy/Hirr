/**
 * HirrApp - Recommendation Engine Admin Configuration Controller
 * Module 04: Recommendation Configuration, Feature Flags & Security Enforcement
 * Pure Vanilla JavaScript (ES6+), Enterprise-grade client integration.
 */
(function () {
    'use strict';

    // State management
    const state = {
        scope: 'global', // 'global' or 'tenant'
        companyId: null,
        currentConfig: null,
        flags: [],
        isLoading: false,
        currentUser: null
    };

    // DOM Elements
    const elements = {
        scopeSelector: document.getElementById('scope-selector'),
        companyInputContainer: document.getElementById('company-input-container'),
        companyIdInput: document.getElementById('company-id-input'),
        fetchScopeBtn: document.getElementById('fetch-scope-btn'),
        saveConfigBtn: document.getElementById('save-config-btn'),
        resetDefaultsBtn: document.getElementById('reset-defaults-btn'),
        flagsContainer: document.getElementById('flags-container'),
        statusBanner: document.getElementById('status-banner'),
        toastContainer: document.getElementById('toast-container'),

        // Engine-wide toggles
        engineEnabledToggle: document.getElementById('engine-enabled-toggle'),

        // Category toggles
        catJobs: document.getElementById('cat-jobs'),
        catSimilarJobs: document.getElementById('cat-similar-jobs'),
        catCompanies: document.getElementById('cat-companies'),
        catPeople: document.getElementById('cat-people'),
        catCandidates: document.getElementById('cat-candidates'),
        catSkillGaps: document.getElementById('cat-skill-gaps'),
        catHiringActions: document.getElementById('cat-hiring-actions'),
        catInterviewPrep: document.getElementById('cat-interview-prep'),

        // Limits & Thresholds
        defaultLimit: document.getElementById('default-limit'),
        maxLimit: document.getElementById('max-limit'),
        minScoreThreshold: document.getElementById('min-score-threshold'),
        cacheTtlSeconds: document.getElementById('cache-ttl-seconds'),
        refreshIntervalMinutes: document.getElementById('refresh-interval-minutes'),

        // Weights
        weightSemantic: document.getElementById('weight-semantic'),
        weightSkill: document.getElementById('weight-skill'),
        weightExperience: document.getElementById('weight-experience'),
        weightLocation: document.getElementById('weight-location'),
        weightIndustry: document.getElementById('weight-industry')
    };

    // Helper: Auth Headers
    function getAuthHeaders() {
        const token = localStorage.getItem('hyrr_token') || sessionStorage.getItem('hyrr_token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    }

    // Helper: Toast Notification
    function showToast(message, type = 'info') {
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        toast.innerHTML = `
            <div class="toast-content">
                <span class="toast-icon">${type === 'success' ? '✓' : type === 'error' ? '⚠' : 'ℹ'}</span>
                <span class="toast-message">${escapeHtml(message)}</span>
            </div>
            <button class="toast-close" aria-label="Close">&times;</button>
        `;
        toast.querySelector('.toast-close').addEventListener('click', () => toast.remove());
        elements.toastContainer.appendChild(toast);
        setTimeout(() => {
            if (toast.parentElement) {
                toast.classList.add('fade-out');
                setTimeout(() => toast.remove(), 300);
            }
        }, 5000);
    }

    function escapeHtml(str) {
        if (!str) return '';
        const div = document.createElement('div');
        div.textContent = str;
        return div.innerHTML;
    }

    // API Calls
    async function fetchEffectiveConfig() {
        setLoading(true);
        try {
            let url = '/api/v1/recommendations/config/effective';
            if (state.scope === 'tenant' && state.companyId) {
                url += `?companyId=${encodeURIComponent(state.companyId)}`;
            }

            const response = await fetch(url, { credentials: 'include', headers: getAuthHeaders() });
            if (!response.ok) {
                const errData = await response.json().catch(() => ({}));
                throw new Error(errData.message || `Failed to fetch configuration (${response.status})`);
            }

            const data = await response.json();
            const config = data.data || data;
            state.currentConfig = config;
            renderConfig(config);
            showToast('Recommendation configuration loaded successfully', 'success');
        } catch (err) {
            console.error('Error fetching config:', err);
            showToast(err.message || 'Error loading recommendation configuration', 'error');
        } finally {
            setLoading(false);
        }
    }

    async function fetchFeatureFlags() {
        try {
            let url = '/api/v1/recommendations/config/flags';
            if (state.scope === 'tenant' && state.companyId) {
                url += `?companyId=${encodeURIComponent(state.companyId)}`;
            }

            const response = await fetch(url, { credentials: 'include', headers: getAuthHeaders() });
            if (!response.ok) return;

            const data = await response.json();
            state.flags = data.data || data;
            renderFeatureFlags(state.flags);
        } catch (err) {
            console.warn('Could not load feature flags:', err);
        }
    }

    async function saveConfig() {
        setLoading(true);
        try {
            const payload = collectFormData();
            let url = '/api/v1/recommendations/config/global';
            if (state.scope === 'tenant') {
                if (!state.companyId) {
                    showToast('Please specify a valid Company ID for tenant configuration', 'error');
                    setLoading(false);
                    return;
                }
                url = `/api/v1/recommendations/config/tenant/${encodeURIComponent(state.companyId)}`;
            }

            const response = await fetch(url, {
                method: 'PUT',
                credentials: 'include',
                headers: getAuthHeaders(),
                body: JSON.stringify(payload)
            });

            if (!response.ok) {
                const errData = await response.json().catch(() => ({}));
                throw new Error(errData.message || `Failed to save configuration (${response.status})`);
            }

            const data = await response.json();
            state.currentConfig = data.data || data;
            renderConfig(state.currentConfig);
            showToast('Recommendation configuration updated and activated successfully', 'success');
            await fetchFeatureFlags();
        } catch (err) {
            console.error('Error saving config:', err);
            showToast(err.message || 'Error saving configuration', 'error');
        } finally {
            setLoading(false);
        }
    }

    function collectFormData() {
        return {
            engineEnabled: elements.engineEnabledToggle.checked,
            jobsEnabled: elements.catJobs.checked,
            similarJobsEnabled: elements.catSimilarJobs.checked,
            companiesEnabled: elements.catCompanies.checked,
            peopleEnabled: elements.catPeople.checked,
            candidatesEnabled: elements.catCandidates.checked,
            skillGapsEnabled: elements.catSkillGaps.checked,
            hiringActionsEnabled: elements.catHiringActions.checked,
            interviewPrepEnabled: elements.catInterviewPrep.checked,

            defaultLimit: parseInt(elements.defaultLimit.value, 10),
            maxLimit: parseInt(elements.maxLimit.value, 10),
            minScoreThreshold: parseFloat(elements.minScoreThreshold.value),
            cacheTtlSeconds: parseInt(elements.cacheTtlSeconds.value, 10),
            refreshIntervalMinutes: parseInt(elements.refreshIntervalMinutes.value, 10),

            rankingWeights: {
                semantic: parseFloat(elements.weightSemantic.value),
                skill: parseFloat(elements.weightSkill.value),
                experience: parseFloat(elements.weightExperience.value),
                location: parseFloat(elements.weightLocation.value),
                industry: parseFloat(elements.weightIndustry.value)
            }
        };
    }

    function renderConfig(cfg) {
        if (!cfg) return;

        elements.engineEnabledToggle.checked = Boolean(cfg.engineEnabled);

        elements.catJobs.checked = Boolean(cfg.jobsEnabled);
        elements.catSimilarJobs.checked = Boolean(cfg.similarJobsEnabled);
        elements.catCompanies.checked = Boolean(cfg.companiesEnabled);
        elements.catPeople.checked = Boolean(cfg.peopleEnabled);
        elements.catCandidates.checked = Boolean(cfg.candidatesEnabled);
        elements.catSkillGaps.checked = Boolean(cfg.skillGapsEnabled);
        elements.catHiringActions.checked = Boolean(cfg.hiringActionsEnabled);
        elements.catInterviewPrep.checked = Boolean(cfg.interviewPrepEnabled);

        elements.defaultLimit.value = cfg.defaultLimit ?? 10;
        elements.maxLimit.value = cfg.maxLimit ?? 50;
        elements.minScoreThreshold.value = cfg.minScoreThreshold ?? 0.35;
        elements.cacheTtlSeconds.value = cfg.cacheTtlSeconds ?? 1800;
        elements.refreshIntervalMinutes.value = cfg.refreshIntervalMinutes ?? 60;

        const weights = cfg.rankingWeights || {};
        elements.weightSemantic.value = weights.semantic ?? 0.35;
        elements.weightSkill.value = weights.skill ?? 0.30;
        elements.weightExperience.value = weights.experience ?? 0.15;
        elements.weightLocation.value = weights.location ?? 0.10;
        elements.weightIndustry.value = weights.industry ?? 0.10;

        if (elements.statusBanner) {
            elements.statusBanner.textContent = `Effective Scope: ${cfg.scope || 'GLOBAL'} (Source: ${cfg.source || 'APPLICATION_PROPERTIES'})`;
        }
    }

    function renderFeatureFlags(flags) {
        if (!elements.flagsContainer) return;
        elements.flagsContainer.innerHTML = '';

        if (!flags || flags.length === 0) {
            elements.flagsContainer.innerHTML = '<p class="text-muted">No feature flags registered for this scope.</p>';
            return;
        }

        const table = document.createElement('table');
        table.className = 'table table-flags';
        table.innerHTML = `
            <thead>
                <tr>
                    <th>Flag Key</th>
                    <th>Status</th>
                    <th>Source</th>
                    <th>Description</th>
                </tr>
            </thead>
            <tbody>
                ${flags.map(f => `
                    <tr>
                        <td><code>${escapeHtml(f.flagKey)}</code></td>
                        <td>
                            <span class="badge ${f.enabled ? 'badge-success' : 'badge-danger'}">
                                ${f.enabled ? 'ENABLED' : 'DISABLED'}
                            </span>
                        </td>
                        <td><span class="badge badge-info">${escapeHtml(f.source || 'GLOBAL')}</span></td>
                        <td>${escapeHtml(f.description || '')}</td>
                    </tr>
                `).join('')}
            </tbody>
        `;
        elements.flagsContainer.appendChild(table);
    }

    function setLoading(isLoading) {
        state.isLoading = isLoading;
        if (elements.saveConfigBtn) elements.saveConfigBtn.disabled = isLoading;
        if (elements.fetchScopeBtn) elements.fetchScopeBtn.disabled = isLoading;
        if (elements.resetDefaultsBtn) elements.resetDefaultsBtn.disabled = isLoading;
    }

    // Event Bindings
    function bindEvents() {
        if (elements.scopeSelector) {
            elements.scopeSelector.addEventListener('change', (e) => {
                state.scope = e.target.value;
                if (state.scope === 'tenant') {
                    elements.companyInputContainer.style.display = 'block';
                } else {
                    elements.companyInputContainer.style.display = 'none';
                    state.companyId = null;
                }
            });
        }

        if (elements.fetchScopeBtn) {
            elements.fetchScopeBtn.addEventListener('click', () => {
                if (state.scope === 'tenant') {
                    state.companyId = elements.companyIdInput.value.trim();
                }
                fetchEffectiveConfig();
                fetchFeatureFlags();
            });
        }

        if (elements.saveConfigBtn) {
            elements.saveConfigBtn.addEventListener('click', (e) => {
                e.preventDefault();
                saveConfig();
            });
        }

        if (elements.resetDefaultsBtn) {
            elements.resetDefaultsBtn.addEventListener('click', () => {
                if (confirm('Are you sure you want to reset all recommendation settings to safe enterprise defaults?')) {
                    renderConfig({
                        engineEnabled: true,
                        jobsEnabled: true,
                        similarJobsEnabled: true,
                        companiesEnabled: true,
                        peopleEnabled: true,
                        candidatesEnabled: true,
                        skillGapsEnabled: true,
                        hiringActionsEnabled: true,
                        interviewPrepEnabled: true,
                        defaultLimit: 10,
                        maxLimit: 50,
                        minScoreThreshold: 0.35,
                        cacheTtlSeconds: 1800,
                        refreshIntervalMinutes: 60,
                        rankingWeights: {
                            semantic: 0.35,
                            skill: 0.30,
                            experience: 0.15,
                            location: 0.10,
                            industry: 0.10
                        }
                    });
                    showToast('Settings reset to defaults. Click "Save Configuration" to apply.', 'info');
                }
            });
        }
    }

    // Initialization
    function init() {
        bindEvents();
        fetchEffectiveConfig();
        fetchFeatureFlags();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
