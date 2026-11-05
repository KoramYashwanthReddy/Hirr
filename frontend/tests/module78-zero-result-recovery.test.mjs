import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('HUSP Module 78 — Zero-Result Recovery and Alternative Query Recommendations Verification', () => {

    const rootDir = process.cwd();
    const apiJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.api.js');
    const htmlPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.html');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    test('search.api.js should define all 4 Module 78 zero-result recovery client methods', () => {
        const content = fs.readFileSync(apiJsPath, 'utf8');

        const expectedMethods = [
            'analyzeUnsuccessfulSearch',
            'previewAlternativeQuery',
            'recordRecoveryAction',
            'getZeroResultRecoveryConfig'
        ];

        expectedMethods.forEach(method => {
            assert.ok(content.includes(`${method}(`), `Missing method ${method} in search.api.js`);
        });
    });

    test('search.css should contain Module 78 recovery banners, cards, badges, revert bar, and diff styles', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedSelectors = [
            '.srch-recovery-banner',
            '.banner-zero',
            '.banner-low',
            '.banner-filtered',
            '.srch-recovery-header',
            '.srch-recovery-title',
            '.srch-class-badge',
            '.badge-zero',
            '.badge-low',
            '.badge-filtered',
            '.badge-invalid',
            '.srch-recovery-desc',
            '.srch-recovery-cards-grid',
            '.srch-recovery-card',
            '.srch-rec-category-pill',
            '.srch-rec-condition-row',
            '.srch-revert-bar',
            '.srch-diff-modal-body',
            '.srch-diff-row',
            '.diff-modified'
        ];

        expectedSelectors.forEach(selector => {
            assert.ok(content.includes(selector), `Missing CSS selector ${selector} in search.css`);
        });
    });

    test('search.html should contain recovery containers and alternative preview modal', () => {
        const content = fs.readFileSync(htmlPath, 'utf8');

        assert.ok(content.includes('id="srch-empty-recovery-container"'), 'search.html must have srch-empty-recovery-container');
        assert.ok(content.includes('id="srch-zero-result-recovery-container"'), 'search.html must have srch-zero-result-recovery-container');
        assert.ok(content.includes('id="srch-revert-original-query-bar"'), 'search.html must have srch-revert-original-query-bar');
        assert.ok(content.includes('id="srch-recovery-preview-modal"'), 'search.html must have srch-recovery-preview-modal');
        assert.ok(content.includes('id="srch-recovery-diff-container"'), 'search.html must have srch-recovery-diff-container');
    });

    test('search.js should integrate recovery analysis, recommendations rendering, revert bar, and preview workflow', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('function triggerZeroResultRecovery('), 'search.js must define triggerZeroResultRecovery');
        assert.ok(content.includes('function renderZeroResultRecovery('), 'search.js must define renderZeroResultRecovery');
        assert.ok(content.includes('function hideZeroResultRecovery('), 'search.js must define hideZeroResultRecovery');
        assert.ok(content.includes('function applyRecoveryRecommendation('), 'search.js must define applyRecoveryRecommendation');
        assert.ok(content.includes('function renderRevertBar('), 'search.js must define renderRevertBar');
        assert.ok(content.includes('function openRecoveryPreviewModal('), 'search.js must define openRecoveryPreviewModal');
        assert.ok(content.includes('triggerZeroResultRecovery(0)'), 'search.js must trigger recovery on zero results');
        assert.ok(content.includes('initRecoveryPreviewModal()'), 'search.js must initialize recovery preview modal');
    });

    test('Deterministic classification and recovery diff simulation', () => {
        function classify(totalResults, isError, filters) {
            if (isError) return 'SEARCH_ERROR';
            if (totalResults === 0) {
                if (filters && Object.keys(filters).length >= 2) return 'FILTERED_OUT';
                return 'ZERO_RESULTS';
            }
            if (totalResults < 3) return 'LOW_RESULTS';
            return 'NO_RECOVERY_REQUIRED';
        }

        assert.strictEqual(classify(0, false, {}), 'ZERO_RESULTS');
        assert.strictEqual(classify(0, false, { location: 'Hyderabad', exp: 5 }), 'FILTERED_OUT');
        assert.strictEqual(classify(2, false, {}), 'LOW_RESULTS');
        assert.strictEqual(classify(10, false, {}), 'NO_RECOVERY_REQUIRED');
        assert.strictEqual(classify(0, true, {}), 'SEARCH_ERROR');

        // Diff calculation
        function calculateDiffs(origQ, propQ) {
            const diffs = [];
            if (origQ !== propQ) {
                diffs.push({ key: 'query_text', type: 'MODIFIED', orig: origQ, prop: propQ });
            } else {
                diffs.push({ key: 'query_text', type: 'UNCHANGED', orig: origQ, prop: propQ });
            }
            return diffs;
        }

        const diffs = calculateDiffs('Java AND Python', 'Java OR Python');
        assert.strictEqual(diffs.length, 1);
        assert.strictEqual(diffs[0].type, 'MODIFIED');
    });
});

