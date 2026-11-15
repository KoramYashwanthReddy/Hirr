import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('Service Build & Dependency Explorer - Frontend Verification (Module 6)', () => {
    const basePath = path.resolve('frontend/app/admin/service-build-explorer');
    const adminIndexHtml = path.resolve('frontend/app/admin/index.html');
    const adminScriptJs = path.resolve('frontend/app/admin/script.js');

    it('api.js exists and exports ServiceBuildApi with required endpoints', () => {
        const apiPath = path.join(basePath, 'api.js');
        assert.ok(fs.existsSync(apiPath), 'api.js must exist');

        const content = fs.readFileSync(apiPath, 'utf8');
        assert.ok(content.includes('getSummary'), 'Must export getSummary()');
        assert.ok(content.includes('getProjects'), 'Must export getProjects()');
        assert.ok(content.includes('getProjectById'), 'Must export getProjectById()');
        assert.ok(content.includes('getDependencies'), 'Must export getDependencies()');
        assert.ok(content.includes('getConventions'), 'Must export getConventions()');
        assert.ok(content.includes('getBoundaryRules'), 'Must export getBoundaryRules()');
        assert.ok(content.includes('validateGovernance'), 'Must export validateGovernance()');
    });

    it('index.html defines layout, tabs, KPI widgets, and detail drawer', () => {
        const htmlPath = path.join(basePath, 'index.html');
        assert.ok(fs.existsSync(htmlPath), 'index.html must exist');

        const html = fs.readFileSync(htmlPath, 'utf8');
        assert.ok(html.includes('sbe-kpi-total-projects'), 'Must have KPI total projects');
        assert.ok(html.includes('sbe-kpi-verified-projects'), 'Must have KPI verified projects');
        assert.ok(html.includes('sbe-kpi-proposed-services'), 'Must have KPI proposed services');
        assert.ok(html.includes('sbe-kpi-platform-services'), 'Must have KPI platform services');
        assert.ok(html.includes('sbe-tab-projects'), 'Must have projects tab');
        assert.ok(html.includes('sbe-tab-dependencies'), 'Must have dependencies tab');
        assert.ok(html.includes('sbe-tab-conventions'), 'Must have conventions tab');
        assert.ok(html.includes('sbe-tab-rules'), 'Must have boundary rules tab');
        assert.ok(html.includes('sbe-tab-validation'), 'Must have validation tab');
        assert.ok(html.includes('sbe-drawer'), 'Must have slide-in detail drawer');
    });

    it('script.js implements dashboard state machine, XSS sanitation, and tab switching', () => {
        const scriptPath = path.join(basePath, 'script.js');
        assert.ok(fs.existsSync(scriptPath), 'script.js must exist');

        const content = fs.readFileSync(scriptPath, 'utf8');
        assert.ok(content.includes('escapeHtml'), 'Must provide XSS sanitation');
        assert.ok(content.includes('switchTab'), 'Must implement tab switching');
        assert.ok(content.includes('showProjectDetail'), 'Must implement drawer inspector');
        assert.ok(content.includes('renderProjects'), 'Must implement project filtering');
        assert.ok(content.includes('renderDependencies'), 'Must implement dependency filtering');
    });

    it('style.css defines responsive grid, badge styles, and drawer presentation', () => {
        const cssPath = path.join(basePath, 'style.css');
        assert.ok(fs.existsSync(cssPath), 'style.css must exist');

        const css = fs.readFileSync(cssPath, 'utf8');
        assert.ok(css.includes('.sbe-kpi-grid'), 'Must define KPI grid layout');
        assert.ok(css.includes('.sbe-drawer'), 'Must define slide-in drawer styling');
        assert.ok(css.includes('.sbe-badge-verified'), 'Must define verified badge');
        assert.ok(css.includes('.sbe-badge-proposed'), 'Must define proposed badge');
    });

    it('admin console index.html and script.js wire the build explorer view and nav', () => {
        const indexHtml = fs.readFileSync(adminIndexHtml, 'utf8');
        const scriptJs = fs.readFileSync(adminScriptJs, 'utf8');

        assert.ok(indexHtml.includes('/app/admin/service-build-explorer/style.css'), 'Stylesheet must be linked');
        assert.ok(indexHtml.includes('id="nav-service-build-explorer"'), 'Navigation link must exist');
        assert.ok(indexHtml.includes('id="view-service-build-explorer"'), 'View container must exist');
        assert.ok(indexHtml.includes("'service-build-explorer'"), 'Route function map must handle view');
        assert.ok(scriptJs.includes('ensureServiceBuildExplorerViewLoaded'), 'script.js must export view loader');
    });
});

