import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('HUSP Module 75 — Frontend Search Workspace & Reusable Search Verification', () => {

    const rootDir = process.cwd();
    const apiJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.api.js');
    const htmlPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.html');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    test('search.api.js should define all 17 Module 75 workspace client methods', () => {
        const content = fs.readFileSync(apiJsPath, 'utf8');

        const expectedMethods = [
            'getWorkspaceOverview',
            'listWorkspaceCollections',
            'createWorkspaceCollection',
            'getWorkspaceCollection',
            'updateWorkspaceCollection',
            'deleteWorkspaceCollection',
            'addResourceToCollection',
            'removeResourceFromCollection',
            'reorderCollectionItems',
            'toggleResourcePreference',
            'listWorkspaceFavorites',
            'listWorkspacePinned',
            'searchWorkspaceResources',
            'getWorkspaceActivity',
            'getWorkspaceUserSettings',
            'updateWorkspaceUserSettings',
            'recordWorkspaceResourceAccess'
        ];

        expectedMethods.forEach(method => {
            assert.ok(content.includes(`${method}(`), `Missing method ${method} in search.api.js`);
        });
    });

    test('search.html should contain Module 75 workspace triggers, tabs, stat cards, and panels', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        const expectedElements = [
            'srch-btn-open-workspace',
            'srch-workspace-modal',
            'srch-workspace-close',
            'srch-ws-tab-overview',
            'srch-ws-tab-collections',
            'srch-ws-tab-library',
            'srch-ws-tab-activity',
            'srch-ws-tab-settings',
            'srch-ws-stat-saved',
            'srch-ws-stat-alerts',
            'srch-ws-stat-templates',
            'srch-ws-stat-reports',
            'srch-ws-stat-collections',
            'srch-ws-stat-pinned',
            'srch-ws-stat-favs',
            'srch-ws-pinned-list',
            'srch-ws-fav-list',
            'srch-ws-collections-grid',
            'srch-ws-create-col-box',
            'srch-ws-collection-detail-panel',
            'srch-ws-resources-list',
            'srch-ws-activity-list',
            'srch-ws-settings-form'
        ];

        expectedElements.forEach(id => {
            assert.ok(content.includes(id), `Missing element ID #${id} in search.html`);
        });
    });

    test('search.css should contain Module 75 workspace styling classes', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedClasses = [
            '.srch-ws-tabs',
            '.srch-ws-tab-btn',
            '.srch-ws-stats-grid',
            '.srch-ws-stat-card',
            '.srch-ws-collections-grid',
            '.srch-ws-collection-card',
            '.srch-ws-item-list',
            '.srch-ws-resource-card',
            '.srch-ws-badge-type',
            '.srch-ws-activity-timeline'
        ];

        expectedClasses.forEach(cls => {
            assert.ok(content.includes(cls), `Missing style class ${cls} in search.css`);
        });
    });

    test('search.js should contain lifecycle hooks and execution wiring for Module 75', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('initSearchWorkspace()'), 'Missing initSearchWorkspace() call in search.js');
        assert.ok(content.includes('loadWorkspaceOverview'), 'Missing loadWorkspaceOverview() in search.js');
        assert.ok(content.includes('loadCollections'), 'Missing loadCollections() in search.js');
        assert.ok(content.includes('loadWorkspaceResources'), 'Missing loadWorkspaceResources() in search.js');
        assert.ok(content.includes('loadWorkspaceActivity'), 'Missing loadWorkspaceActivity() in search.js');
        assert.ok(content.includes('loadWorkspaceSettings'), 'Missing loadWorkspaceSettings() in search.js');
    });
});

