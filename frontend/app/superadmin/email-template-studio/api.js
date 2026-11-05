/**
 * Module 19: Super Admin Email Template Studio API Client
 * Location: /app/superadmin/email-template-studio/api.js
 *
 * Communicates with hyrrapp-notification-service via the API Gateway:
 * Primary route: /api/v1/admin/email-template-studio/*
 * Fallback route: /api/admin/email-template-studio/*
 */
window.EmailTemplateStudioApi = {
    BASE_PRIMARY: '/api/v1/admin/email-template-studio',
    BASE_FALLBACK: '/api/admin/email-template-studio',

    getAuthHeaders(correlationId = null) {
        const token = localStorage.getItem('hyrr_access_token')
            || localStorage.getItem('auth_token')
            || localStorage.getItem('token');
        const headers = {
            'Accept': 'application/json',
            'Content-Type': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        if (correlationId) {
            headers['X-Correlation-Id'] = correlationId;
        }
        return headers;
    },

    async request(method, subPath, queryParams = {}, bodyObj = null, abortSignal = null) {
        const qs = new URLSearchParams();
        Object.entries(queryParams || {}).forEach(([k, v]) => {
            if (v !== undefined && v !== null && String(v).trim() !== '') {
                qs.append(k, String(v).trim());
            }
        });
        const suffix = qs.toString() ? `${subPath}?${qs.toString()}` : subPath;
        const correlationId = `studio-ui-${Date.now()}`;

        const fetchOptions = {
            method,
            headers: this.getAuthHeaders(correlationId),
            signal: abortSignal
        };
        if (bodyObj !== null && method !== 'GET') {
            fetchOptions.body = JSON.stringify(bodyObj);
        }

        let response = await fetch(`${this.BASE_PRIMARY}${suffix}`, fetchOptions);
        if (response.status === 404 && method === 'GET') {
            response = await fetch(`${this.BASE_FALLBACK}${suffix}`, fetchOptions);
        }

        const payload = await response.json().catch(() => null);

        if (response.status === 401 || response.status === 403) {
            const msg = payload && payload.message
                ? payload.message
                : (response.status === 401
                    ? 'Session expired or authentication required (401). Please sign in as a Super Admin.'
                    : 'Permission denied (403). Platform Super Admin privileges are required.');
            const err = new Error(msg);
            err.status = response.status;
            err.code = payload && payload.code ? payload.code : 'AUTH_ERROR';
            throw err;
        }

        if (!response.ok) {
            const msg = payload && payload.message
                ? payload.message
                : `Studio API request failed with HTTP ${response.status}`;
            const err = new Error(msg);
            err.status = response.status;
            err.code = payload && payload.code ? payload.code : 'API_ERROR';
            err.details = payload && payload.data ? payload.data : null;
            throw err;
        }

        return payload && payload.data !== undefined ? payload.data : payload;
    },

    listTemplates(params = {}, signal = null) {
        return this.request('GET', '/templates', params, null, signal);
    },

    getTemplateDetail(templateKey, locale = 'en', signal = null) {
        return this.request('GET', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}`, {}, null, signal);
    },

    getVersionHistory(templateKey, locale = 'en', signal = null) {
        return this.request('GET', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/versions`, {}, null, signal);
    },

    compareVersions(templateKey, locale, baseVersion, targetVersion, signal = null) {
        return this.request(
            'GET',
            `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/compare`,
            { baseVersion, targetVersion },
            null,
            signal
        );
    },

    validateDraft(templateKey, locale, draftBody) {
        return this.request('POST', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/validate`, {}, draftBody);
    },

    previewTemplate(templateKey, locale, versionNumber, draftBody = null) {
        const q = versionNumber ? { versionNumber } : {};
        return this.request('POST', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/preview`, q, draftBody);
    },

    saveDraft(templateKey, locale, draftBody) {
        return this.request('POST', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/drafts`, {}, draftBody);
    },

    publishVersion(templateKey, locale, publishBody) {
        return this.request('POST', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/publish`, {}, publishBody);
    },

    rollbackVersion(templateKey, locale, targetVersion, rollbackBody) {
        return this.request(
            'POST',
            `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/rollback/${encodeURIComponent(targetVersion)}`,
            {},
            rollbackBody
        );
    },

    sendTestEmail(templateKey, locale, testSendBody) {
        return this.request('POST', `/templates/${encodeURIComponent(templateKey)}/locales/${encodeURIComponent(locale)}/test-send`, {}, testSendBody);
    },

    getAuditEvents(templateKey = null, locale = null) {
        return this.request('GET', '/audit-events', { templateKey, locale });
    },

    getTestSendPosture() {
        return this.request('GET', '/test-send-posture');
    }
};

