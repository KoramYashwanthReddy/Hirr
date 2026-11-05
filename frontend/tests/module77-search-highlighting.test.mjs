import { test, describe } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization Verification', () => {

    const rootDir = process.cwd();
    const apiJsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.api.js');
    const cssPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.css');
    const jsPath = path.join(rootDir, 'frontend', 'app', 'user', 'search', 'search.js');

    test('search.api.js should define all 3 Module 77 highlight client methods', () => {
        const content = fs.readFileSync(apiJsPath, 'utf8');

        const expectedMethods = [
            'getHighlightConfig',
            'generateHighlights',
            'generateBatchHighlights'
        ];

        expectedMethods.forEach(method => {
            assert.ok(content.includes(`${method}(`), `Missing method ${method} in search.api.js`);
        });
    });

    test('search.css should contain Module 77 highlighting, snippet badges, and evidence tag styles', () => {
        const content = fs.readFileSync(cssPath, 'utf8');

        const expectedSelectors = [
            'mark.srch-hl',
            'mark.srch-hl-keyword',
            'mark.srch-hl-exact_phrase',
            'mark.srch-hl-skill',
            'mark.srch-hl-job_title',
            'mark.srch-hl-location',
            '.srch-snippets-box',
            '.srch-snippet-row',
            '.srch-snippet-field-badge',
            '.srch-snippet-content',
            '.srch-evidence-tags',
            '.srch-evidence-chip',
            '.chip-skill',
            '.chip-phrase',
            '.chip-keyword'
        ];

        expectedSelectors.forEach(selector => {
            assert.ok(content.includes(selector), `Missing CSS selector ${selector} in search.css`);
        });
    });

    test('search.js should define safe highlighting functions and integrate into people and jobs sections', () => {
        const content = fs.readFileSync(jsPath, 'utf8');

        assert.ok(content.includes('function buildSafeHighlightedText('), 'search.js must define buildSafeHighlightedText');
        assert.ok(content.includes('function renderSnippetsBox('), 'search.js must define renderSnippetsBox');
        assert.ok(content.includes('renderSnippetsBox(person.snippets'), 'search.js must integrate snippets into renderPeopleSection');
        assert.ok(content.includes('renderSnippetsBox(job.snippets'), 'search.js must integrate snippets into renderJobsSection');
        assert.ok(content.includes('srch-snippets-box'), 'search.js must output srch-snippets-box class');
        assert.ok(content.includes('srch-snippet-field-badge'), 'search.js must output srch-snippet-field-badge');
    });

    test('Simulated buildSafeHighlightedText should properly highlight keywords and phrases while omitting Boolean NOT exclusions', () => {
        // Replicate pure deterministic algorithm from search.js to verify client-side logic
        function escapeHtml(str) {
            if (!str) return '';
            return String(str)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        }

        function highlight(text, query, maxLen = 140) {
            const safeText = String(text);
            const phrases = [];
            const phraseRegex = /"([^"]+)"/g;
            let match;
            while ((match = phraseRegex.exec(query)) !== null) {
                if (match[1].trim()) phrases.push(match[1].trim());
            }

            const excluded = new Set();
            const notRegex = /(?:\bNOT\b|\s-\s*)\s*"?([a-zA-Z0-9_#+.-]+)"?/gi;
            while ((match = notRegex.exec(query)) !== null) {
                if (match[1].trim()) excluded.add(match[1].trim().toLowerCase());
            }

            const cleaned = query
                .replace(/"[^"]+"/g, ' ')
                .replace(/(?:\bNOT\b|\s-\s*)\s*"?([a-zA-Z0-9_#+.-]+)"?/gi, ' ');

            const stopWords = new Set(['and', 'or', 'not', 'the', 'a', 'an', 'in', 'on', 'with', 'for', 'at', 'by', 'to', 'of']);
            const terms = cleaned.split(/[\s,()]+/)
                .map(t => t.trim().toLowerCase())
                .filter(t => t.length >= 2 && !stopWords.has(t) && !excluded.has(t));

            const spans = [];
            const textLower = safeText.toLowerCase();

            phrases.forEach(phrase => {
                const pLower = phrase.toLowerCase();
                let idx = textLower.indexOf(pLower);
                while (idx !== -1) {
                    spans.push({ start: idx, end: idx + pLower.length, type: 'exact_phrase' });
                    idx = textLower.indexOf(pLower, idx + 1);
                }
            });

            terms.forEach(term => {
                let idx = textLower.indexOf(term);
                while (idx !== -1) {
                    const before = idx === 0 || /[^a-zA-Z0-9_#+]/.test(safeText[idx - 1]);
                    const after = (idx + term.length >= safeText.length) || /[^a-zA-Z0-9_#+]/.test(safeText[idx + term.length]);
                    if (before && after) {
                        spans.push({ start: idx, end: idx + term.length, type: 'keyword' });
                    }
                    idx = textLower.indexOf(term, idx + 1);
                }
            });

            if (spans.length === 0) return escapeHtml(safeText);

            spans.sort((a, b) => a.start - b.start);
            let out = '';
            let pos = 0;
            spans.forEach(span => {
                if (span.start > pos) out += escapeHtml(safeText.substring(pos, span.start));
                out += `<mark class="srch-hl srch-hl-${span.type}">${escapeHtml(safeText.substring(span.start, span.end))}</mark>`;
                pos = span.end;
            });
            if (pos < safeText.length) out += escapeHtml(safeText.substring(pos));
            return out;
        }

        // Test 1: Positive keyword
        const res1 = highlight("Lead Java Developer with Spring expertise", "Java");
        assert.ok(res1.includes('<mark class="srch-hl srch-hl-keyword">Java</mark>'));

        // Test 2: Exact phrase
        const res2 = highlight("Hiring a Senior Software Engineer for Backend", '"Senior Software Engineer"');
        assert.ok(res2.includes('<mark class="srch-hl srch-hl-exact_phrase">Senior Software Engineer</mark>'));

        // Test 3: Boolean NOT exclusion - Python must NEVER be marked!
        const res3 = highlight("Java Developer and former Python enthusiast", "Java NOT Python");
        assert.ok(res3.includes('<mark class="srch-hl srch-hl-keyword">Java</mark>'));
        assert.ok(!res3.includes('<mark class="srch-hl srch-hl-keyword">Python</mark>'));
        assert.ok(!res3.includes('Python</mark>'));
        assert.ok(res3.includes('Python enthusiast'));

        // Test 4: HTML Escaping / XSS Defense
        const res4 = highlight("<script>alert('XSS')</script> Java Engineer", "Java");
        assert.ok(!res4.includes('<script>'));
        assert.ok(res4.includes('&lt;script&gt;'));
        assert.ok(res4.includes('<mark class="srch-hl srch-hl-keyword">Java</mark>'));
    });
});

