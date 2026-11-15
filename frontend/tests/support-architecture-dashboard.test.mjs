import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Support Architecture Explorer - Frontend Verification', () => {
    const basePath = path.resolve('frontend/app/admin/support-architecture');

    it('api.js exists and exports SupportArchitectureApi with essential methods', () => {
        const filePath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(filePath), 'api.js must exist');
        const content = fs.readFileSync(filePath, 'utf8');

        assert.match(content, /getOverview/);
        assert.match(content, /listBoundedContexts/);
        assert.match(content, /getBoundedContext/);
        assert.match(content, /listCandidateServices/);
        assert.match(content, /listDomainEvents/);
        assert.match(content, /listDataOwnership/);
        assert.match(content, /validateArchitecture/);
    });

    it('index.html defines dashboard layout, tabs, metric widgets, and drawer overlay', () => {
        const filePath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(filePath), 'index.html must exist');
        const html = fs.readFileSync(filePath, 'utf8');

        assert.ok(html.includes('id="support-architecture-root"'));
        assert.ok(html.includes('id="metric-total-contexts"'));
        assert.ok(html.includes('id="metric-total-services"'));
        assert.ok(html.includes('id="metric-total-events"'));
        assert.ok(html.includes('id="metric-total-ownership"'));
        assert.ok(html.includes('tab-arch-contexts'));
        assert.ok(html.includes('tab-arch-services'));
        assert.ok(html.includes('tab-arch-events'));
        assert.ok(html.includes('tab-arch-data'));
        assert.ok(html.includes('tab-arch-validation'));
        assert.ok(html.includes('id="arch-drawer-overlay"'));
    });

    it('script.js implements dashboard logic, XSS sanitation, and tab switching', () => {
        const filePath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(filePath), 'script.js must exist');
        const script = fs.readFileSync(filePath, 'utf8');

        assert.match(script, /function escapeHtml/);
        assert.match(script, /switchTab/);
        assert.match(script, /renderContexts/);
        assert.match(script, /renderServices/);
        assert.match(script, /renderEvents/);
        assert.match(script, /renderDataOwnership/);
        assert.match(script, /renderValidation/);
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const filePath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(filePath), 'style.css must exist');
        const css = fs.readFileSync(filePath, 'utf8');

        assert.ok(css.includes('.support-arch-container'));
        assert.ok(css.includes('.arch-metric-card'));
        assert.ok(css.includes('.badge-arch-status'));
        assert.ok(css.includes('.services-grid'));
    });

    it('admin console index.html registers architecture view, stylesheet, and nav item', () => {
        const adminIndex = fs.readFileSync('frontend/app/admin/index.html', 'utf8');

        assert.ok(adminIndex.includes('/app/admin/support-architecture/style.css'));
        assert.ok(adminIndex.includes('id="nav-support-architecture"'));
        assert.ok(adminIndex.includes('id="view-support-architecture"'));
        assert.ok(adminIndex.includes("'support-architecture': function()"));
    });
});

