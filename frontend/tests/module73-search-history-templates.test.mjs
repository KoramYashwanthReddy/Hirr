import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = path.resolve(__dirname, '../..');

describe('HUSP Module 73 — Frontend Search History & Templates Verification', () => {

    it('search.api.js should define all 16 Module 73 client methods', async () => {
        const apiPath = path.join(projectRoot, 'frontend/app/user/search/search.api.js');
        const apiContent = fs.readFileSync(apiPath, 'utf8');

        // History methods
        assert.ok(apiContent.includes('getSearchHistory('), 'Missing getSearchHistory method');
        assert.ok(apiContent.includes('recordSearchHistory('), 'Missing recordSearchHistory method');
        assert.ok(apiContent.includes('getSearchHistoryDetails('), 'Missing getSearchHistoryDetails method');
        assert.ok(apiContent.includes('reExecuteSearchHistory('), 'Missing reExecuteSearchHistory method');
        assert.ok(apiContent.includes('deleteSearchHistoryItem('), 'Missing deleteSearchHistoryItem method');
        assert.ok(apiContent.includes('clearSearchHistory('), 'Missing clearSearchHistory method');
        assert.ok(apiContent.includes('pruneSearchHistory('), 'Missing pruneSearchHistory method');

        // Template methods
        assert.ok(apiContent.includes('getSearchTemplates('), 'Missing getSearchTemplates method');
        assert.ok(apiContent.includes('createSearchTemplate('), 'Missing createSearchTemplate method');
        assert.ok(apiContent.includes('getSearchTemplate('), 'Missing getSearchTemplate method');
        assert.ok(apiContent.includes('updateSearchTemplate('), 'Missing updateSearchTemplate method');
        assert.ok(apiContent.includes('duplicateSearchTemplate('), 'Missing duplicateSearchTemplate method');
        assert.ok(apiContent.includes('deleteSearchTemplate('), 'Missing deleteSearchTemplate method');
        assert.ok(apiContent.includes('executeSearchTemplate('), 'Missing executeSearchTemplate method');
        assert.ok(apiContent.includes('createSavedSearchFromTemplate('), 'Missing createSavedSearchFromTemplate method');
        assert.ok(apiContent.includes('validateSearchTemplate('), 'Missing validateSearchTemplate method');
    });

    it('search.html should contain Module 73 action buttons, popovers, and modals', () => {
        const htmlPath = path.join(projectRoot, 'frontend/app/user/search/search.html');
        const html = fs.readFileSync(htmlPath, 'utf8');

        // Toolbar buttons
        assert.ok(html.includes('id="srch-btn-open-history"'), 'Missing #srch-btn-open-history');
        assert.ok(html.includes('id="srch-btn-open-templates"'), 'Missing #srch-btn-open-templates');

        // Popovers
        assert.ok(html.includes('id="srch-quick-pill-popover"'), 'Missing #srch-quick-pill-popover');

        // History Modal
        assert.ok(html.includes('id="srch-history-modal"'), 'Missing #srch-history-modal');
        assert.ok(html.includes('id="srch-history-search-input"'), 'Missing #srch-history-search-input');
        assert.ok(html.includes('id="srch-history-domain-select"'), 'Missing #srch-history-domain-select');
        assert.ok(html.includes('id="srch-history-status-select"'), 'Missing #srch-history-status-select');
        assert.ok(html.includes('id="srch-history-list"'), 'Missing #srch-history-list');
        assert.ok(html.includes('id="srch-history-btn-clear"'), 'Missing #srch-history-btn-clear');

        // Templates Modal
        assert.ok(html.includes('id="srch-templates-modal"'), 'Missing #srch-templates-modal');
        assert.ok(html.includes('id="srch-templates-btn-create"'), 'Missing #srch-templates-btn-create');
        assert.ok(html.includes('id="srch-templates-list"'), 'Missing #srch-templates-list');
        assert.ok(html.includes('id="srch-templates-category-select"'), 'Missing #srch-templates-category-select');

        // Template Editor Modal
        assert.ok(html.includes('id="srch-template-editor-modal"'), 'Missing #srch-template-editor-modal');
        assert.ok(html.includes('id="srch-tpl-name"'), 'Missing #srch-tpl-name');
        assert.ok(html.includes('id="srch-tpl-category"'), 'Missing #srch-tpl-category');
        assert.ok(html.includes('id="srch-tpl-domain"'), 'Missing #srch-tpl-domain');
        assert.ok(html.includes('id="srch-tpl-btn-save"'), 'Missing #srch-tpl-btn-save');
    });

    it('search.css should contain Module 73 styling classes', () => {
        const cssPath = path.join(projectRoot, 'frontend/app/user/search/search.css');
        const css = fs.readFileSync(cssPath, 'utf8');

        assert.ok(css.includes('.srch-popover-menu'), 'Missing .srch-popover-menu');
        assert.ok(css.includes('.srch-history-card'), 'Missing .srch-history-card');
        assert.ok(css.includes('.srch-history-domain-badge'), 'Missing .srch-history-domain-badge');
        assert.ok(css.includes('.srch-templates-grid'), 'Missing .srch-templates-grid');
        assert.ok(css.includes('.srch-template-card'), 'Missing .srch-template-card');
        assert.ok(css.includes('.srch-template-category'), 'Missing .srch-template-category');
        assert.ok(css.includes('.srch-tag-pill'), 'Missing .srch-tag-pill');
    });

    it('search.js should contain lifecycle hooks and execution wiring for Module 73', () => {
        const jsPath = path.join(projectRoot, 'frontend/app/user/search/search.js');
        const js = fs.readFileSync(jsPath, 'utf8');

        assert.ok(js.includes('initQuickFilterPills()'), 'Missing initQuickFilterPills');
        assert.ok(js.includes('initSearchHistoryAndTemplates()'), 'Missing initSearchHistoryAndTemplates');
        assert.ok(js.includes('recordSearchHistory('), 'Missing recordSearchHistory call in search.js');
        assert.ok(js.includes('reExecuteSearchHistory('), 'Missing reExecuteSearchHistory wiring in search.js');
        assert.ok(js.includes('createSavedSearchFromTemplate('), 'Missing createSavedSearchFromTemplate bridge wiring');
    });
});

