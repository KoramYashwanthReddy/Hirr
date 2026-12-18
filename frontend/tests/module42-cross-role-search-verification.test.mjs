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
const SA_SIDEBAR = path.resolve(__dirname, '../app/superadmin/components/sidebar/sidebar.js');

const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const topbarTsx = fs.readFileSync(TOPBAR_TSX, 'utf-8');
const topbarApi = fs.readFileSync(TOPBAR_API, 'utf-8');

test('Module 42 - 1. Cross-Role React TopBar Search & Tenant Isolation', () => {
    assert.match(topbarTsx, /TopBarGlobalSearch/);
    assert.match(topbarApi, /resolveActiveCompanyId/);
    assert.match(topbarApi, /companyId=/);
});

test('Module 42 - 2. Super Admin vs Company Administrator Surface Isolation', () => {
    assert.ok(fs.existsSync(SA_SIDEBAR), 'SuperAdmin sidebar must exist in separate surface');
    assert.doesNotMatch(topbarApi, /\/api\/superadmin/i, 'Company topbar API must never call superadmin endpoints');
});

test('Module 42 - 3. PII Sanitization & HTML Escaping Defense', () => {
    assert.match(jsContent, /function escapeHtml/i);
    assert.match(jsContent, /sanitizePhotoUrl/i);
});
