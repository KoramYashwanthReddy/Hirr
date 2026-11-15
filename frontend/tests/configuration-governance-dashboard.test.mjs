import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Configuration Governance Center - Frontend Verification (Module 7)', () => {
    const basePath = path.resolve('frontend/app/admin/configuration-governance');
    const adminIndexHtml = path.resolve('frontend/app/admin/index.html');
    const adminScriptJs = path.resolve('frontend/app/admin/script.js');

    it('api.js exists and exports ConfigurationGovernanceApi with required endpoints', () => {
        const apiPath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(apiPath), 'api.js must exist');

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('getSummary'), 'Must export getSummary()');
        assert.ok(content.includes('getProperties'), 'Must export getProperties()');
        assert.ok(content.includes('getPropertyById'), 'Must export getPropertyById()');
        assert.ok(content.includes('getEnvironments'), 'Must export getEnvironments()');
        assert.ok(content.includes('compareEnvironments'), 'Must export compareEnvironments()');
        assert.ok(content.includes('getSecrets'), 'Must export getSecrets()');
        assert.ok(content.includes('validateGovernance'), 'Must export validateGovernance()');
    });

    it('index.html defines layout, tabs, KPI widgets, and detail drawer', () => {
        const htmlPath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('cgc-kpi-total-properties'), 'Must have KPI total properties');
        assert.ok(html.includes('cgc-kpi-required-properties'), 'Must have KPI required properties');
        assert.ok(html.includes('cgc-kpi-secret-properties'), 'Must have KPI secret properties');
        assert.ok(html.includes('cgc-kpi-total-environments'), 'Must have KPI total environments');
        assert.ok(html.includes('cgc-tab-inventory'), 'Must have inventory tab');
        assert.ok(html.includes('cgc-tab-environments'), 'Must have environments comparison tab');
        assert.ok(html.includes('cgc-tab-secrets'), 'Must have secrets tab');
        assert.ok(html.includes('cgc-tab-strategy'), 'Must have strategy tab');
        assert.ok(html.includes('cgc-tab-validation'), 'Must have validation tab');
        assert.ok(html.includes('cgc-drawer'), 'Must have slide-in detail drawer');
    });

    it('script.js implements dashboard state machine, XSS sanitation, and tab switching', () => {
        const scriptPath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(scriptPath), 'script.js must exist');

        const content = fs.readFileSync(scriptPath, 'utf8');
        assert.ok(content.includes('escapeHtml'), 'Must provide XSS sanitation');
        assert.ok(content.includes('switchTab'), 'Must implement tab switching');
        assert.ok(content.includes('showPropertyDetail'), 'Must implement drawer inspector');
        assert.ok(content.includes('renderProperties'), 'Must implement property filtering');
        assert.ok(content.includes('renderEnvironments'), 'Must implement environment comparison rendering');
        assert.ok(content.includes('renderSecrets'), 'Must implement secret governance rendering');
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const cssPath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(cssPath), 'style.css must exist');

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.cgc-kpi-grid'), 'Must define KPI grid layout');
        assert.ok(css.includes('.cgc-drawer'), 'Must define slide-in drawer styling');
        assert.ok(css.includes('.cgc-badge-infra'), 'Must define infra badge');
        assert.ok(css.includes('.cgc-badge-secret'), 'Must define secret badge');
    });

    it('admin console index.html and script.js wire the configuration governance view and nav', () => {
        const indexHtml = fs.readFileSync(adminIndexHtml, 'utf8');
        const scriptJs = fs.readFileSync(adminScriptJs, 'utf8');

        assert.ok(indexHtml.includes('/app/admin/configuration-governance/style.css'), 'Stylesheet must be linked');
        assert.ok(indexHtml.includes('id="nav-configuration-governance"'), 'Navigation link must exist');
        assert.ok(indexHtml.includes('id="view-configuration-governance"'), 'View container must exist');
        assert.ok(indexHtml.includes("'configuration-governance'"), 'Route function map must handle view');
        assert.ok(scriptJs.includes('ensureConfigurationGovernanceViewLoaded'), 'script.js must export view loader');
    });
});

