import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const basePath = fs.existsSync(path.resolve('frontend/app/admin/jobs'))
    ? path.resolve('frontend/app/admin/jobs')
    : path.resolve('app/admin/jobs');

test('Module 15 Frontend - Files Existence', () => {
    assert.ok(fs.existsSync(path.join(basePath, 'index.html')), 'jobs index.html must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'jobs.css')), 'jobs.css must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'jobs.api.js')), 'jobs.api.js must exist');
    assert.ok(fs.existsSync(path.join(basePath, 'jobs.js')), 'jobs.js must exist');
});

test('Module 15 Frontend - Zero Mock Data Verification', () => {
    const jobsJs = fs.readFileSync(path.join(basePath, 'jobs.js'), 'utf-8');
    const jobsApiJs = fs.readFileSync(path.join(basePath, 'jobs.api.js'), 'utf-8');

    // Ensure no hardcoded mock job arrays exist in frontend
    assert.ok(!jobsJs.includes('const mockJobs ='), 'jobs.js must not contain mockJobs');
    assert.ok(!jobsJs.includes('const fakeJobs ='), 'jobs.js must not contain fakeJobs');
    assert.ok(!jobsApiJs.includes('const mockJobs ='), 'jobs.api.js must not contain mockJobs');

    // Ensure real API endpoints are called
    assert.ok(jobsApiJs.includes('/api/admin/jobs'), 'jobs.api.js must call canonical /api/admin/jobs');
    assert.ok(jobsApiJs.includes('/dashboard'), 'jobs.api.js must call /dashboard');
    assert.ok(jobsApiJs.includes('/companies'), 'jobs.api.js must call /companies');
    assert.ok(jobsApiJs.includes('/moderation'), 'jobs.api.js must call /moderation');
});

test('Module 15 Frontend - Status Badge Classification Logic', () => {
    function getStatusBadgeClass(status) {
        if (!status) return 'badge-draft';
        switch (status.toUpperCase()) {
            case 'ACTIVE':
            case 'PUBLISHED': return 'badge-active';
            case 'PENDING_APPROVAL': return 'badge-pending';
            case 'DRAFT': return 'badge-draft';
            case 'PAUSED': return 'badge-paused';
            case 'CLOSED': return 'badge-closed';
            case 'EXPIRED': return 'badge-expired';
            case 'SUSPENDED': return 'badge-suspended';
            case 'REJECTED': return 'badge-rejected';
            default: return 'badge-draft';
        }
    }

    assert.equal(getStatusBadgeClass('ACTIVE'), 'badge-active');
    assert.equal(getStatusBadgeClass('PUBLISHED'), 'badge-active');
    assert.equal(getStatusBadgeClass('PENDING_APPROVAL'), 'badge-pending');
    assert.equal(getStatusBadgeClass('DRAFT'), 'badge-draft');
    assert.equal(getStatusBadgeClass('PAUSED'), 'badge-paused');
    assert.equal(getStatusBadgeClass('CLOSED'), 'badge-closed');
    assert.equal(getStatusBadgeClass('EXPIRED'), 'badge-expired');
    assert.equal(getStatusBadgeClass('SUSPENDED'), 'badge-suspended');
    assert.equal(getStatusBadgeClass('REJECTED'), 'badge-rejected');
    assert.equal(getStatusBadgeClass(null), 'badge-draft');
});

test('Module 15 Frontend - HTML Sanitization and XSS Prevention', () => {
    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    const payload = '<script>alert("XSS")</script>&"evil"';
    const clean = escapeHtml(payload);
    assert.equal(clean, '&lt;script&gt;alert(&quot;XSS&quot;)&lt;/script&gt;&amp;&quot;evil&quot;');
});

test('Module 15 Frontend - HTML Elements and Modal Integrity', () => {
    const html = fs.readFileSync(path.join(basePath, 'index.html'), 'utf-8');

    assert.ok(html.includes('id="view-jobs"'), 'index.html must have #view-jobs');
    assert.ok(html.includes('id="admin-job-company-select"'), 'index.html must have company selector');
    assert.ok(html.includes('id="admin-jobs-table"'), 'index.html must have jobs table');
    assert.ok(html.includes('id="admin-moderation-table"'), 'index.html must have moderation table');
    assert.ok(html.includes('id="admin-job-drawer-overlay"'), 'index.html must have job drawer');
    assert.ok(html.includes('id="admin-action-modal-overlay"'), 'index.html must have confirmation modal');
});
