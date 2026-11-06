import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { MatchExplanationApi } from '../app/user/match-explanation/match-explanation.api.js';
import { renderMatchResult, renderDimensions } from '../app/user/match-explanation/match-explanation.js';

describe('Module 18 — Explainable Match Scoring & Requirement Breakdown Frontend Test Suite', () => {

    describe('1. MatchExplanationApi Client Tests', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getExplainableMatch sends GET request to /api/v1/recommendations/match/jobs/{jobId}/explanation', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/recommendations/match/jobs/42/explanation');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            jobId: 42,
                            score: 82.5,
                            compatibilityLevel: 'STRONG_MATCH',
                            scoringRuleVersion: 'v18.1.0',
                            dataCompleteness: 'COMPLETE'
                        }
                    })
                };
            };

            const data = await MatchExplanationApi.getExplainableMatch(42);
            assert.strictEqual(data.jobId, 42);
            assert.strictEqual(data.score, 82.5);
            assert.strictEqual(data.compatibilityLevel, 'STRONG_MATCH');
            assert.strictEqual(data.scoringRuleVersion, 'v18.1.0');
        });

        it('recomputeMatch sends POST request to /api/v1/recommendations/match/jobs/{jobId}/recompute', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/recommendations/match/jobs/42/recompute');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            jobId: 42,
                            score: 85.0,
                            compatibilityLevel: 'EXCELLENT_MATCH'
                        }
                    })
                };
            };

            const data = await MatchExplanationApi.recomputeMatch(42);
            assert.strictEqual(data.score, 85.0);
            assert.strictEqual(data.compatibilityLevel, 'EXCELLENT_MATCH');
        });

        it('API throws descriptive error message on HTTP error', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                statusText: 'Not Found',
                json: async () => ({ message: 'Job posting not found with ID: 999' })
            });

            await assert.rejects(
                async () => await MatchExplanationApi.getExplainableMatch(999),
                /Job posting not found with ID: 999/
            );
        });
    });

    describe('2. UI Rendering Logic & Traceable Breakdown Computations', () => {
        let fakeElements;

        beforeEach(() => {
            fakeElements = {};
            globalThis.document = {
                getElementById: (id) => {
                    if (!fakeElements[id]) {
                        fakeElements[id] = {
                            textContent: '',
                            innerHTML: '',
                            className: '',
                            style: {},
                            classList: {
                                add: (c) => {
                                    const list = (fakeElements[id].className || '').split(' ').filter(Boolean);
                                    if (!list.includes(c)) list.push(c);
                                    fakeElements[id].className = list.join(' ');
                                },
                                remove: (c) => {
                                    const list = (fakeElements[id].className || '').split(' ').filter(x => x !== c);
                                    fakeElements[id].className = list.join(' ');
                                },
                                contains: (c) => (fakeElements[id].className || '').includes(c)
                            }
                        };
                    }
                    return fakeElements[id];
                }
            };
        });

        afterEach(() => {
            delete globalThis.document;
        });

        it('renderMatchResult populates hero score, level badge, and rule version correctly', () => {
            renderMatchResult({
                score: 84.5,
                compatibilityLevel: 'STRONG_MATCH',
                scoringRuleVersion: 'v18.1.0',
                dataCompleteness: 'COMPLETE',
                isProvisional: false,
                summaryExplanation: 'Deterministic match evaluated across 8 requirements.'
            });

            assert.strictEqual(fakeElements['hero-score-val'].textContent, '85%');
            assert.strictEqual(fakeElements['hero-level-badge'].textContent, 'STRONG MATCH');
            assert.ok(fakeElements['hero-level-badge'].className.includes('badge-strong'));
            assert.strictEqual(fakeElements['hero-rule-version'].textContent, 'Rule v18.1.0');
            assert.strictEqual(fakeElements['hero-completeness-badge'].textContent, 'COMPLETE');
            assert.strictEqual(fakeElements['hero-summary-text'].textContent, 'Deterministic match evaluated across 8 requirements.');
        });

        it('renderMatchResult properly flags provisional status and warnings', () => {
            renderMatchResult({
                score: 45.0,
                compatibilityLevel: 'INSUFFICIENT_DATA',
                dataCompleteness: 'PROVISIONAL',
                isProvisional: true,
                warnings: ['Employment history is unrecorded. Add career history to reflect full experience tenure.']
            });

            assert.strictEqual(fakeElements['hero-provisional-badge'].classList.contains('d-none'), false);
            assert.ok(fakeElements['match-warnings-container'].innerHTML.includes('Employment history is unrecorded'));
        });

        it('renderDimensions calculates correct progress percentages for dimensions', () => {
            renderDimensions([
                {
                    dimensionKey: 'REQUIRED_SKILLS',
                    displayLabel: 'Required Skills Alignment',
                    applicableWeight: 35.0,
                    earnedWeight: 28.0,
                    explanation: 'Matched 4 of 5 required skills.'
                },
                {
                    dimensionKey: 'EXPERIENCE_ALIGNMENT',
                    displayLabel: 'Experience & Career Tenure',
                    applicableWeight: 15.0,
                    earnedWeight: 15.0,
                    explanation: '5.0 years tenure meets role expectations.'
                }
            ]);

            const html = fakeElements['dimensions-grid'].innerHTML;
            assert.ok(html.includes('Required Skills Alignment'));
            assert.ok(html.includes('28 / 35 pts'));
            assert.ok(html.includes('width: 80%;'));
            assert.ok(html.includes('Experience &amp; Career Tenure'));
            assert.ok(html.includes('15 / 15 pts'));
            assert.ok(html.includes('width: 100%;'));
        });
    });
});

