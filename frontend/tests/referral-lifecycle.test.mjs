import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import ReferralLifecycleApi from '../app/user/referral-lifecycle/referral-lifecycle.api.js';
import ReferralLifecycleUI from '../app/user/referral-lifecycle/referral-lifecycle.js';

describe('Module 31 — Referral Lifecycle State Machine Frontend Test Suite', () => {

    let originalFetch;

    beforeEach(() => {
        originalFetch = globalThis.fetch;
    });

    describe('1. ReferralLifecycleApi Client Contracts', () => {

        it('getLifecycleState sends GET request to /lifecycle/{id}', async () => {
            const mockState = {
                submissionId: 101,
                currentState: 'SUBMITTED',
                isTerminal: false,
                version: 1
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/lifecycle/101'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockState })
                };
            };

            const result = await ReferralLifecycleApi.getLifecycleState(101);
            assert.deepStrictEqual(result, mockState);
        });

        it('getAvailableTransitions sends GET to /lifecycle/{id}/available-transitions', async () => {
            const mockTransitions = [
                { transitionId: 'TR_CANDIDATE_ACCEPT', targetState: 'CANDIDATE_ACCEPTED', prerequisitesSatisfied: true }
            ];

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/lifecycle/101/available-transitions'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockTransitions })
                };
            };

            const result = await ReferralLifecycleApi.getAvailableTransitions(101);
            assert.deepStrictEqual(result, mockTransitions);
        });

        it('executeTransition sends POST request to /lifecycle/{id}/transition', async () => {
            const req = {
                transitionId: 'TR_CANDIDATE_ACCEPT',
                expectedVersion: 1,
                reason: 'Candidate accepted referral'
            };
            const mockResponse = {
                submissionId: 101,
                previousState: 'SUBMITTED',
                newState: 'CANDIDATE_ACCEPTED',
                success: true
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/lifecycle/101/transition'));
                assert.strictEqual(options.method, 'POST');
                assert.deepStrictEqual(JSON.parse(options.body), req);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralLifecycleApi.executeTransition(101, req);
            assert.deepStrictEqual(result, mockResponse);
        });

        it('getTransitionHistory sends GET with pagination parameters', async () => {
            const mockPage = { content: [{ id: 1, transitionId: 'TR_SUBMIT' }], totalElements: 1 };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/lifecycle/101/history?page=0&size=20'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockPage })
                };
            };

            const result = await ReferralLifecycleApi.getTransitionHistory(101, 0, 20);
            assert.deepStrictEqual(result, mockPage);
        });

        it('executeAdminOverride sends POST to /admin/referral-lifecycle/{id}/override', async () => {
            const overrideReq = {
                targetState: 'ELIGIBLE',
                reason: 'Administrative manual correction'
            };
            const mockResponse = {
                submissionId: 101,
                previousState: 'DISQUALIFIED',
                newState: 'ELIGIBLE',
                success: true
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral-lifecycle/101/override'));
                assert.strictEqual(options.method, 'POST');
                assert.deepStrictEqual(JSON.parse(options.body), overrideReq);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralLifecycleApi.executeAdminOverride(101, overrideReq);
            assert.deepStrictEqual(result, mockResponse);
        });
    });

    describe('2. ReferralLifecycleUI Component Rendering', () => {

        it('renderStateCard renders state pill, submission ID, and version', () => {
            const state = {
                submissionId: 101,
                currentState: 'SUBMITTED',
                isTerminal: false,
                version: 2,
                lastTransitionId: 'TR_SUBMIT'
            };
            const html = ReferralLifecycleUI.renderStateCard(state);
            assert.ok(html.includes('lifecycle-card'));
            assert.ok(html.includes('SUBMITTED'));
            assert.ok(html.includes('#101'));
            assert.ok(html.includes('v2'));
            assert.ok(html.includes('TR_SUBMIT'));
        });

        it('renderStateCard renders terminal tag when isTerminal is true', () => {
            const state = {
                submissionId: 101,
                currentState: 'COMPLETED',
                isTerminal: true,
                version: 5
            };
            const html = ReferralLifecycleUI.renderStateCard(state);
            assert.ok(html.includes('Terminal State'));
            assert.ok(html.includes('COMPLETED'));
        });

        it('renderStateCard renders last transition note when present', () => {
            const state = {
                submissionId: 101,
                currentState: 'REQUIRES_REVIEW',
                isTerminal: false,
                version: 3,
                lastTransitionReason: 'Attribution conflict review pending'
            };
            const html = ReferralLifecycleUI.renderStateCard(state);
            assert.ok(html.includes('Attribution conflict review pending'));
        });

        it('renderLifecycleTimeline renders step-active for current primary step', () => {
            const html = ReferralLifecycleUI.renderLifecycleTimeline('ELIGIBLE');
            assert.ok(html.includes('lifecycle-timeline-wrapper'));
            assert.ok(html.includes('step-active'));
            assert.ok(html.includes('step-completed'));
        });

        it('renderLifecycleTimeline renders branch banner for special states', () => {
            const html = ReferralLifecycleUI.renderLifecycleTimeline('REQUIRES_REVIEW');
            assert.ok(html.includes('Branch State: REQUIRES_REVIEW'));
        });

        it('renderAvailableActions renders actionable transition buttons', () => {
            const transitions = [
                {
                    transitionId: 'TR_CANDIDATE_ACCEPT',
                    targetState: 'CANDIDATE_ACCEPTED',
                    description: 'Accept Referral',
                    requiresReason: false,
                    prerequisitesSatisfied: true
                }
            ];
            const html = ReferralLifecycleUI.renderAvailableActions(transitions);
            assert.ok(html.includes('actions-buttons-grid'));
            assert.ok(html.includes('Accept Referral'));
            assert.ok(html.includes('data-transition-id="TR_CANDIDATE_ACCEPT"'));
            assert.ok(!html.includes('disabled'));
        });

        it('renderAvailableActions disables button and displays prerequisite error when not satisfied', () => {
            const transitions = [
                {
                    transitionId: 'TR_MARK_ELIGIBLE',
                    targetState: 'ELIGIBLE',
                    description: 'Mark Eligible',
                    requiresReason: false,
                    prerequisitesSatisfied: false,
                    prerequisiteNotes: 'Candidate resume does not meet completeness criteria'
                }
            ];
            const html = ReferralLifecycleUI.renderAvailableActions(transitions);
            assert.ok(html.includes('disabled'));
            assert.ok(html.includes('prereq-error-text'));
            assert.ok(html.includes('Candidate resume does not meet completeness criteria'));
        });

        it('renderAvailableActions renders empty notice when no actions permitted', () => {
            const html = ReferralLifecycleUI.renderAvailableActions([]);
            assert.ok(html.includes('no-actions-box'));
            assert.ok(html.includes('No valid next transitions available'));
        });

        it('renderTransitionHistory renders audit rows with transition details', () => {
            const history = [
                {
                    occurredAt: '2026-11-07 14:00:00',
                    transitionId: 'TR_SUBMIT',
                    fromState: 'DRAFT',
                    toState: 'SUBMITTED',
                    actorRole: 'REFERRER',
                    actorUserId: 4,
                    reason: 'Initial submission'
                }
            ];
            const html = ReferralLifecycleUI.renderTransitionHistory(history);
            assert.ok(html.includes('transition-history-table-wrapper'));
            assert.ok(html.includes('TR_SUBMIT'));
            assert.ok(html.includes('DRAFT'));
            assert.ok(html.includes('SUBMITTED'));
            assert.ok(html.includes('REFERRER (4)'));
            assert.ok(html.includes('Initial submission'));
        });

        it('renderTransitionHistory renders empty message when history list is empty', () => {
            const html = ReferralLifecycleUI.renderTransitionHistory([]);
            assert.ok(html.includes('empty-history'));
            assert.ok(html.includes('No transition history records'));
        });
    });
});

