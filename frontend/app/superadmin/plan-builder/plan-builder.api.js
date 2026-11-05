/* Super Admin Dynamic Subscription Plan Builder API Client */
const PlanBuilderApi = {
    baseUrl: '/api/v1/superadmin/subscription/plan-builder',

    getHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    },

    async getPlans(audience = null) {
        const params = audience ? `?audience=${encodeURIComponent(audience)}` : '';
        const res = await fetch(`${this.baseUrl}/plans${params}`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch plans');
        return json.data || [];
    },

    async getPlanConfiguration(planId) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to load plan configuration');
        return json.data;
    },

    async reviewConfigurationChanges(planId, payload) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/review`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Configuration review failed');
        return json.data;
    },

    async savePlanConfiguration(planId, payload) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}`, {
            method: 'PUT',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to save plan configuration');
        return json.data;
    },

    async comparePlans(planIdA, planIdB) {
        const res = await fetch(`${this.baseUrl}/compare?planIdA=${planIdA}&planIdB=${planIdB}`, {
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to compare plans');
        return json.data;
    },

    async createPlan(planData) {
        const res = await fetch(`${this.baseUrl}/plans`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(planData)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create plan');
        return json.data;
    },

    async updatePlanStatus(planId, status) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/status?status=${encodeURIComponent(status)}`, {
            method: 'PATCH',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to update plan status');
        return json.data;
    },

    async deletePlan(planId) {
        const res = await fetch(`${this.baseUrl}/plans/${encodeURIComponent(planId)}`, {
            method: 'DELETE',
            headers: this.getHeaders()
        });
        const json = await res.json().catch(() => ({}));
        if (!res.ok) throw new Error(json.message || `Failed to permanently delete plan (status ${res.status})`);
        return json.data || true;
    },

    /* Module 59 Governance & Lifecycle Extensions */
    async getPlanVersions(planId) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch plan version history');
        return json.data || [];
    },

    async getVersionDetails(planId, versionId) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to load version details');
        return json.data;
    },

    async saveDraftVersion(planId, payload, changeNotes = '') {
        const notesParam = changeNotes ? `?changeNotes=${encodeURIComponent(changeNotes)}` : '';
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/draft${notesParam}`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to save draft version');
        return json.data;
    },

    async previewVersionDiff(planId, versionId) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/preview`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to preview version diff');
        return json.data;
    },

    async validateVersion(planId, versionId) {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/validate`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Version validation failed');
        return json.data;
    },

    async submitForApproval(planId, versionId, changeNotes = '') {
        const notesParam = changeNotes ? `?changeNotes=${encodeURIComponent(changeNotes)}` : '';
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/submit${notesParam}`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to submit version for approval');
        return json.data;
    },

    async approveVersion(planId, versionId, notes = 'Approved') {
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/approve`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({ notes })
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to approve plan version');
        return json.data;
    },

    async rejectVersion(planId, versionId, reason = 'Rejected by administrator') {
        const reasonParam = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/reject${reasonParam}`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to reject plan version');
        return json.data;
    },

    async activateVersion(planId, versionId, expectedPlanVersion = null) {
        const verParam = expectedPlanVersion !== null ? `?expectedPlanVersion=${expectedPlanVersion}` : '';
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/activate${verParam}`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to activate plan version');
        return json.data;
    },

    async restoreHistoricalVersion(planId, versionId, reason = '') {
        const reasonParam = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        const res = await fetch(`${this.baseUrl}/plans/${planId}/versions/${versionId}/restore${reasonParam}`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to restore historical version');
        return json.data;
    },

    /* Module 60 Subscription Diagnostics & Reconciliation Client */
    diagBaseUrl: '/api/v1/superadmin/subscription/diagnostics',

    async getDiagnosticsOverview() {
        const res = await fetch(`${this.diagBaseUrl}/overview`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to load system diagnostics overview');
        return json.data;
    },

    async getPlanDiagnostics(planId) {
        const res = await fetch(`${this.diagBaseUrl}/plans/${planId}`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to load plan diagnostics');
        return json.data;
    },

    async getAccountDiagnostics(accountId) {
        const res = await fetch(`${this.diagBaseUrl}/accounts/${accountId}`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to load account diagnostics');
        return json.data;
    },

    async reconcileAllAccounts() {
        const res = await fetch(`${this.diagBaseUrl}/reconcile/all`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Usage reconciliation sweep failed');
        return json.data;
    },

    /* Module 27 Dependency Validation & Entitlement Evaluation Client */
    catalogBaseUrl: '/api/v1/superadmin/subscription/catalog',
    entitlementsBaseUrl: '/api/v1/entitlements',

    async validateFeatureDependencies(selectedFeatureKeys) {
        const res = await fetch(`${this.catalogBaseUrl}/validate-dependencies`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(selectedFeatureKeys)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to validate feature dependencies');
        return json.data;
    },

    async getCascadingDependencies(featureKey) {
        const res = await fetch(`${this.catalogBaseUrl}/dependencies/cascading?featureKey=${encodeURIComponent(featureKey)}`, {
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to resolve cascading dependencies');
        return json.data || [];
    },

    async getDependentFeatures(featureKey) {
        const res = await fetch(`${this.catalogBaseUrl}/dependencies/dependents?featureKey=${encodeURIComponent(featureKey)}`, {
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to resolve dependent features');
        return json.data || [];
    },

    async evaluateCompanyEntitlements(companyId) {
        const res = await fetch(`${this.entitlementsBaseUrl}/evaluate?companyId=${encodeURIComponent(companyId)}`, {
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to evaluate company entitlements');
        return json.data;
    }
};

window.PlanBuilderApi = PlanBuilderApi;

