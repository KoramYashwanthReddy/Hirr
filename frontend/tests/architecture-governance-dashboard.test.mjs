import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Architecture Governance & Readiness Center - Frontend Verification', () => {
    const basePath = path.resolve('frontend/app/admin/architecture-governance');

    it('api.js exists and exports ArchitectureGovernanceApi with essential methods', () => {
        const filePath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(filePath), 'api.js must exist');
        const content = fs.readFileSync(filePath, 'utf8');

        assert.match(content, /getSummary/);
        assert.match(content, /listAdrs/);
        assert.match(content, /getAdrById/);
        assert.match(content, /listNfrs/);
        assert.match(content, /listAcceptanceCriteria/);
        assert.match(content, /validateGovernance/);
    });

    it('index.html defines dashboard layout, tabs, metric widgets, and drawer overlay', () => {
        const filePath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(filePath), 'index.html must exist');
        const html = fs.readFileSync(filePath, 'utf8');

        assert.ok(html.includes('id="architecture-governance-root"'));
        assert.ok(html.includes('id="metric-total-adrs"'));
        assert.ok(html.includes('id="metric-total-nfrs"'));
        assert.ok(html.includes('id="metric-passed-modules"'));
        assert.ok(html.includes('id="metric-gov-roadmap"'));
        assert.ok(html.includes('tab-gov-adrs'));
        assert.ok(html.includes('tab-gov-nfrs'));
        assert.ok(html.includes('tab-gov-acceptance'));
        assert.ok(html.includes('tab-gov-phase1'));
        assert.ok(html.includes('tab-gov-validation'));
        assert.ok(html.includes('id="gov-drawer-overlay"'));
    });

    it('script.js implements dashboard logic, XSS sanitation, and tab switching', () => {
        const filePath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(filePath), 'script.js must exist');
        const script = fs.readFileSync(filePath, 'utf8');

        assert.match(script, /function escapeHtml/);
        assert.match(script, /switchTab/);
        assert.match(script, /renderAdrs/);
        assert.match(script, /renderNfrs/);
        assert.match(script, /renderAcceptance/);
        assert.match(script, /renderValidation/);
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const filePath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(filePath), 'style.css must exist');
        const css = fs.readFileSync(filePath, 'utf8');

        assert.ok(css.includes('.governance-container'));
        assert.ok(css.includes('.gov-metric-card'));
        assert.ok(css.includes('.badge-gov-status'));
    });

    it('admin console index.html registers governance view, stylesheet, and nav item', () => {
        const adminIndex = fs.readFileSync('frontend/app/admin/index.html', 'utf8');

        assert.ok(adminIndex.includes('/app/admin/architecture-governance/style.css'));
        assert.ok(adminIndex.includes('id="nav-architecture-governance"'));
        assert.ok(adminIndex.includes('id="view-architecture-governance"'));
        assert.ok(adminIndex.includes("'architecture-governance': function()"));
    });
});

