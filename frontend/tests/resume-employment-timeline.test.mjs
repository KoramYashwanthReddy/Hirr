import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 11 — Employment Timeline, Duration & Experience Intelligence Frontend Test Suite', () => {

    describe('1. Candidate Resume Timeline API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeTimeline sends GET request and retrieves timeline intelligence profile', async () => {
            const mockTimelineProfile = {
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                status: 'COMPLETE',
                grossDurationMonths: 48,
                grossDurationDisplay: '4 yrs',
                distinctDurationMonths: 42,
                distinctDurationDisplay: '3 yrs 6 mos',
                rolesCount: 3,
                overlapsCount: 1,
                gapsCount: 1,
                excludedRolesCount: 0,
                roles: [
                    {
                        recordId: 'role-1',
                        companyName: 'Alpha Tech',
                        jobTitle: 'Senior Software Engineer',
                        rawDateRange: 'Jan 2020 - Dec 2021',
                        durationMonths: 23,
                        durationDisplay: '1 yr 11 mos',
                        status: 'CALCULATED',
                        isCurrent: false
                    },
                    {
                        recordId: 'role-2',
                        companyName: 'Beta Corp',
                        jobTitle: 'Lead Architect',
                        rawDateRange: 'Jun 2021 - Present',
                        durationMonths: 24,
                        durationDisplay: '2 yrs',
                        status: 'CALCULATED',
                        isCurrent: true
                    }
                ],
                overlaps: [
                    {
                        roleAId: 'role-1',
                        roleBId: 'role-2',
                        companyA: 'Alpha Tech',
                        companyB: 'Beta Corp',
                        overlapMonths: 6,
                        durationDisplay: '6 mos',
                        explanation: 'Concurrent employment (6 mos) between Senior Software Engineer at Alpha Tech and Lead Architect at Beta Corp'
                    }
                ],
                gaps: [],
                excludedRoles: [],
                warnings: []
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/timeline');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockTimelineProfile
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeTimeline(101);

            assert.strictEqual(result.grossDurationMonths, 48);
            assert.strictEqual(result.distinctDurationMonths, 42);
            assert.strictEqual(result.distinctDurationDisplay, '3 yrs 6 mos');
            assert.strictEqual(result.rolesCount, 3);
            assert.strictEqual(result.overlapsCount, 1);
            assert.strictEqual(result.overlaps[0].overlapMonths, 6);
        });

        it('getResumeVersionTimeline sends GET request for specific version', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/timeline');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            resumeVersionId: 12,
                            distinctDurationDisplay: '5 yrs',
                            rolesCount: 4
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionTimeline(101, 2);

            assert.strictEqual(result.resumeVersionId, 12);
            assert.strictEqual(result.distinctDurationDisplay, '5 yrs');
            assert.strictEqual(result.rolesCount, 4);
        });

        it('calculateResumeTimeline sends POST request and receives recalculated profile', async () => {
            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/timeline/calculate');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: {
                            status: 'COMPLETE',
                            distinctDurationDisplay: '2 yrs 4 mos',
                            overlapsCount: 0,
                            gapsCount: 1
                        }
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.calculateResumeTimeline(101);

            assert.strictEqual(result.status, 'COMPLETE');
            assert.strictEqual(result.distinctDurationDisplay, '2 yrs 4 mos');
            assert.strictEqual(result.gapsCount, 1);
        });

        it('handles API errors gracefully when timeline request fails', async () => {
            globalThis.fetch = async () => ({
                ok: false,
                status: 404,
                json: async () => ({
                    message: 'Timeline not calculated for this resume'
                })
            });

            const api = new ResumeUploadApi('http://localhost:8080');
            await assert.rejects(
                () => api.getResumeTimeline(999),
                /Timeline not calculated/
            );
        });
    });

    describe('2. Employment Timeline DOM Rendering & Visualizations', () => {

        it('renders empty state when no timeline data is available', () => {
            const controller = new ResumeUploadController();
            const container = { innerHTML: '' };

            controller.renderExtractedTimeline(null, container);

            assert.ok(container.innerHTML.includes('No employment timeline has been calculated'));
        });

        it('renders summary KPI cards, overlaps, and chronological roles with duration badges', () => {
            const controller = new ResumeUploadController();
            const container = { innerHTML: '' };

            const mockData = {
                status: 'COMPLETE',
                grossDurationMonths: 36,
                grossDurationDisplay: '3 yrs',
                distinctDurationMonths: 30,
                distinctDurationDisplay: '2 yrs 6 mos',
                rolesCount: 2,
                overlapsCount: 1,
                gapsCount: 0,
                excludedRolesCount: 0,
                roles: [
                    {
                        recordId: 'r1',
                        jobTitle: 'Backend Engineer',
                        companyName: 'Fintech Solutions',
                        rawDateRange: '01/2020 - 12/2021',
                        durationDisplay: '1 yr 11 mos',
                        status: 'CALCULATED',
                        isCurrent: false
                    },
                    {
                        recordId: 'r2',
                        jobTitle: 'Senior Consultant',
                        companyName: 'Cloud Consulting',
                        rawDateRange: '06/2021 - 12/2022',
                        durationDisplay: '1 yr 6 mos',
                        status: 'CALCULATED',
                        isCurrent: false
                    }
                ],
                overlaps: [
                    {
                        roleAId: 'r1',
                        roleBId: 'r2',
                        titleA: 'Backend Engineer',
                        companyA: 'Fintech Solutions',
                        titleB: 'Senior Consultant',
                        companyB: 'Cloud Consulting',
                        overlapMonths: 6,
                        durationDisplay: '6 mos',
                        explanation: 'Concurrent employment (6 mos) between Backend Engineer at Fintech Solutions and Senior Consultant at Cloud Consulting'
                    }
                ],
                gaps: [],
                excludedRoles: []
            };

            controller.renderExtractedTimeline(mockData, container);

            // Verify Summary KPIs
            assert.ok(container.innerHTML.includes('Distinct Coverage'));
            assert.ok(container.innerHTML.includes('2 yrs 6 mos'));
            assert.ok(container.innerHTML.includes('Gross Experience'));
            assert.ok(container.innerHTML.includes('3 yrs'));

            // Verify Overlap Panel
            assert.ok(container.innerHTML.includes('ru-timeline-overlap-panel'));
            assert.ok(container.innerHTML.includes('Concurrent: Backend Engineer'));
            assert.ok(container.innerHTML.includes('6 mos'));

            // Verify Chronological Role Cards
            assert.ok(container.innerHTML.includes('Fintech Solutions'));
            assert.ok(container.innerHTML.includes('Backend Engineer'));
            assert.ok(container.innerHTML.includes('Exact Duration'));
            assert.ok(container.innerHTML.includes('Cloud Consulting'));
            assert.ok(container.innerHTML.includes('Senior Consultant'));

            // Verify Methodology Statement
            assert.ok(container.innerHTML.includes('Calculation Methodology'));
            assert.ok(container.innerHTML.includes('[startDate, endDate)'));
        });

        it('renders timeline gap callouts correctly between disjoint employment intervals', () => {
            const controller = new ResumeUploadController();
            const container = { innerHTML: '' };

            const mockData = {
                status: 'COMPLETE',
                grossDurationMonths: 24,
                grossDurationDisplay: '2 yrs',
                distinctDurationMonths: 24,
                distinctDurationDisplay: '2 yrs',
                rolesCount: 2,
                overlapsCount: 0,
                gapsCount: 1,
                excludedRolesCount: 0,
                roles: [
                    {
                        recordId: 'role-early',
                        jobTitle: 'Junior Developer',
                        companyName: 'First Job Inc',
                        rawDateRange: 'Jan 2019 - Dec 2019',
                        durationDisplay: '11 mos',
                        status: 'CALCULATED',
                        isCurrent: false
                    },
                    {
                        recordId: 'role-late',
                        jobTitle: 'Mid-Level Engineer',
                        companyName: 'Second Job Corp',
                        rawDateRange: 'Jul 2020 - Jul 2021',
                        durationDisplay: '1 yr',
                        status: 'CALCULATED',
                        isCurrent: false
                    }
                ],
                overlaps: [],
                gaps: [
                    {
                        prevRoleRecordId: 'role-early',
                        nextRoleRecordId: 'role-late',
                        prevCompany: 'First Job Inc',
                        nextCompany: 'Second Job Corp',
                        gapStart: '2019-12-01',
                        gapEnd: '2020-07-01',
                        gapMonths: 7,
                        durationDisplay: '7 mos',
                        explanation: 'Timeline gap of 7 mos between First Job Inc and Second Job Corp'
                    }
                ],
                excludedRoles: []
            };

            controller.renderExtractedTimeline(mockData, container);

            assert.ok(container.innerHTML.includes('ru-timeline-gap-panel'));
            assert.ok(container.innerHTML.includes('Timeline Gap: 7 mos'));
            assert.ok(container.innerHTML.includes('between First Job Inc and Second Job Corp'));
        });

        it('renders excluded roles with warning messages when dates are invalid or missing', () => {
            const controller = new ResumeUploadController();
            const container = { innerHTML: '' };

            const mockData = {
                status: 'PARTIAL',
                grossDurationMonths: 12,
                grossDurationDisplay: '1 yr',
                distinctDurationMonths: 12,
                distinctDurationDisplay: '1 yr',
                rolesCount: 2,
                overlapsCount: 0,
                gapsCount: 0,
                excludedRolesCount: 1,
                roles: [
                    {
                        recordId: 'valid-1',
                        jobTitle: 'Software Engineer',
                        companyName: 'Solid Tech',
                        rawDateRange: 'Jan 2022 - Jan 2023',
                        durationDisplay: '1 yr',
                        status: 'CALCULATED'
                    }
                ],
                overlaps: [],
                gaps: [],
                excludedRoles: [
                    {
                        recordId: 'invalid-1',
                        jobTitle: 'Intern',
                        companyName: 'Startup Undated',
                        rawDateRange: 'Summer',
                        status: 'MISSING_DATE'
                    }
                ]
            };

            controller.renderExtractedTimeline(mockData, container);

            assert.ok(container.innerHTML.includes('Excluded Roles (1)'));
            assert.ok(container.innerHTML.includes('Startup Undated'));
            assert.ok(container.innerHTML.includes('MISSING_DATE'));
            assert.ok(container.innerHTML.includes('Excluded from timeline calculations'));
        });
    });
});

