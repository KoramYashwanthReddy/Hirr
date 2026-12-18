import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const CSS_PATH = path.resolve(__dirname, '../app/user/search/search.css');
const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');
const TOPBAR_TSX = path.resolve(__dirname, '../src/features/roles/company-roles/common/components/topbar/TopBarGlobalSearch.tsx');
const TOPBAR_API = path.resolve(__dirname, '../src/features/roles/company-roles/common/api/company-topbar.api.ts');

const cssContent = fs.readFileSync(CSS_PATH, 'utf-8');
const jsContent = fs.readFileSync(JS_PATH, 'utf-8');
const topbarTsx = fs.readFileSync(TOPBAR_TSX, 'utf-8');
const topbarApi = fs.readFileSync(TOPBAR_API, 'utf-8');

test('Module 39 - 1. Recruiter & Hiring Manager React TopBar Global Search & Live API', () => {
    assert.match(topbarTsx, /(e\.ctrlKey|e\.metaKey).*k/i, 'TopBarGlobalSearch must support Ctrl+K / Cmd+K shortcut');
    assert.match(topbarTsx, /companyTopbarApi\.searchWorkspace/, 'TopBarGlobalSearch must call companyTopbarApi.searchWorkspace');
    assert.match(topbarApi, /\/api\/company\//i, 'companyTopbarApi must call company jobs/team endpoints');
    assert.match(topbarApi, /\/api\/applications\/search/i, 'companyTopbarApi must call applications search');
    assert.doesNotMatch(topbarApi, /mockResults/i, 'companyTopbarApi must not use mockResults');
});

test('Module 39 - 2. Search JS Candidate Card, Shortlist & Escaping', () => {
    assert.match(jsContent, /srch-shortlist-btn/i);
    assert.match(jsContent, /srch-score-pill/i);
    assert.match(jsContent, /function escapeHtml/i);
});

test('Module 39 - 3. Recruiter Search CSS Styling Rules', () => {
    assert.match(cssContent, /\.srch-shortlist-btn/i);
    assert.match(cssContent, /\.srch-score-pill/i);
    assert.match(cssContent, /\.srch-doc-candidate-link/i);
});
