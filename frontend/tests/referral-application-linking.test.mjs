import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import ReferralApplicationLinkingApi from '../app/user/referral-application-linking/referral-application-linking.api.js';
import ReferralApplicationLinkingUI from '../app/user/referral-application-linking/referral-application-linking.js';

describe('Module 30 — Candidate Application Attribution & Recruitment Record Linking Frontend Tests', () => {

    let originalFetch;

    beforeEach(() => {
        originalFetch = globalThis.fetch;
    });

    describe('1. ReferralApplicationLinkingApi Client Contracts', () => {

        it('validateLinkage sends POST request to /validate', async () => {
            const mockResponse = { valid: true, validationCode: 'VALID' };
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/application-linking/validate'));
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.jobApplicationId, 501);
                assert.strictEqual(body.referralSubmissionId, 101);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralApplicationLinkingApi.validateLinkage(501, 101);
            assert.deepStrictEqual(result, mockResponse);
        });

        it('linkReferralToApplication sends POST request to /link', async () => {
            const req = {
                referralSubmissionId: 101,
                jobApplicationId: 501,
                attributionSource: 'RECRUITER_MANUAL',
                notes: 'Manual link by recruiter'
            };
            const mockResponse = { linkageReference: 'LNK-1234', isAuthoritative: true };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/application-linking/link'));
                assert.strictEqual(options.method, 'POST');
                assert.deepStrictEqual(JSON.parse(options.body), req);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralApplicationLinkingApi.linkReferralToApplication(req);
            assert.deepStrictEqual(result, mockResponse);
        });

        it('getApplicationAttribution sends GET to /applications/{id}', async () => {
            const mockSummary = { applicationId: 501, hasReferral: true, isAuthoritative: true };
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/application-linking/applications/501'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockSummary })
                };
            };

            const result = await ReferralApplicationLinkingApi.getApplicationAttribution(501);
            assert.deepStrictEqual(result, mockSummary);
        });

        it('getReferralApplications sends GET to /submissions/{id}', async () => {
            const mockList = [{ id: 1, linkageReference: 'LNK-1' }];
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/referral/application-linking/submissions/101'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockList })
                };
            };

            const result = await ReferralApplicationLinkingApi.getReferralApplications(101);
            assert.deepStrictEqual(result, mockList);
        });

        it('getPendingConflicts sends GET to /admin/.../conflicts with companyId param', async () => {
            const mockConflicts = [{ id: 10, conflictReference: 'CNF-10' }];
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral-application-linking/conflicts?companyId=5'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockConflicts })
                };
            };

            const result = await ReferralApplicationLinkingApi.getPendingConflicts(5);
            assert.deepStrictEqual(result, mockConflicts);
        });

        it('resolveConflict sends POST to /admin/.../conflicts/{id}/resolve', async () => {
            const resolveReq = { decision: 'PRESERVE_EXISTING', reason: 'Verified first touch' };
            const mockResponse = { id: 10, conflictStatus: 'RESOLVED_PRESERVED' };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral-application-linking/conflicts/10/resolve'));
                assert.strictEqual(options.method, 'POST');
                assert.deepStrictEqual(JSON.parse(options.body), resolveReq);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockResponse })
                };
            };

            const result = await ReferralApplicationLinkingApi.resolveConflict(10, resolveReq);
            assert.deepStrictEqual(result, mockResponse);
        });

        it('getApplicationLinkageHistory sends GET to /admin/.../history', async () => {
            const mockHistory = [{ id: 1, eventType: 'LINKED' }];
            globalThis.fetch = async (url, options) => {
                assert.ok(url.includes('/api/v1/admin/referral-application-linking/applications/501/history'));
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ success: true, data: mockHistory })
                };
            };

            const result = await ReferralApplicationLinkingApi.getApplicationLinkageHistory(501);
            assert.deepStrictEqual(result, mockHistory);
        });
    });

    describe('2. ReferralApplicationLinkingUI Component Rendering', () => {

        it('renders direct application pill when no referral is present', () => {
            const html = ReferralApplicationLinkingUI.renderAttributionBadge(null);
            assert.ok(html.includes('direct-application'));
            assert.ok(html.includes('Direct Application (No Referral)'));
        });

        it('renders direct application with conflict warning banner when pending conflict exists', () => {
            const summary = {
                applicationId: 501,
                hasReferral: false,
                hasPendingConflict: true,
                conflictSummary: '1 pending attribution conflicts',
                canResolveConflict: true
            };
            const html = ReferralApplicationLinkingUI.renderAttributionBadge(summary);
            assert.ok(html.includes('direct-application'));
            assert.ok(html.includes('conflict-alert-banner'));
            assert.ok(html.includes('Review Conflict'));
        });

        it('renders authoritative referral attribution pill with referrer details', () => {
            const summary = {
                applicationId: 501,
                hasReferral: true,
                isAuthoritative: true,
                attributionSource: 'REFERRAL_SUBMISSION',
                linkage: {
                    linkageReference: 'LNK-AUTH-999',
                    referrerName: 'Bob Referrer',
                    jobTitle: 'Senior Backend Engineer',
                    companyName: 'Acme Corp'
                }
            };
            const html = ReferralApplicationLinkingUI.renderAttributionBadge(summary);
            assert.ok(html.includes('attributed-application'));
            assert.ok(html.includes('Referred by Bob Referrer'));
            assert.ok(html.includes('LNK-AUTH-999'));
            assert.ok(html.includes('Senior Backend Engineer'));
            assert.ok(html.includes('Authoritative Attribution'));
            assert.ok(html.includes('Direct Referral'));
        });

        it('renders validation result banner with valid status', () => {
            const valResult = {
                valid: true,
                validationCode: 'VALID',
                validationMessage: 'Referral and application can be linked'
            };
            const html = ReferralApplicationLinkingUI.renderValidationResult(valResult);
            assert.ok(html.includes('alert-success'));
            assert.ok(html.includes('VALID'));
            assert.ok(html.includes('Referral and application can be linked'));
        });

        it('renders validation result banner with conflict details when invalid', () => {
            const valResult = {
                valid: false,
                validationCode: 'EXISTING_ATTRIBUTION_CONFLICT',
                validationMessage: 'Application is already linked to another referral',
                conflict: {
                    existingLinkageId: 888,
                    conflictStatus: 'PENDING_REVIEW'
                }
            };
            const html = ReferralApplicationLinkingUI.renderValidationResult(valResult);
            assert.ok(html.includes('alert-danger'));
            assert.ok(html.includes('EXISTING_ATTRIBUTION_CONFLICT'));
            assert.ok(html.includes('Existing Linkage ID: 888'));
        });

        it('renders conflict resolution modal with decisions and form controls', () => {
            const conflict = {
                conflictReference: 'CNF-REF-10',
                conflictType: 'EXISTING_AUTHORITATIVE_ATTRIBUTION',
                jobApplicationId: 501,
                existingLinkageId: 888,
                competingReferralSubmissionId: 102,
                conflictDetails: 'Application 501 already has authoritative linkage'
            };
            const html = ReferralApplicationLinkingUI.renderConflictResolutionModal(conflict);
            assert.ok(html.includes('CNF-REF-10'));
            assert.ok(html.includes('EXISTING_AUTHORITATIVE_ATTRIBUTION'));
            assert.ok(html.includes('PRESERVE_EXISTING'));
            assert.ok(html.includes('REASSIGN_TO_COMPETING'));
            assert.ok(html.includes('REJECT_BOTH'));
            assert.ok(html.includes('resolution-reason-input'));
        });

        it('renders linkage history table with audit rows', () => {
            const history = [
                {
                    createdAt: '2026-11-07 10:00:00',
                    eventType: 'LINKED',
                    actorRole: 'RECRUITER',
                    actorUserId: 2,
                    previousStatus: null,
                    newStatus: 'LINKED',
                    notes: 'Initial linking'
                },
                {
                    createdAt: '2026-11-07 10:30:00',
                    eventType: 'CONFLICT_RESOLVED',
                    actorRole: 'ADMIN',
                    actorUserId: 1,
                    previousStatus: 'CONFLICT',
                    newStatus: 'LINKED',
                    notes: 'Preserved original touch'
                }
            ];
            const html = ReferralApplicationLinkingUI.renderLinkageHistory(history);
            assert.ok(html.includes('linkage-history-table-wrapper'));
            assert.ok(html.includes('LINKED'));
            assert.ok(html.includes('CONFLICT_RESOLVED'));
            assert.ok(html.includes('Preserved original touch'));
        });

        it('renders empty history placeholder when history is empty', () => {
            const html = ReferralApplicationLinkingUI.renderLinkageHistory([]);
            assert.ok(html.includes('empty-history'));
            assert.ok(html.includes('No linkage history records found'));
        });
    });
});

