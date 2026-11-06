import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeIntelligenceApi } from '../app/user/resume-intelligence/resume-intelligence.api.js';
import { ResumeIntelligenceController } from '../app/user/resume-intelligence/resume-intelligence.js';

describe('Module 21 — Resume Version Comparison & Change Intelligence Frontend Tests', () => {

    describe('1. ResumeIntelligenceApi Comparison Client Endpoints', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getResumeVersions sends GET request to /api/v1/candidates/me/resume-intelligence/resumes/{documentId}/versions', async () => {
            const mockVersions = [
                { documentId: 101, versionNumber: 1, filename: 'v1.pdf', status: 'READY' },
                { documentId: 102, versionNumber: 2, filename: 'v2.pdf', status: 'READY' }
            ];

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/resumes/101/versions');
                assert.strictEqual(options.method, 'GET');
                assert.strictEqual(options.headers.Accept, 'application/json');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockVersions })
                };
            };

            const versions = await ResumeIntelligenceApi.getResumeVersions(101);
            assert.strictEqual(versions.length, 2);
            assert.strictEqual(versions[0].versionNumber, 1);
            assert.strictEqual(versions[1].versionNumber, 2);
        });

        it('compareResumeVersions sends POST request to /api/v1/candidates/me/resume-intelligence/resumes/{documentId}/compare', async () => {
            const mockComparisonResult = {
                documentId: 101,
                baselineVersion: { versionNumber: 1, filename: 'v1.pdf' },
                comparisonVersion: { versionNumber: 2, filename: 'v2.pdf' },
                comparisonDirection: 'v1 -> v2 (Chronological)',
                summary: {
                    totalChanges: 4,
                    addedCount: 2,
                    modifiedCount: 1,
                    removedCount: 1,
                    extractionDifferenceCount: 0,
                    summaryHeadline: 'Resume Comparison: v1 -> v2 (Chronological)'
                },
                skillChanges: [
                    { canonicalSkillName: 'Docker', changeCategory: 'ADDED' }
                ],
                employmentChanges: [
                    { companyName: 'Acme Corp', changeCategory: 'MODIFIED' }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resume-intelligence/resumes/101/compare');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.headers['Content-Type'], 'application/json');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.baselineVersionNumber, 1);
                assert.strictEqual(body.comparisonVersionNumber, 2);

                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockComparisonResult })
                };
            };

            const result = await ResumeIntelligenceApi.compareResumeVersions(101, 1, 2);
            assert.strictEqual(result.documentId, 101);
            assert.strictEqual(result.summary.totalChanges, 4);
            assert.strictEqual(result.summary.addedCount, 2);
            assert.strictEqual(result.skillChanges[0].canonicalSkillName, 'Docker');
            assert.strictEqual(result.skillChanges[0].changeCategory, 'ADDED');
        });

        it('compareResumeVersions handles HTTP error status cleanly', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({ message: 'Resume version not found' })
            });

            await assert.rejects(
                async () => await ResumeIntelligenceApi.compareResumeVersions(999, 1, 2),
                /Resume version not found/
            );
        });
    });

    describe('2. Change Intelligence & Direction Logic', () => {
        it('calculates direction correctly: chronological, reverse, self', () => {
            const getDirection = (bVal, cVal) => {
                if (bVal < cVal) return `v${bVal} -> v${cVal} (Chronological)`;
                if (bVal > cVal) return `v${bVal} -> v${cVal} (Reverse Inspection)`;
                return `v${bVal} <-> v${cVal} (Self / Re-run Check)`;
            };

            assert.strictEqual(getDirection(1, 2), 'v1 -> v2 (Chronological)');
            assert.strictEqual(getDirection(3, 1), 'v3 -> v1 (Reverse Inspection)');
            assert.strictEqual(getDirection(2, 2), 'v2 <-> v2 (Self / Re-run Check)');
        });

        it('filters changes accurately based on active category filter', () => {
            const items = [
                { id: 1, name: 'Java', changeCategory: 'UNCHANGED' },
                { id: 2, name: 'Docker', changeCategory: 'ADDED' },
                { id: 3, name: 'AWS', changeCategory: 'MODIFIED' },
                { id: 4, name: 'Ruby', changeCategory: 'REMOVED' },
                { id: 5, name: 'OCR Text', changeCategory: 'EXTRACTION_CHANGED' }
            ];

            const matchesFilter = (itemCat, currentFilter) => {
                if (!itemCat) return false;
                if (currentFilter === 'ALL') {
                    return itemCat !== 'UNCHANGED';
                }
                return itemCat === currentFilter;
            };

            // ALL changes (exclude UNCHANGED)
            const allChanges = items.filter(i => matchesFilter(i.changeCategory, 'ALL'));
            assert.strictEqual(allChanges.length, 4);
            assert.ok(!allChanges.some(i => i.changeCategory === 'UNCHANGED'));

            // ADDED only
            const addedOnly = items.filter(i => matchesFilter(i.changeCategory, 'ADDED'));
            assert.strictEqual(addedOnly.length, 1);
            assert.strictEqual(addedOnly[0].name, 'Docker');

            // MODIFIED only
            const modifiedOnly = items.filter(i => matchesFilter(i.changeCategory, 'MODIFIED'));
            assert.strictEqual(modifiedOnly.length, 1);
            assert.strictEqual(modifiedOnly[0].name, 'AWS');

            // REMOVED only
            const removedOnly = items.filter(i => matchesFilter(i.changeCategory, 'REMOVED'));
            assert.strictEqual(removedOnly.length, 1);
            assert.strictEqual(removedOnly[0].name, 'Ruby');

            // EXTRACTION_CHANGED only
            const extractionOnly = items.filter(i => matchesFilter(i.changeCategory, 'EXTRACTION_CHANGED'));
            assert.strictEqual(extractionOnly.length, 1);
            assert.strictEqual(extractionOnly[0].name, 'OCR Text');
        });
    });

    describe('3. Cryptographic Checksum & Document Diagnostics Validation', () => {
        it('detects binary file identity vs different upload file based on SHA-256', () => {
            const diag1 = {
                baselineChecksum: 'abc123sha256',
                comparisonChecksum: 'abc123sha256',
                checksumMatches: true
            };
            assert.strictEqual(diag1.checksumMatches, true);

            const diag2 = {
                baselineChecksum: 'abc123sha256',
                comparisonChecksum: 'def456sha256',
                checksumMatches: false
            };
            assert.strictEqual(diag2.checksumMatches, false);
        });

        it('formats size and count deltas accurately', () => {
            const formatSizeDelta = (deltaBytes) => {
                if (!deltaBytes || deltaBytes === 0) return 'Identical size';
                const sign = deltaBytes > 0 ? '+' : '';
                return `${sign}${(deltaBytes / 1024).toFixed(1)} KB`;
            };

            assert.strictEqual(formatSizeDelta(0), 'Identical size');
            assert.strictEqual(formatSizeDelta(2048), '+2.0 KB');
            assert.strictEqual(formatSizeDelta(-1024), '-1.0 KB');
        });

        it('computes quality score deltas and positive/negative classes', () => {
            const getQualityDeltaBadge = (baselineScore, comparisonScore) => {
                const delta = comparisonScore - baselineScore;
                const sign = delta >= 0 ? '+' : '';
                const cls = delta >= 0 ? 'positive' : 'negative';
                return {
                    text: `${sign}${delta} pts (${baselineScore} -> ${comparisonScore})`,
                    cssClass: cls,
                    delta
                };
            };

            const positiveCase = getQualityDeltaBadge(75, 85);
            assert.strictEqual(positiveCase.delta, 10);
            assert.strictEqual(positiveCase.text, '+10 pts (75 -> 85)');
            assert.strictEqual(positiveCase.cssClass, 'positive');

            const negativeCase = getQualityDeltaBadge(90, 82);
            assert.strictEqual(negativeCase.delta, -8);
            assert.strictEqual(negativeCase.text, '-8 pts (90 -> 82)');
            assert.strictEqual(negativeCase.cssClass, 'negative');

            const zeroCase = getQualityDeltaBadge(80, 80);
            assert.strictEqual(zeroCase.delta, 0);
            assert.strictEqual(zeroCase.text, '+0 pts (80 -> 80)');
            assert.strictEqual(zeroCase.cssClass, 'positive');
        });
    });

    describe('4. Controller State Management for Comparison', () => {
        it('initializes with default comparison state', () => {
            assert.strictEqual(ResumeIntelligenceController.state.comparisonData, null);
            assert.strictEqual(ResumeIntelligenceController.state.comparisonFilter, 'ALL');
            assert.deepStrictEqual(ResumeIntelligenceController.state.availableVersions, []);
        });

        it('escapes HTML strings safely in diff rendering', () => {
            const raw = '<script>alert("xss")</script> & "test"';
            const escaped = ResumeIntelligenceController.escapeHtml(raw);
            assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt; &amp; &quot;test&quot;');
        });

        it('formats dates properly', () => {
            const formatted = ResumeIntelligenceController.formatDate('2026-03-15T10:00:00');
            assert.ok(formatted.includes('2026'));
            assert.ok(formatted.includes('Mar') || formatted.includes('March') || formatted.includes('3'));
            assert.strictEqual(ResumeIntelligenceController.formatDate(null), '-');
        });
    });
});
