import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { DuplicateReconciliationApi } from '../app/admin/duplicate-reconciliation/duplicate-reconciliation.api.js';
import { DuplicateReconciliationController } from '../app/admin/duplicate-reconciliation/duplicate-reconciliation.js';

describe('Module 23 — Resume Duplicate Detection & Candidate Record Reconciliation Frontend Tests', () => {

    describe('1. DuplicateReconciliationApi Client Endpoints', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        afterEach(() => {
            globalThis.fetch = originalFetch;
        });

        it('listCases sends GET request to /api/v1/admin/duplicate-cases with query parameters', async () => {
            const mockPage = {
                content: [
                    { id: 1, category: 'EXACT_DOCUMENT', confidenceLevel: 'HIGH', reviewStatus: 'PENDING_REVIEW' },
                    { id: 2, category: 'POTENTIAL_CANDIDATE', confidenceLevel: 'MEDIUM', reviewStatus: 'CONFIRMED_DUPLICATE' }
                ],
                totalElements: 2,
                totalPages: 1,
                number: 0
            };

            globalThis.fetch = async (url, options) => {
                assert.ok(url.startsWith('/api/v1/admin/duplicate-cases'));
                assert.ok(url.includes('status=PENDING_REVIEW'));
                assert.ok(url.includes('category=EXACT_DOCUMENT'));
                assert.ok(url.includes('search=John'));
                assert.ok(url.includes('page=0'));
                assert.ok(url.includes('size=20'));
                assert.strictEqual(options.method, 'GET');
                assert.strictEqual(options.headers.Accept, 'application/json');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockPage })
                };
            };

            const result = await DuplicateReconciliationApi.listCases({
                status: 'PENDING_REVIEW',
                category: 'EXACT_DOCUMENT',
                search: 'John',
                page: 0,
                size: 20
            });

            assert.strictEqual(result.totalElements, 2);
            assert.strictEqual(result.content.length, 2);
            assert.strictEqual(result.content[0].category, 'EXACT_DOCUMENT');
        });

        it('getCaseDetail sends GET request to /api/v1/admin/duplicate-cases/{caseId}', async () => {
            const mockDetail = {
                id: 42,
                category: 'EXACT_DOCUMENT',
                confidenceLevel: 'HIGH',
                similarityScore: 1.0,
                sourceCandidateId: 101,
                targetCandidateId: 102,
                reviewStatus: 'PENDING_REVIEW',
                matchRationale: 'Identical SHA-256 cryptographic hash',
                comparisonView: {
                    sourceCandidate: { id: 101, name: 'Alice Smith', email: 'alice.work@example.com' },
                    targetCandidate: { id: 102, name: 'Alice Smith', email: 'alice.personal@example.com' }
                }
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/duplicate-cases/42');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockDetail })
                };
            };

            const detail = await DuplicateReconciliationApi.getCaseDetail(42);
            assert.strictEqual(detail.id, 42);
            assert.strictEqual(detail.similarityScore, 1.0);
            assert.strictEqual(detail.comparisonView.sourceCandidate.name, 'Alice Smith');
        });

        it('reviewCase sends POST request to /api/v1/admin/duplicate-cases/{caseId}/review', async () => {
            const mockResponse = {
                id: 42,
                reviewStatus: 'CONFIRMED_DUPLICATE',
                reviewNotes: 'Verified duplicate identity'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/duplicate-cases/42/review');
                assert.strictEqual(options.method, 'POST');
                assert.strictEqual(options.headers['Content-Type'], 'application/json');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.action, 'CONFIRM_DUPLICATE');
                assert.strictEqual(body.notes, 'Verified duplicate identity');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockResponse })
                };
            };

            const response = await DuplicateReconciliationApi.reviewCase(42, {
                action: 'CONFIRM_DUPLICATE',
                notes: 'Verified duplicate identity'
            });

            assert.strictEqual(response.reviewStatus, 'CONFIRMED_DUPLICATE');
        });

        it('reconcileCandidates sends POST request to /api/v1/admin/duplicate-cases/{caseId}/reconcile', async () => {
            const mockResult = {
                caseId: 42,
                canonicalCandidateId: 102,
                mergedCandidateId: 101,
                reassignedDocumentsCount: 3,
                reassignedApplicationsCount: 2,
                migratedSkillsCount: 5,
                reconciliationStatus: 'SUCCESS'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/duplicate-cases/42/reconcile');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.canonicalCandidateId, 102);
                assert.strictEqual(body.mergedCandidateId, 101);
                assert.strictEqual(body.confirmed, true);
                assert.strictEqual(body.reassignDocuments, true);
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockResult })
                };
            };

            const result = await DuplicateReconciliationApi.reconcileCandidates(42, {
                canonicalCandidateId: 102,
                mergedCandidateId: 101,
                reassignDocuments: true,
                reassignApplications: true,
                migrateUniqueProfileItems: true,
                reconciliationNotes: 'Safe admin consolidation',
                confirmed: true
            });

            assert.strictEqual(result.reconciliationStatus, 'SUCCESS');
            assert.strictEqual(result.reassignedDocumentsCount, 3);
            assert.strictEqual(result.migratedSkillsCount, 5);
        });

        it('getCaseAudit sends GET request to /api/v1/admin/duplicate-cases/{caseId}/audit', async () => {
            const mockAudits = [
                { id: 1, caseId: 42, action: 'RECONCILED', canonicalCandidateId: 102, mergedCandidateId: 101 }
            ];

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/admin/duplicate-cases/42/audit');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockAudits })
                };
            };

            const audits = await DuplicateReconciliationApi.getCaseAudit(42);
            assert.strictEqual(audits.length, 1);
            assert.strictEqual(audits[0].action, 'RECONCILED');
        });

        it('preUploadCheck sends POST to /api/v1/candidates/me/resumes/duplicate-check (privacy-safe, non-enumerating)', async () => {
            const mockCheckResponse = {
                duplicateDetected: true,
                isSameCandidate: true,
                existingDocumentId: 55,
                duplicateCategory: 'EXACT_DOCUMENT',
                message: 'This identical resume was already uploaded to your account as "resume.pdf".'
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resumes/duplicate-check');
                assert.strictEqual(options.method, 'POST');
                const body = JSON.parse(options.body);
                assert.strictEqual(body.fileChecksum, 'a1b2c3d4');
                assert.strictEqual(body.originalFilename, 'resume.pdf');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockCheckResponse })
                };
            };

            const res = await DuplicateReconciliationApi.preUploadCheck({
                fileChecksum: 'a1b2c3d4',
                originalFilename: 'resume.pdf',
                fileSize: 10240
            });

            assert.strictEqual(res.duplicateDetected, true);
            assert.strictEqual(res.isSameCandidate, true);
            assert.strictEqual(res.existingDocumentId, 55);
        });

        it('checkDocumentDuplicate sends GET to /api/v1/candidates/me/resumes/{documentId}/duplicate-check', async () => {
            const mockResult = {
                documentId: 77,
                duplicateDetected: false,
                confidenceLevel: 'NONE',
                similarityScore: 0.0
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, '/api/v1/candidates/me/resumes/77/duplicate-check');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({ data: mockResult })
                };
            };

            const res = await DuplicateReconciliationApi.checkDocumentDuplicate(77);
            assert.strictEqual(res.duplicateDetected, false);
            assert.strictEqual(res.confidenceLevel, 'NONE');
        });
    });

    describe('2. DuplicateReconciliationController Pure Logic & Formatting Helpers', () => {

        it('formatCategoryBadge generates distinct HTML badge for each duplicate category', () => {
            const exact = DuplicateReconciliationController.formatCategoryBadge('EXACT_DOCUMENT');
            assert.ok(exact.includes('cat-exact'));
            assert.ok(exact.includes('Exact SHA-256'));

            const content = DuplicateReconciliationController.formatCategoryBadge('NORMALIZED_CONTENT');
            assert.ok(content.includes('cat-content'));
            assert.ok(content.includes('Normalized Content'));

            const candidate = DuplicateReconciliationController.formatCategoryBadge('POTENTIAL_CANDIDATE');
            assert.ok(candidate.includes('cat-candidate'));
            assert.ok(candidate.includes('Candidate Identity'));

            const version = DuplicateReconciliationController.formatCategoryBadge('RELATED_RESUME_VERSION');
            assert.ok(version.includes('cat-version'));
            assert.ok(version.includes('Related Version'));

            const uncertain = DuplicateReconciliationController.formatCategoryBadge('UNCERTAIN_MATCH');
            assert.ok(uncertain.includes('cat-uncertain'));
            assert.ok(uncertain.includes('Uncertain Match'));
        });

        it('formatConfidenceBadge renders confidence level with percentage calculation', () => {
            const high = DuplicateReconciliationController.formatConfidenceBadge('HIGH', 0.95);
            assert.ok(high.includes('conf-high'));
            assert.ok(high.includes('HIGH (95%)'));

            const medium = DuplicateReconciliationController.formatConfidenceBadge('MEDIUM', 0.72);
            assert.ok(medium.includes('conf-medium'));
            assert.ok(medium.includes('MEDIUM (72%)'));

            const low = DuplicateReconciliationController.formatConfidenceBadge('LOW', 0.35);
            assert.ok(low.includes('conf-low'));
            assert.ok(low.includes('LOW (35%)'));

            const none = DuplicateReconciliationController.formatConfidenceBadge('NONE', 0.0);
            assert.ok(none.includes('conf-none'));
            assert.ok(none.includes('NONE (0%)'));
        });

        it('formatStatusBadge generates correct styling for review statuses', () => {
            assert.ok(DuplicateReconciliationController.formatStatusBadge('PENDING_REVIEW').includes('st-pending'));
            assert.ok(DuplicateReconciliationController.formatStatusBadge('CONFIRMED_DUPLICATE').includes('st-confirmed'));
            assert.ok(DuplicateReconciliationController.formatStatusBadge('RESOLVED_NOT_DUPLICATE').includes('st-resolved'));
            assert.ok(DuplicateReconciliationController.formatStatusBadge('DEFERRED').includes('st-deferred'));
            assert.ok(DuplicateReconciliationController.formatStatusBadge('RECONCILED').includes('st-reconciled'));
        });

        it('escapeHtml prevents XSS injection', () => {
            const raw = '<script>alert("xss & evil")</script>';
            const escaped = DuplicateReconciliationController.escapeHtml(raw);
            assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;xss &amp; evil&quot;)&lt;/script&gt;');
            assert.strictEqual(DuplicateReconciliationController.escapeHtml(null), '');
            assert.strictEqual(DuplicateReconciliationController.escapeHtml(undefined), '');
        });

        it('validateReconciliationPayload enforces safety guards', () => {
            // Null or missing payload
            assert.strictEqual(DuplicateReconciliationController.validateReconciliationPayload(null).valid, false);

            // Missing canonical or merged candidate ID
            assert.strictEqual(DuplicateReconciliationController.validateReconciliationPayload({ canonicalCandidateId: 1 }).valid, false);

            // Self-reconciliation attempt
            const selfRecon = DuplicateReconciliationController.validateReconciliationPayload({
                canonicalCandidateId: 101,
                mergedCandidateId: 101,
                confirmed: true
            });
            assert.strictEqual(selfRecon.valid, false);
            assert.strictEqual(selfRecon.error, 'Cannot reconcile a candidate into themselves');

            // Unconfirmed payload
            const unconfirmed = DuplicateReconciliationController.validateReconciliationPayload({
                canonicalCandidateId: 102,
                mergedCandidateId: 101,
                confirmed: false
            });
            assert.strictEqual(unconfirmed.valid, false);
            assert.strictEqual(unconfirmed.error, 'Explicit confirmation is required');

            // Valid payload
            const valid = DuplicateReconciliationController.validateReconciliationPayload({
                canonicalCandidateId: 102,
                mergedCandidateId: 101,
                confirmed: true
            });
            assert.strictEqual(valid.valid, true);
        });
    });

    describe('3. DuplicateReconciliationController State & Queue Loading', () => {

        it('loadCases updates state and handles pagination metadata', async () => {
            const mockApi = {
                listCases: async (params) => {
                    assert.strictEqual(params.page, 1);
                    return {
                        content: [
                            { id: 10, category: 'EXACT_DOCUMENT', reviewStatus: 'PENDING_REVIEW' },
                            { id: 11, category: 'NORMALIZED_CONTENT', reviewStatus: 'CONFIRMED_DUPLICATE' }
                        ],
                        totalElements: 25,
                        totalPages: 3,
                        number: 1
                    };
                }
            };

            const controller = { ...DuplicateReconciliationController };
            controller.api = mockApi;
            controller.state = {
                ...DuplicateReconciliationController.state,
                pageSize: 10
            };

            await controller.loadCases(1);

            assert.strictEqual(controller.state.cases.length, 2);
            assert.strictEqual(controller.state.currentPage, 1);
            assert.strictEqual(controller.state.totalPages, 3);
            assert.strictEqual(controller.state.totalElements, 25);
        });
    });
});

