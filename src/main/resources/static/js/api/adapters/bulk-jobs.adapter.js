/**
 * HirrApp Bulk Job Operations Adapter
 * Module 30 — Bulk Job Import, Export, Validation & Duplicate Detection
 *
 * Implements:
 * - CSV template download & field specs
 * - Dry-run import validation & preview
 * - Bulk job import execution (Drafts or Direct Publish)
 * - Row error report download
 * - Secure, formula-injection-safe CSV job export
 */

export const bulkJobsAdapter = {
    /**
     * Download the standard CSV import template.
     */
    async downloadTemplate() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/template', {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to download import template');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'jobs_bulk_import_template.csv';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    },

    /**
     * Retrieve field specifications and format documentation for the template.
     */
    async getTemplateFields() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/template/fields', {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        const json = await res.json();
        return json?.data || [];
    },

    /**
     * Dry-run validation and preview without database writes.
     */
    async validateImport(file, companyId = null) {
        const formData = new FormData();
        formData.append('file', file);
        if (companyId) formData.append('companyId', companyId);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/validate', {
            method: 'POST',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: formData
        });

        const json = await res.json();
        if (!res.ok) {
            throw new Error(json?.message || 'Failed to validate bulk import file');
        }
        return json?.data;
    },

    /**
     * Confirm and process bulk job import.
     */
    async processImport(file, options = {}) {
        const formData = new FormData();
        formData.append('file', file);
        formData.append('importMode', options.importMode || 'CREATE_DRAFT');
        if (options.companyId) formData.append('companyId', options.companyId);
        if (options.clientBatchId) formData.append('clientBatchId', options.clientBatchId);
        if (options.skipDuplicates !== undefined) formData.append('skipDuplicates', options.skipDuplicates);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch('/api/v1/jobs/bulk/import', {
            method: 'POST',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            },
            body: formData
        });

        const json = await res.json();
        if (!res.ok) {
            throw new Error(json?.message || 'Failed to process bulk job import');
        }
        return json?.data;
    },

    /**
     * Retrieve status and row results of an import batch.
     */
    async getBatchStatus(batchReference, companyId = null) {
        const query = companyId ? `?companyId=${companyId}` : '';
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/jobs/bulk/batches/${batchReference}${query}`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json?.message || 'Failed to load batch status');
        return json?.data;
    },

    /**
     * Download CSV report of failed and duplicate rows for an import batch.
     */
    async downloadRowErrors(batchReference, companyId = null) {
        const query = companyId ? `?companyId=${companyId}` : '';
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/jobs/bulk/batches/${batchReference}/errors-csv${query}`, {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to download error report');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `${batchReference}_errors.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    },

    /**
     * Filtered, authorized, CSV formula-injection-safe export of jobs.
     */
    async exportJobs(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.status && params.status !== 'ALL') queryParams.append('status', params.status);
        if (params.department && params.department !== 'ALL') queryParams.append('department', params.department);
        if (params.location && params.location !== 'ALL') queryParams.append('location', params.location);
        if (params.employmentType && params.employmentType !== 'ALL') queryParams.append('employmentType', params.employmentType);
        if (params.searchTerm) queryParams.append('searchTerm', params.searchTerm);
        if (params.from) queryParams.append('from', params.from);
        if (params.to) queryParams.append('to', params.to);

        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/jobs/bulk/export?${queryParams.toString()}`, {
            method: 'GET',
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) throw new Error('Failed to export jobs');
        const blob = await res.blob();
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `jobs_export_${new Date().toISOString().split('T')[0]}.csv`;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        window.URL.revokeObjectURL(url);
    }
};
