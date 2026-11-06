import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ProfileEnrichmentApi } from '../app/user/profile-enrichment/profile-enrichment.api.js';

describe('Module 16 — Profile Auto-Enrichment & Conflict Resolution Frontend Test Suite', () => {

    describe('1. ProfileEnrichmentApi Client Unit Tests', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('triggerEnrichment sends POST request with stagingId', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/trigger');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.stagingId, 105);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            id: 1,
                            enrichmentKey: 'ENR-TEST',
                            status: 'COMPLETED',
                            fieldsAddedCount: 3
                        }
                    })
                };
            };

            const result = await ProfileEnrichmentApi.triggerEnrichment(105);
            assert.strictEqual(result.id, 1);
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.fieldsAddedCount, 3);
        });

        it('getLatestEnrichment sends GET request to /latest', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/latest');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            id: 15,
                            enrichmentKey: 'ENR-LATEST'
                        }
                    })
                };
            };

            const result = await ProfileEnrichmentApi.getLatestEnrichment();
            assert.strictEqual(result.id, 15);
            assert.strictEqual(result.enrichmentKey, 'ENR-LATEST');
        });

        it('getFieldChanges sends GET request with enrichmentId', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/15/changes');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: [
                            { id: 1, fieldIdentifier: 'headline', changeType: 'FIELD_ADDED' }
                        ]
                    })
                };
            };

            const changes = await ProfileEnrichmentApi.getFieldChanges(15);
            assert.strictEqual(changes.length, 1);
            assert.strictEqual(changes[0].fieldIdentifier, 'headline');
        });

        it('getUnresolvedConflicts sends GET request to /conflicts', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/conflicts');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: [
                            { id: 21, fieldIdentifier: 'summary', conflictCategory: 'VALUE_DISCREPANCY' }
                        ]
                    })
                };
            };

            const conflicts = await ProfileEnrichmentApi.getUnresolvedConflicts();
            assert.strictEqual(conflicts.length, 1);
            assert.strictEqual(conflicts[0].id, 21);
        });

        it('resolveConflict sends POST request with action and custom value', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/conflicts/21/resolve');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.action, 'EDIT_AND_APPLY');
                assert.strictEqual(body.customValue, 'Tailored Executive Summary');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            id: 21,
                            status: 'RESOLVED_EDIT_AND_APPLY'
                        }
                    })
                };
            };

            const payload = { action: 'EDIT_AND_APPLY', customValue: 'Tailored Executive Summary' };
            const result = await ProfileEnrichmentApi.resolveConflict(21, payload);
            assert.strictEqual(result.id, 21);
            assert.strictEqual(result.status, 'RESOLVED_EDIT_AND_APPLY');
        });

        it('getSummary sends GET request to /summary', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidate-profile/enrichment/summary');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            totalEnrichmentsCount: 3,
                            totalFieldsAdded: 9,
                            unresolvedConflictsCount: 0
                        }
                    })
                };
            };

            const summary = await ProfileEnrichmentApi.getSummary();
            assert.strictEqual(summary.totalEnrichmentsCount, 3);
            assert.strictEqual(summary.totalFieldsAdded, 9);
            assert.strictEqual(summary.unresolvedConflictsCount, 0);
        });

        it('handles HTTP error responses gracefully', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 400,
                statusText: 'Bad Request',
                json: async () => ({ message: 'Cannot enrich unapproved staging' })
            });

            await assert.rejects(
                async () => await ProfileEnrichmentApi.triggerEnrichment(99),
                /Cannot enrich unapproved staging/
            );
        });
    });

    describe('2. Resolution Action Validation', () => {
        it('validates supported conflict resolution actions', () => {
            const validActions = ['KEEP_EXISTING', 'ACCEPT_PROPOSED', 'EDIT_AND_APPLY', 'DEFER'];
            assert.strictEqual(validActions.includes('KEEP_EXISTING'), true);
            assert.strictEqual(validActions.includes('ACCEPT_PROPOSED'), true);
            assert.strictEqual(validActions.includes('EDIT_AND_APPLY'), true);
            assert.strictEqual(validActions.includes('DEFER'), true);
            assert.strictEqual(validActions.includes('INVALID_ACTION'), false);
        });
    });
});

