import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('HUSP Module 74 — Frontend Search Export & Report Management Verification', () => {

    const rootDir = process.cwd();
    const apiJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.api.js');
    const htmlPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.html');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    test('search.api.js should define all 11 Module 74 client methods', () => {
        const content = fs.readFileSync(apiJsPath, 'utf8');

        const expectedMethods = [
            'getExportFields',
            'previewExport',
            'submitExportJob',
            'getExportJob',
            'listExportJobs',
            'cancelExportJob',
            'listReports',
            'getReportDetails',
            'downloadReport',
            'deleteReport',
            'listExportAuditRecords'
        ];

        expectedMethods.forEach(method => {
            assert.ok(content.includes(`${method}(`), `Missing method ${method} in search.api.js`);
        });
    });

    test('search.html should contain Module 74 action buttons, modals, and progress toasts', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        const expectedElements = [
            'srch-btn-open-export',
            'srch-btn-open-reports',
            'srch-export-modal',
            'srch-export-name',
            'srch-export-scope',
            'srch-fmt-card-csv',
            'srch-fmt-card-xlsx',
            'srch-fmt-card-pdf',
            'srch-export-columns-box',
            'srch-export-preview-table',
            'srch-btn-submit-export',
            'srch-export-progress-box',
            'srch-export-progress-bar',
            'srch-reports-modal',
            'srch-reports-list'
        ];

        expectedElements.forEach(id => {
            assert.ok(content.includes(id), `Missing element ID #${id} in search.html`);
        });
    });

    test('search.css should contain Module 74 styling classes', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedClasses = [
            '.srch-format-selector',
            '.srch-format-card',
            '.srch-fmt-icon',
            '.srch-export-cols-grid',
            '.srch-col-check-item',
            '.srch-badge-restricted',
            '.srch-progress-toast',
            '.srch-progress-bar',
            '.srch-reports-list',
            '.srch-report-card'
        ];

        expectedClasses.forEach(cls => {
            assert.ok(content.includes(cls), `Missing style class ${cls} in search.css`);
        });
    });

    test('search.js should contain lifecycle hooks and execution wiring for Module 74', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('initSearchExportAndReports()'), 'Missing initSearchExportAndReports() call in search.js');
        assert.ok(content.includes('loadFieldDefinitions'), 'Missing loadFieldDefinitions() in search.js');
        assert.ok(content.includes('showExportProgress'), 'Missing showExportProgress() in search.js');
        assert.ok(content.includes('loadReports'), 'Missing loadReports() in search.js');
        assert.ok(content.includes('downloadReport'), 'Missing downloadReport() call in search.js');
    });
});

