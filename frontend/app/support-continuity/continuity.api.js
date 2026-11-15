/**
 * HirrApp — Enterprise Business Continuity & Disaster Recovery API Client (Module 130)
 */
const ContinuityApi = {
    baseUrl: '/api/v1/support/continuity',

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`);
        const json = await res.json();
        return json.data;
    },

    async getSummary() {
        const res = await fetch(`${this.baseUrl}/summary`);
        const json = await res.json();
        return json.data;
    },

    async listBiaFunctions(tier = '') {
        const params = tier ? `?tier=${encodeURIComponent(tier)}` : '';
        const res = await fetch(`${this.baseUrl}/bia-functions${params}`);
        const json = await res.json();
        return json.data;
    },

    async listObjectives(approvalStatus = '') {
        const params = approvalStatus ? `?approvalStatus=${encodeURIComponent(approvalStatus)}` : '';
        const res = await fetch(`${this.baseUrl}/objectives${params}`);
        const json = await res.json();
        return json.data;
    },

    async approveObjective(objectiveId, payload) {
        const res = await fetch(`${this.baseUrl}/objectives/${encodeURIComponent(objectiveId)}/approve`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Objective approval failed');
        return json.data;
    },

    async listBackups(scope = '') {
        const params = scope ? `?scope=${encodeURIComponent(scope)}` : '';
        const res = await fetch(`${this.baseUrl}/backups${params}`);
        const json = await res.json();
        return json.data;
    },

    async verifyBackup(inventoryId, payload = {}) {
        const res = await fetch(`${this.baseUrl}/backups/${encodeURIComponent(inventoryId)}/verify`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Backup verification failed');
        return json.data;
    },

    async listScenarios(severity = '') {
        const params = severity ? `?severity=${encodeURIComponent(severity)}` : '';
        const res = await fetch(`${this.baseUrl}/scenarios${params}`);
        const json = await res.json();
        return json.data;
    },

    async listRunbooks() {
        const res = await fetch(`${this.baseUrl}/runbooks`);
        const json = await res.json();
        return json.data;
    },

    async getRunbook(runbookId) {
        const res = await fetch(`${this.baseUrl}/runbooks/${encodeURIComponent(runbookId)}`);
        const json = await res.json();
        return json.data;
    },

    async listDrills(scenarioCode = '') {
        const params = scenarioCode ? `?scenarioCode=${encodeURIComponent(scenarioCode)}` : '';
        const res = await fetch(`${this.baseUrl}/drills${params}`);
        const json = await res.json();
        return json.data;
    },

    async executeDrill(payload) {
        const res = await fetch(`${this.baseUrl}/drills/execute`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Drill execution failed');
        return json.data;
    },

    async listReadinessChecks(status = '') {
        const params = status ? `?status=${encodeURIComponent(status)}` : '';
        const res = await fetch(`${this.baseUrl}/readiness-checks${params}`);
        const json = await res.json();
        return json.data;
    },

    async updateReadinessCheck(checkId, payload) {
        const res = await fetch(`${this.baseUrl}/readiness-checks/${encodeURIComponent(checkId)}/update`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Readiness update failed');
        return json.data;
    },

    async getAuditLedger(entityId = '') {
        const params = entityId ? `?entityId=${encodeURIComponent(entityId)}` : '';
        const res = await fetch(`${this.baseUrl}/audit-ledger${params}`);
        const json = await res.json();
        return json.data;
    }
};

window.ContinuityApi = ContinuityApi;

