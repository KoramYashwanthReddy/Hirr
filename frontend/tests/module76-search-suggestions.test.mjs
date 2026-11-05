import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('HUSP Module 76 — Intelligent Search Suggestions and Query Assistance Verification', () => {

    const rootDir = process.cwd();
    const apiJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.api.js');
    const htmlPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.html');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    test('search.api.js should define all 9 Module 76 suggestion & assistance client methods', () => {
        const content = fs.readFileSync(apiJsPath, 'utf8');

        const expectedMethods = [
            'getSuggestions',
            'getSkillSuggestions',
            'getTitleSuggestions',
            'getLocationSuggestions',
            'getFilterSuggestions',
            'getRecentSearchSuggestions',
            'getBooleanAssistance',
            'getNlpAssistance',
            'getContextualSuggestions'
        ];

        expectedMethods.forEach(method => {
            assert.ok(content.includes(`${method}(`), `Missing method ${method} in search.api.js`);
        });
    });

    test('search.css should contain Module 76 intelligent suggestion, correction, NLP, and boolean styling', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedSelectors = [
            '.srch-suggestion-correction-banner',
            '.srch-correction-link',
            '.srch-suggestion-nlp-card',
            '.srch-nlp-apply-btn',
            '.srch-nlp-chips',
            '.srch-nlp-chip',
            '.srch-suggestion-bool-bar',
            '.srch-bool-pill',
            '.srch-bool-syntax-warning',
            '.srch-cat-badge',
            '.cat-skill',
            '.cat-job_title',
            '.cat-location',
            '.cat-filter_suggestion',
            '.cat-boolean_operator'
        ];

        expectedSelectors.forEach(selector => {
            assert.ok(content.includes(selector), `Missing CSS selector ${selector} in search.css`);
        });
    });

    test('search.js should integrate intelligent suggestions, correction banner, NLP preview, and Boolean pills', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('searchApi.getSuggestions('), 'search.js must call searchApi.getSuggestions');
        assert.ok(content.includes('function renderIntelligentSuggestions('), 'search.js must define renderIntelligentSuggestions');
        assert.ok(content.includes('function insertAtCursor('), 'search.js must define insertAtCursor');
        assert.ok(content.includes('srch-suggestion-correction-banner'), 'search.js must handle correction banner rendering');
        assert.ok(content.includes('srch-suggestion-nlp-card'), 'search.js must handle NLP card preview rendering');
        assert.ok(content.includes('srch-suggestion-bool-bar'), 'search.js must handle boolean operator bar rendering');
        assert.ok(content.includes('srch-cat-badge'), 'search.js must render category badges for suggestions');
    });

    test('search.html should maintain accessible combobox and listbox attributes', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(content.includes('id="srch-query-input"'), 'search.html must have srch-query-input');
        assert.ok(content.includes('role="combobox"'), 'search.html must define role="combobox" on search input');
        assert.ok(content.includes('aria-autocomplete="list"'), 'search.html must define aria-autocomplete="list"');
        assert.ok(content.includes('id="srch-autocomplete-dropdown"'), 'search.html must have srch-autocomplete-dropdown container');
        assert.ok(content.includes('role="listbox"'), 'search.html dropdown must have role="listbox"');
    });
});

