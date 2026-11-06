import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeParsingQuotaApi } from '../app/user/resume-parsing-quota/resume-parsing-quota.api.js';
import { renderEntitlement, renderUsageSummary } from '../app/user/resume-parsing-quota/resume-parsing-quota.js';

describe('Module 17 — Subscription Entitlements, Parsing Quotas & Usage Accounting Frontend Suite', () => {

    describe('1. ResumeParsingQuotaApi Client Tests', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('getEntitlement sends GET request to /api/v1/resume-parsing/entitlement', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/resume-parsing/entitlement');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            subscriptionTier: 'STARTER',
                            monthlyLimit: 10,
                            isUnlimited: false,
                            featureCode: 'RESUME_PARSING'
                        }
                    })
                };
            };

            const data = await ResumeParsingQuotaApi.getEntitlement();
            assert.strictEqual(data.subscriptionTier, 'STARTER');
            assert.strictEqual(data.monthlyLimit, 10);
            assert.strictEqual(data.isUnlimited, false);
        });

        it('getUsageSummary sends GET request to /api/v1/resume-parsing/usage', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/resume-parsing/usage');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            totalAllocated: 10,
                            consumedCount: 3,
                            reservedCount: 1,
                            remainingAvailable: 6,
                            isUnlimited: false
                        }
                    })
                };
            };

            const data = await ResumeParsingQuotaApi.getUsageSummary();
            assert.strictEqual(data.totalAllocated, 10);
            assert.strictEqual(data.consumedCount, 3);
            assert.strictEqual(data.reservedCount, 1);
            assert.strictEqual(data.remainingAvailable, 6);
        });

        it('getUsageHistory sends GET request with page and size query parameters', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/resume-parsing/usage/history?page=1&size=5');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            content: [
                                { id: 10, status: 'CONSUMED', quantity: 1, operationType: 'STANDARD_PARSE' }
                            ],
                            totalElements: 1,
                            totalPages: 1
                        }
                    })
                };
            };

            const data = await ResumeParsingQuotaApi.getUsageHistory(1, 5);
            assert.strictEqual(data.content.length, 1);
            assert.strictEqual(data.content[0].status, 'CONSUMED');
        });

        it('reserveQuota sends POST request with documentId, quantity, and operationType', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/resume-parsing/reserve');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.documentId, 201);
                assert.strictEqual(body.quantity, 1);
                assert.strictEqual(body.operationType, 'STANDARD_PARSE');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        data: {
                            reserved: true,
                            operationId: 55,
                            status: 'RESERVED',
                            remainingQuota: 9
                        }
                    })
                };
            };

            const data = await ResumeParsingQuotaApi.reserveQuota(201, 1, 'STANDARD_PARSE');
            assert.strictEqual(data.reserved, true);
            assert.strictEqual(data.operationId, 55);
            assert.strictEqual(data.status, 'RESERVED');
        });

        it('API throws descriptive error message on HTTP error', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 403,
                statusText: 'Forbidden',
                json: async () => ({ message: 'Monthly resume parsing quota (10) exhausted' })
            });

            await assert.rejects(
                async () => await ResumeParsingQuotaApi.getUsageSummary(),
                /Monthly resume parsing quota \(10\) exhausted/
            );
        });
    });

    describe('2. UI Rendering Logic & Quota Meter Computations', () => {
        let fakeElements;

        beforeEach(() => {
            fakeElements = {};
            globalThis.document = {
                getElementById: (id) => {
                    if (!fakeElements[id]) {
                        fakeElements[id] = {
                            textContent: '',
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

        it('renderEntitlement correctly populates tier badge and descriptions', () => {
            renderEntitlement({
                subscriptionTier: 'PRO',
                monthlyLimit: 50,
                isUnlimited: false,
                periodStart: '2026-11-01T00:00:00',
                periodEnd: '2026-12-01T00:00:00'
            });

            assert.strictEqual(fakeElements['badge-subscription-tier'].textContent, 'PRO');
            assert.ok(fakeElements['banner-plan-desc'].textContent.includes('50 parses'));
            assert.strictEqual(fakeElements['entitlement-tier'].textContent, 'PRO');
        });

        it('renderUsageSummary calculates correct progress percentage and warning classes', () => {
            renderUsageSummary({
                totalAllocated: 10,
                consumedCount: 8,
                reservedCount: 1,
                remainingAvailable: 1,
                isUnlimited: false
            });

            assert.strictEqual(fakeElements['stat-allocated'].textContent, 10);
            assert.strictEqual(fakeElements['stat-consumed'].textContent, 8);
            assert.strictEqual(fakeElements['stat-reserved'].textContent, 1);
            assert.strictEqual(fakeElements['stat-remaining'].textContent, 1);
            assert.strictEqual(fakeElements['meter-percentage-text'].textContent, '90% Used');
            assert.strictEqual(fakeElements['meter-bar-fill'].style.width, '90%');
            assert.ok(fakeElements['meter-bar-fill'].className.includes('warning'));
        });

        it('renderUsageSummary marks danger and reveals warning banner when quota exhausted', () => {
            renderUsageSummary({
                totalAllocated: 10,
                consumedCount: 10,
                reservedCount: 0,
                remainingAvailable: 0,
                isUnlimited: false
            });

            assert.strictEqual(fakeElements['meter-percentage-text'].textContent, '100% Used');
            assert.strictEqual(fakeElements['meter-bar-fill'].style.width, '100%');
            assert.ok(fakeElements['meter-bar-fill'].className.includes('danger'));
            assert.strictEqual(fakeElements['quota-warning-banner'].classList.contains('d-none'), false);
        });

        it('renderUsageSummary handles Enterprise unlimited parsing properly', () => {
            renderUsageSummary({
                totalAllocated: -1,
                consumedCount: 125,
                reservedCount: 2,
                remainingAvailable: -1,
                isUnlimited: true
            });

            assert.strictEqual(fakeElements['stat-allocated'].textContent, 'Unlimited');
            assert.strictEqual(fakeElements['stat-remaining'].textContent, 'Unlimited');
            assert.strictEqual(fakeElements['meter-percentage-text'].textContent, 'Unlimited (Active)');
            assert.strictEqual(fakeElements['meter-bar-fill'].style.width, '100%');
            assert.ok(fakeElements['quota-warning-banner'].classList.contains('d-none'));
        });
    });
});

