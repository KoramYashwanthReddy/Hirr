import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');
const TOPBAR_TSX = path.resolve(__dirname, '../src/features/roles/company-roles/common/components/topbar/TopBarGlobalSearch.tsx');
const TOPBAR_API = path.resolve(__dirname, '../src/features/roles/company-roles/common/api/company-topbar.api.ts');
const ROUTES_TSX = path.resolve(__dirname, '../src/app/routes.tsx');

const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const topbarTsx = fs.readFileSync(TOPBAR_TSX, 'utf-8');
const topbarApi = fs.readFileSync(TOPBAR_API, 'utf-8');
const routesTsx = fs.readFileSync(ROUTES_TSX, 'utf-8');

test('Module 40 - 1. Company Admin, Owner & Interviewer React TopBar Global Search', () => {
    assert.match(topbarTsx, /(e\.ctrlKey|e\.metaKey).*k/i);
    assert.match(topbarTsx, /companyTopbarApi\.searchWorkspace/);
    assert.match(topbarApi, /resolveActiveCompanyId/);
    assert.doesNotMatch(topbarApi, /mockResults/i);
});

test('Module 40 - 2. Multi-Role React Workspace Routes & Security Boundaries', () => {
    assert.match(routesTsx, /CompanyAdminWorkspacePage/);
    assert.match(routesTsx, /OwnerBillingPage/);
    assert.match(routesTsx, /InterviewerWorkspacePage|interviewer/i);
});

test('Module 40 - 3. Safe HTML Escaping and XSS Defense in Search', () => {
    assert.match(jsContent, /function escapeHtml/i);
    assert.match(jsContent, /escapeHtml\(/);
});
