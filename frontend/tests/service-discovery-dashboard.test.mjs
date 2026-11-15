import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Service Discovery & Communication Center - Frontend Verification (Module 8)', () => {
    const basePath = path.resolve('frontend/app/admin/service-discovery');
    const adminIndexHtml = path.resolve('frontend/app/admin/index.html');
    const adminScriptJs = path.resolve('frontend/app/admin/script.js');

    it('api.js exists and exports ServiceDiscoveryApi with required endpoints', () => {
        const apiPath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(apiPath), 'api.js must exist');

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('getSummary'), 'Must export getSummary()');
        assert.ok(content.includes('getServices'), 'Must export getServices()');
        assert.ok(content.includes('getServiceById'), 'Must export getServiceById()');
        assert.ok(content.includes('getRelationships'), 'Must export getRelationships()');
        assert.ok(content.includes('resolveEndpoint'), 'Must export resolveEndpoint()');
        assert.ok(content.includes('getDiagnostics'), 'Must export getDiagnostics()');
        assert.ok(content.includes('validateGovernance'), 'Must export validateGovernance()');
    });

    it('index.html defines layout, tabs, KPI widgets, and detail drawer', () => {
        const htmlPath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('sdc-kpi-total-services'), 'Must have KPI total services');
        assert.ok(html.includes('sdc-kpi-inprocess-services'), 'Must have KPI in-process services');
        assert.ok(html.includes('sdc-kpi-direct-services'), 'Must have KPI direct services');
        assert.ok(html.includes('sdc-kpi-total-relationships'), 'Must have KPI total relationships');
        assert.ok(html.includes('sdc-tab-services'), 'Must have services tab');
        assert.ok(html.includes('sdc-tab-relationships'), 'Must have relationships tab');
        assert.ok(html.includes('sdc-tab-endpoints'), 'Must have endpoints tab');
        assert.ok(html.includes('sdc-tab-diagnostics'), 'Must have diagnostics tab');
        assert.ok(html.includes('sdc-tab-validation'), 'Must have validation tab');
        assert.ok(html.includes('sdc-drawer'), 'Must have slide-in detail drawer');
    });

    it('script.js implements dashboard state machine, XSS sanitation, and tab switching', () => {
        const scriptPath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(scriptPath), 'script.js must exist');

        const content = fs.readFileSync(scriptPath, 'utf8');
        assert.ok(content.includes('escapeHtml'), 'Must provide XSS sanitation');
        assert.ok(content.includes('switchTab'), 'Must implement tab switching');
        assert.ok(content.includes('showServiceDetail'), 'Must implement drawer inspector');
        assert.ok(content.includes('renderServices'), 'Must implement service filtering');
        assert.ok(content.includes('renderRelationships'), 'Must implement relationship rendering');
        assert.ok(content.includes('renderDiagnostics'), 'Must implement diagnostics rendering');
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const cssPath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(cssPath), 'style.css must exist');

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.sdc-kpi-grid'), 'Must define KPI grid layout');
        assert.ok(css.includes('.sdc-drawer'), 'Must define slide-in drawer styling');
        assert.ok(css.includes('.sdc-badge-inprocess'), 'Must define in-process badge');
        assert.ok(css.includes('.sdc-badge-direct'), 'Must define direct badge');
    });

    it('admin console index.html and script.js wire the service discovery view and nav', () => {
        const indexHtml = fs.readFileSync(adminIndexHtml, 'utf8');
        const scriptJs = fs.readFileSync(adminScriptJs, 'utf8');

        assert.ok(indexHtml.includes('/app/admin/service-discovery/style.css'), 'Stylesheet must be linked');
        assert.ok(indexHtml.includes('id="nav-service-discovery"'), 'Navigation link must exist');
        assert.ok(indexHtml.includes('id="view-service-discovery"'), 'View container must exist');
        assert.ok(indexHtml.includes("'service-discovery'"), 'Route function map must handle view');
        assert.ok(scriptJs.includes('ensureServiceDiscoveryViewLoaded'), 'script.js must export view loader');
    });
});

