import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Support Requirements & Workflow Dashboard - Frontend Verification', () => {
    const basePath = path.resolve('frontend/app/admin/support-requirements');

    it('api.js exists and exports SupportRequirementsApi with essential methods', () => {
        const filePath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(filePath), 'api.js must exist');
        const content = fs.readFileSync(filePath, 'utf8');

        assert.match(content, /getSummary/);
        assert.match(content, /searchRequirements/);
        assert.match(content, /getRequirementById/);
        assert.match(content, /getWorkflows/);
        assert.match(content, /getRolePermissions/);
        assert.match(content, /getTraceability/);
        assert.match(content, /getDecisions/);
        assert.match(content, /updateStatus/);
    });

    it('index.html exists and defines dashboard layout, tabs, and metric widgets', () => {
        const filePath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(filePath), 'index.html must exist');
        const html = fs.readFileSync(filePath, 'utf8');

        assert.ok(html.includes('id="support-requirements-root"'));
        assert.ok(html.includes('id="metric-total-reqs"'));
        assert.ok(html.includes('id="metric-total-workflows"'));
        assert.ok(html.includes('id="metric-total-perms"'));
        assert.ok(html.includes('id="metric-total-modules"'));
        assert.ok(html.includes('tab-requirements'));
        assert.ok(html.includes('tab-workflows'));
        assert.ok(html.includes('tab-permissions'));
        assert.ok(html.includes('tab-traceability'));
        assert.ok(html.includes('tab-decisions'));
    });

    it('script.js implements dashboard logic, XSS sanitation, and tab switching', () => {
        const filePath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(filePath), 'script.js must exist');
        const script = fs.readFileSync(filePath, 'utf8');

        assert.match(script, /function escapeHtml/);
        assert.match(script, /switchTab/);
        assert.match(script, /renderRequirements/);
        assert.match(script, /renderWorkflows/);
        assert.match(script, /renderPermissions/);
        assert.match(script, /renderTraceability/);
        assert.match(script, /renderDecisions/);
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const filePath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(filePath), 'style.css must exist');
        const css = fs.readFileSync(filePath, 'utf8');

        assert.ok(css.includes('.support-req-container'));
        assert.ok(css.includes('.badge-req-category'));
        assert.ok(css.includes('.badge-req-priority'));
        assert.ok(css.includes('.support-req-drawer'));
    });

    it('admin console index.html registers requirements view and stylesheet', () => {
        const adminIndex = fs.readFileSync('frontend/app/admin/index.html', 'utf8');

        assert.ok(adminIndex.includes('/app/admin/support-requirements/style.css'));
        assert.ok(adminIndex.includes('id="nav-support-requirements"'));
        assert.ok(adminIndex.includes('id="view-support-requirements"'));
        assert.ok(adminIndex.includes("'support-requirements': function()"));
    });
});

