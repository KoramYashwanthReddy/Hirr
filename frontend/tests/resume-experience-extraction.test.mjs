import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { ResumeUploadController } from '../app/user/resume-upload/resume-upload.js';
import { ResumeUploadApi } from '../app/user/resume-upload/resume-upload.api.js';

describe('Module 08 — Employment History & Career Record Extraction Frontend Test Suite', () => {

    describe('1. Experience Extraction API Client (ResumeUploadApi)', () => {
        let originalFetch;

        beforeEach(() => {
            originalFetch = globalThis.fetch;
        });

        it('getResumeExperience sends GET request and retrieves experience extraction payload', async () => {
            const mockExperience = {
                id: 1,
                resumeVersionId: 10,
                documentId: 101,
                candidateId: 5,
                recordsCount: 2,
                status: 'COMPLETED',
                statusDisplay: 'Employment history extracted successfully',
                records: [
                    {
                        companyName: 'Acme Corporation',
                        jobTitle: 'Senior Software Engineer',
                        startDate: '2021-03',
                        endDate: null,
                        isCurrent: true,
                        rawDateRange: 'March 2021 - Present',
                        location: 'San Francisco, CA',
                        locationType: 'HYBRID',
                        locationTypeDisplay: 'Hybrid',
                        employmentType: 'FULL_TIME',
                        employmentTypeDisplay: 'Full-time',
                        description: 'Lead distributed systems development.',
                        responsibilities: ['Architected microservices', 'Mentored junior developers'],
                        achievements: ['Reduced latency by 45% using Redis cache cluster'],
                        sourceSection: 'EXPERIENCE',
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete'
                    },
                    {
                        companyName: 'Beta Tech Inc.',
                        jobTitle: 'Software Engineer',
                        startDate: '2018-06',
                        endDate: '2021-02',
                        isCurrent: false,
                        rawDateRange: 'June 2018 - February 2021',
                        location: 'San Jose, CA',
                        locationType: 'ON_SITE',
                        locationTypeDisplay: 'On-site',
                        employmentType: 'FULL_TIME',
                        employmentTypeDisplay: 'Full-time',
                        responsibilities: ['Maintained Spring Boot APIs'],
                        achievements: ['Increased test coverage to 92%'],
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete'
                    }
                ],
                warnings: [],
                durationMs: 45
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/experience');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockExperience
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeExperience(101);
            assert.strictEqual(result.recordsCount, 2);
            assert.strictEqual(result.status, 'COMPLETED');
            assert.strictEqual(result.records[0].companyName, 'Acme Corporation');
            assert.strictEqual(result.records[0].jobTitle, 'Senior Software Engineer');
            assert.strictEqual(result.records[0].isCurrent, true);
            assert.strictEqual(result.records[0].achievements.length, 1);
            assert.strictEqual(result.records[1].companyName, 'Beta Tech Inc.');

            globalThis.fetch = originalFetch;
        });

        it('getResumeVersionExperience sends GET request for specific version number', async () => {
            const mockVersionExperience = {
                id: 2,
                resumeVersionId: 20,
                documentId: 101,
                recordsCount: 1,
                status: 'COMPLETED',
                records: [
                    {
                        companyName: 'Gamma Systems',
                        jobTitle: 'Lead Architect',
                        isCurrent: true,
                        completeness: 'COMPLETE'
                    }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/versions/2/experience');
                assert.strictEqual(options.method, 'GET');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockVersionExperience
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.getResumeVersionExperience(101, 2);
            assert.strictEqual(result.recordsCount, 1);
            assert.strictEqual(result.records[0].companyName, 'Gamma Systems');
            assert.strictEqual(result.records[0].jobTitle, 'Lead Architect');

            globalThis.fetch = originalFetch;
        });

        it('extractResumeExperience triggers POST request and returns extraction payload', async () => {
            const mockExtracted = {
                id: 3,
                status: 'COMPLETED_WITH_WARNINGS',
                recordsCount: 1,
                warnings: ['End date not specified for past role; marked ongoing or ambiguous'],
                records: [
                    {
                        companyName: 'Delta Cloud',
                        jobTitle: 'DevOps Engineer',
                        rawDateRange: '2020 - Present',
                        isCurrent: true
                    }
                ]
            };

            globalThis.fetch = async (url, options) => {
                assert.strictEqual(url, 'http://localhost:8080/api/v1/candidates/me/resumes/101/extract-experience');
                assert.strictEqual(options.method, 'POST');
                return {
                    ok: true,
                    status: 200,
                    json: async () => ({
                        success: true,
                        data: mockExtracted
                    })
                };
            };

            const api = new ResumeUploadApi('http://localhost:8080');
            const result = await api.extractResumeExperience(101);
            assert.strictEqual(result.status, 'COMPLETED_WITH_WARNINGS');
            assert.strictEqual(result.recordsCount, 1);
            assert.strictEqual(result.warnings.length, 1);

            globalThis.fetch = originalFetch;
        });
    });

    describe('2. Controller Experience UI State & Card Rendering', () => {
        it('initializes with currentExperienceData as null', () => {
            const controller = new ResumeUploadController({});
            assert.strictEqual(controller.currentExperienceData, null);
        });

        it('renderExtractedExperience produces placeholder when no records exist', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '' };
            controller.renderExtractedExperience(mockContainer);
            assert.match(mockContainer.innerHTML, /No employment history extracted yet/);
        });

        it('renderExtractedExperience renders experience cards with roles, dates, responsibilities, and achievements', () => {
            const controller = new ResumeUploadController({});
            controller.currentExperienceData = {
                recordsCount: 2,
                records: [
                    {
                        companyName: 'Google',
                        jobTitle: 'Staff Software Engineer',
                        startDate: '2022-01',
                        endDate: null,
                        isCurrent: true,
                        rawDateRange: 'Jan 2022 - Present',
                        location: 'Mountain View, CA',
                        locationType: 'HYBRID',
                        locationTypeDisplay: 'Hybrid',
                        employmentType: 'FULL_TIME',
                        employmentTypeDisplay: 'Full-Time',
                        description: 'Technical lead for core distributed backend services.',
                        responsibilities: [
                            'Directed a team of 12 engineers in re-architecting event streaming.',
                            'Designed high-throughput Kafka ingestion topology.'
                        ],
                        achievements: [
                            'Increased throughput by 140% and reduced p99 latency to under 15ms.',
                            'Saved $1.2M annually in compute costs through memory optimization.'
                        ],
                        sourceSection: 'EXPERIENCE',
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete',
                        warnings: []
                    },
                    {
                        companyName: 'Microsoft',
                        jobTitle: 'Senior Software Engineer',
                        startDate: '2019-03',
                        endDate: '2021-12',
                        isCurrent: false,
                        rawDateRange: 'Mar 2019 - Dec 2021',
                        location: 'Redmond, WA',
                        locationType: 'ON_SITE',
                        locationTypeDisplay: 'On-Site',
                        employmentType: 'FULL_TIME',
                        employmentTypeDisplay: 'Full-Time',
                        responsibilities: ['Developed cloud management microservices in Java 17.'],
                        achievements: [],
                        completeness: 'COMPLETE',
                        completenessDisplay: 'Complete',
                        warnings: ['Extracted from generic body text rather than recognized experience section']
                    }
                ]
            };

            const mockContainer = { innerHTML: '' };
            controller.renderExtractedExperience(mockContainer);

            assert.match(mockContainer.innerHTML, /Google/);
            assert.match(mockContainer.innerHTML, /Staff Software Engineer/);
            assert.match(mockContainer.innerHTML, /Jan 2022 - Present/);
            assert.match(mockContainer.innerHTML, /Active Role/);
            assert.match(mockContainer.innerHTML, /Mountain View, CA/);
            assert.match(mockContainer.innerHTML, /Hybrid/);
            assert.match(mockContainer.innerHTML, /Full-Time/);
            assert.match(mockContainer.innerHTML, /Directed a team of 12 engineers/);
            assert.match(mockContainer.innerHTML, /🏆 Increased throughput by 140%/);
            assert.match(mockContainer.innerHTML, /Saved \$1.2M annually/);

            assert.match(mockContainer.innerHTML, /Microsoft/);
            assert.match(mockContainer.innerHTML, /Senior Software Engineer/);
            assert.match(mockContainer.innerHTML, /Mar 2019 - Dec 2021/);
            assert.match(mockContainer.innerHTML, /Redmond, WA/);
            assert.match(mockContainer.innerHTML, /Extracted from generic body text/);
        });

        it('renderVersionsList displays Experience and Roles chips when available in version lineage', () => {
            const controller = new ResumeUploadController({});
            const mockContainer = { innerHTML: '', querySelectorAll: () => [] };

            const origGetEl = globalThis.document ? globalThis.document.getElementById : undefined;
            if (!globalThis.document) {
                globalThis.document = {
                    getElementById: (id) => id === 'ru-versions-list' ? mockContainer : null
                };
            }

            controller.renderVersionsList([
                {
                    versionNumber: 4,
                    isCurrent: true,
                    fileName: 'senior_eng_resume.pdf',
                    fileSize: 5120,
                    mimeType: 'application/pdf',
                    processingStatus: 'COMPLETED',
                    sectionsCount: 7,
                    contactStatus: 'COMPLETED',
                    experienceStatus: 'COMPLETED',
                    experienceRecordsCount: 3
                }
            ]);

            assert.match(mockContainer.innerHTML, /Experience: COMPLETED/);
            assert.match(mockContainer.innerHTML, /Roles: 3/);

            if (origGetEl) {
                globalThis.document.getElementById = origGetEl;
            } else {
                delete globalThis.document;
            }
        });
    });
});

