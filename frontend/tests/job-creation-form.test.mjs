import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { jobsAdapter } from '../js/api/adapters/jobs.adapter.js';
import { httpClient } from '../js/api/http-client.js';

describe('Module 05 — Dynamic Job Creation Forms & Draft Management Test Suite', () => {

    describe('1. Dynamic Job Form Validation Engine', () => {

        function validateJobForm(formData, isPublishing = true) {
            const errors = {};
            if (!formData.title || formData.title.trim().length < 2) {
                errors.title = 'Job title is required and must be at least 2 characters';
            }

            if (isPublishing) {
                if (!formData.department || formData.department.trim().length === 0) {
                    errors.department = 'Department is required to publish requisition';
                }
                if (!formData.location || formData.location.trim().length === 0) {
                    errors.location = 'Location is required to publish requisition';
                }
                if (!formData.description || formData.description.trim().length < 10) {
                    errors.description = 'Job description is required to publish requisition';
                }
                if (!formData.openingsCount || formData.openingsCount < 1) {
                    errors.openingsCount = 'Openings count must be at least 1';
                }
            }

            if (formData.displaySalary) {
                if (formData.salaryMin != null && formData.salaryMin < 0) {
                    errors.salaryMin = 'Minimum salary cannot be negative';
                }
                if (formData.salaryMax != null && formData.salaryMax < 0) {
                    errors.salaryMax = 'Maximum salary cannot be negative';
                }
                if (formData.salaryMin != null && formData.salaryMax != null && formData.salaryMin > formData.salaryMax) {
                    errors.salaryMin = 'Minimum salary cannot exceed maximum salary';
                }
            }

            if (formData.benefits && formData.benefits.length > 2000) {
                errors.benefits = 'Benefits cannot exceed 2000 characters';
            }

            return {
                isValid: Object.keys(errors).length === 0,
                errors
            };
        }

        it('validates incomplete draft allows saving with minimal title', () => {
            const draft = {
                title: 'Draft Requisition'
            };
            const result = validateJobForm(draft, false);
            assert.equal(result.isValid, true);
            assert.deepEqual(result.errors, {});
        });

        it('rejects publication when mandatory fields are missing', () => {
            const incomplete = {
                title: 'Lead Architect'
                // department, location, description missing
            };
            const result = validateJobForm(incomplete, true);
            assert.equal(result.isValid, false);
            assert.ok(result.errors.department);
            assert.ok(result.errors.location);
            assert.ok(result.errors.description);
        });

        it('rejects salary when min exceeds max', () => {
            const invalidSalary = {
                title: 'Software Engineer',
                department: 'Engineering',
                location: 'Bengaluru',
                description: 'Build high-scale distributed backend systems.',
                openingsCount: 1,
                displaySalary: true,
                salaryMin: 3000000,
                salaryMax: 2000000
            };
            const result = validateJobForm(invalidSalary, true);
            assert.equal(result.isValid, false);
            assert.equal(result.errors.salaryMin, 'Minimum salary cannot exceed maximum salary');
        });

        it('rejects negative salary values', () => {
            const negativeSalary = {
                title: 'Software Engineer',
                department: 'Engineering',
                location: 'Bengaluru',
                description: 'Build high-scale distributed backend systems.',
                openingsCount: 1,
                displaySalary: true,
                salaryMin: -1000
            };
            const result = validateJobForm(negativeSalary, true);
            assert.equal(result.isValid, false);
            assert.equal(result.errors.salaryMin, 'Minimum salary cannot be negative');
        });

        it('passes publication validation when all required fields and constraints are satisfied', () => {
            const validJob = {
                title: 'Senior Java Architect',
                department: 'Engineering',
                location: 'Bengaluru, India',
                description: 'Lead engineering architectures for our high-throughput distributed platform.',
                openingsCount: 3,
                displaySalary: true,
                salaryMin: 2500000,
                salaryMax: 3500000
            };
            const result = validateJobForm(validJob, true);
            assert.equal(result.isValid, true);
            assert.deepEqual(result.errors, {});
        });
    });

    describe('2. Conditional Section Rules & Visibility Evaluator', () => {

        function evaluateConditionalRules(formData) {
            return {
                showRemoteEligibility: formData.workMode === 'Remote',
                showSalaryFields: !!formData.displaySalary,
                showContractDuration: formData.employmentType === 'Contract'
            };
        }

        it('shows remote eligibility section only when work mode is Remote', () => {
            const onSite = evaluateConditionalRules({ workMode: 'On-site', displaySalary: false, employmentType: 'Full-time' });
            assert.equal(onSite.showRemoteEligibility, false);

            const remote = evaluateConditionalRules({ workMode: 'Remote', displaySalary: false, employmentType: 'Full-time' });
            assert.equal(remote.showRemoteEligibility, true);
        });

        it('reveals salary min/max fields when displaySalary is toggled true', () => {
            const hidden = evaluateConditionalRules({ displaySalary: false });
            assert.equal(hidden.showSalaryFields, false);

            const visible = evaluateConditionalRules({ displaySalary: true });
            assert.equal(visible.showSalaryFields, true);
        });

        it('reveals contract duration when employment type is Contract', () => {
            const fullTime = evaluateConditionalRules({ employmentType: 'Full-time' });
            assert.equal(fullTime.showContractDuration, false);

            const contract = evaluateConditionalRules({ employmentType: 'Contract' });
            assert.equal(contract.showContractDuration, true);
        });
    });

    describe('3. Local Draft Storage & Crash Restoration Simulation', () => {

        const mockLocalStorage = {
            store: {},
            getItem(key) { return this.store[key] || null; },
            setItem(key, val) { this.store[key] = String(val); },
            removeItem(key) { delete this.store[key]; },
            clear() { this.store = {}; }
        };

        it('persists and restores snapshot state across navigation/browser refresh', () => {
            const draftKey = 'hyrr_job_draft_snapshot_10';
            const snapshot = {
                draftId: 5001,
                formData: {
                    title: 'Work In Progress Senior Dev',
                    department: 'Engineering',
                    salaryMin: 1800000
                },
                timestamp: Date.now()
            };

            mockLocalStorage.setItem(draftKey, JSON.stringify(snapshot));

            const retrievedRaw = mockLocalStorage.getItem(draftKey);
            assert.ok(retrievedRaw);

            const restored = JSON.parse(retrievedRaw);
            assert.equal(restored.draftId, 5001);
            assert.equal(restored.formData.title, 'Work In Progress Senior Dev');
            assert.equal(restored.formData.salaryMin, 1800000);
        });
    });

    describe('4. Frontend API Adapter Module 05 Integration', () => {

        it('saveDraft invokes POST /api/v1/jobs/manage/draft', async () => {
            let interceptedUrl = null;
            let interceptedBody = null;

            globalThis.fetch = async (url, opts) => {
                interceptedUrl = url;
                interceptedBody = JSON.parse(opts.body);
                return {
                    ok: true,
                    status: 201,
                    headers: new Headers({ 'content-type': 'application/json' }),
                    json: async () => ({
                        success: true,
                        message: 'Job draft saved successfully',
                        data: { id: 701, title: interceptedBody.title, status: 'DRAFT' }
                    })
                };
            };

            const res = await jobsAdapter.saveDraft({
                companyId: 20,
                title: 'Partial Draft'
            });

            assert.ok(interceptedUrl.includes('/api/v1/jobs/manage/draft'));
            assert.equal(interceptedBody.title, 'Partial Draft');
            assert.equal(res.data.id, 701);
            assert.equal(res.data.status, 'DRAFT');
        });

        it('updateDraft invokes PUT /api/v1/jobs/manage/draft/{id}', async () => {
            let interceptedUrl = null;
            let interceptedMethod = null;

            globalThis.fetch = async (url, opts) => {
                interceptedUrl = url;
                interceptedMethod = opts.method;
                return {
                    ok: true,
                    status: 200,
                    headers: new Headers({ 'content-type': 'application/json' }),
                    json: async () => ({
                        success: true,
                        data: { id: 702, title: 'Updated Draft', status: 'DRAFT' }
                    })
                };
            };

            const res = await jobsAdapter.updateDraft(702, { title: 'Updated Draft' });
            assert.ok(interceptedUrl.includes('/api/v1/jobs/manage/draft/702'));
            assert.equal(interceptedMethod, 'PUT');
            assert.equal(res.data.id, 702);
        });

        it('publishJob invokes POST /api/v1/jobs/manage/{id}/publish', async () => {
            let interceptedUrl = null;

            globalThis.fetch = async (url, opts) => {
                interceptedUrl = url;
                return {
                    ok: true,
                    status: 200,
                    headers: new Headers({ 'content-type': 'application/json' }),
                    json: async () => ({
                        success: true,
                        data: { id: 703, status: 'ACTIVE' }
                    })
                };
            };

            const res = await jobsAdapter.publishJob(703, 10);
            assert.ok(interceptedUrl.includes('/api/v1/jobs/manage/703/publish'));
            assert.ok(interceptedUrl.includes('companyId=10'));
            assert.equal(res.data.status, 'ACTIVE');
        });

        it('getJobFormConfig invokes GET /api/v1/jobs/manage/form-config', async () => {
            let interceptedUrl = null;

            globalThis.fetch = async (url) => {
                interceptedUrl = url;
                return {
                    ok: true,
                    status: 200,
                    headers: new Headers({ 'content-type': 'application/json' }),
                    json: async () => ({
                        success: true,
                        data: {
                            version: '1.0.0',
                            sections: [
                                { sectionKey: 'overview', title: 'Job Overview' },
                                { sectionKey: 'description', title: 'Job Description' },
                                { sectionKey: 'location', title: 'Location & Work Arrangement' },
                                { sectionKey: 'compensation', title: 'Compensation' },
                                { sectionKey: 'experience', title: 'Experience & Qualifications' },
                                { sectionKey: 'application', title: 'Application Configuration' },
                                { sectionKey: 'review', title: 'Review & Save' }
                            ]
                        }
                    })
                };
            };

            const res = await jobsAdapter.getJobFormConfig();
            assert.ok(interceptedUrl.includes('/api/v1/jobs/manage/form-config'));
            assert.equal(res.data.sections.length, 7);
        });

        it('duplicateJob invokes POST /api/v1/jobs/manage/{id}/duplicate with optional companyId', async () => {
            let interceptedUrl = null;
            let interceptedMethod = null;

            globalThis.fetch = async (url, opts) => {
                interceptedUrl = url;
                interceptedMethod = opts.method;
                return {
                    ok: true,
                    status: 201,
                    headers: new Headers({ 'content-type': 'application/json' }),
                    json: async () => ({
                        success: true,
                        data: { id: 801, title: 'Duplicated Job (Copy)', status: 'DRAFT' }
                    })
                };
            };

            const res = await jobsAdapter.duplicateJob(705, { companyId: 10 });
            assert.ok(interceptedUrl.includes('/api/v1/jobs/manage/705/duplicate'));
            assert.ok(interceptedUrl.includes('companyId=10'));
            assert.equal(interceptedMethod, 'POST');
            assert.equal(res.data.id, 801);
            assert.equal(res.data.status, 'DRAFT');
        });
    });
});
