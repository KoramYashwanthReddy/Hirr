import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Service Responsibility & Dependency Explorer - Frontend Verification', () => {
    const basePath = path.resolve('frontend/app/admin/service-matrix');

    it('api.js exists and exports ServiceMatrixApi with essential methods', () => {
        const filePath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(filePath), 'api.js must exist');
        const content = fs.readFileSync(filePath, 'utf8');

        assert.match(content, /getMasterInventory/);
        assert.match(content, /listServices/);
        assert.match(content, /getServiceById/);
        assert.match(content, /listDependencies/);
        assert.match(content, /listContracts/);
        assert.match(content, /validateMatrix/);
    });

    it('index.html defines dashboard layout, tabs, metric widgets, and drawer overlay', () => {
        const filePath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(filePath), 'index.html must exist');
        const html = fs.readFileSync(filePath, 'utf8');

        assert.ok(html.includes('id="service-matrix-root"'));
        assert.ok(html.includes('id="metric-matrix-services"'));
        assert.ok(html.includes('id="metric-matrix-existing"'));
        assert.ok(html.includes('id="metric-matrix-proposed"'));
        assert.ok(html.includes('id="metric-matrix-dependencies"'));
        assert.ok(html.includes('id="metric-matrix-contracts"'));
        assert.ok(html.includes('tab-mat-inventory'));
        assert.ok(html.includes('tab-mat-responsibilities'));
        assert.ok(html.includes('tab-mat-dependencies'));
        assert.ok(html.includes('tab-mat-contracts'));
        assert.ok(html.includes('tab-mat-validation'));
        assert.ok(html.includes('id="matrix-drawer-overlay"'));
    });

    it('script.js implements dashboard logic, XSS sanitation, and tab switching', () => {
        const filePath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(filePath), 'script.js must exist');
        const script = fs.readFileSync(filePath, 'utf8');

        assert.match(script, /function escapeHtml/);
        assert.match(script, /switchTab/);
        assert.match(script, /renderServices/);
        assert.match(script, /renderResponsibilities/);
        assert.match(script, /renderDependencies/);
        assert.match(script, /renderContracts/);
        assert.match(script, /renderValidation/);
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const filePath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(filePath), 'style.css must exist');
        const css = fs.readFileSync(filePath, 'utf8');

        assert.ok(css.includes('.service-matrix-container'));
        assert.ok(css.includes('.matrix-metric-card'));
        assert.ok(css.includes('.badge-matrix-status'));
    });

    it('admin console index.html registers service matrix view, stylesheet, and nav item', () => {
        const adminIndex = fs.readFileSync('frontend/app/admin/index.html', 'utf8');

        assert.ok(adminIndex.includes('/app/admin/service-matrix/style.css'));
        assert.ok(adminIndex.includes('id="nav-service-matrix"'));
        assert.ok(adminIndex.includes('id="view-service-matrix"'));
        assert.ok(adminIndex.includes("'service-matrix': function()"));
    });
});

