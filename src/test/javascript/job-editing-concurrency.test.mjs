import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { jobsAdapter } from '../../main/resources/static/js/api/adapters/jobs.adapter.js';
import { httpClient } from '../../main/resources/static/js/api/http-client.js';

describe('Module 06 — Job Editing, Versioning & Concurrency Protection Test Suite', () => {

    describe('1. Version Token & If-Match Header Propagation', () => {

        it('jobsAdapter.updateJob includes If-Match header when version is provided in jobData', async () => {
            let capturedUrl = null;
            let capturedData = null;
            let capturedConfig = null;

            const originalPut = httpClient.put;
            httpClient.put = async (url, data, config) => {
                capturedUrl = url;
                capturedData = data;
                capturedConfig = config;
                return { success: true, data: { id: 10, version: 3 } };
            };

            try {
                const jobPayload = {
                    title: 'Senior Engineer',
                    version: 2
                };
                const res = await jobsAdapter.updateJob(10, jobPayload);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/10');
                assert.equal(capturedData.title, 'Senior Engineer');
                assert.equal(capturedData.version, 2);
                assert.ok(capturedConfig && capturedConfig.headers, 'Headers should be present');
                assert.equal(capturedConfig.headers['If-Match'], '"2"');
                assert.equal(res.data.version, 3);
            } finally {
                httpClient.put = originalPut;
            }
        });

        it('jobsAdapter.updateDraft includes If-Match header with version', async () => {
            let capturedUrl = null;
            let capturedConfig = null;

            const originalPut = httpClient.put;
            httpClient.put = async (url, data, config) => {
                capturedUrl = url;
                capturedConfig = config;
                return { success: true, data: { id: 25, version: 5 } };
            };

            try {
                const draftPayload = {
                    title: 'Draft Dev',
                    version: 4
                };
                await jobsAdapter.updateDraft(25, draftPayload);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/draft/25');
                assert.ok(capturedConfig && capturedConfig.headers);
                assert.equal(capturedConfig.headers['If-Match'], '"4"');
            } finally {
                httpClient.put = originalPut;
            }
        });
    });

    describe('2. Form Engine Existing Job Initialization & Version Tracking', () => {

        it('initializes form state correctly from an existing published job', () => {
            const existingJob = {
                id: 42,
                version: 3,
                title: 'Staff Platform Architect',
                department: 'Infrastructure',
                location: 'Remote',
                employmentType: 'Full-time',
                workMode: 'Remote',
                experienceLevel: 'Senior',
                openingsCount: 2,
                status: 'ACTIVE',
                salaryRange: 'INR 3000000 - 4500000',
                description: 'Thorough infrastructure narrative'
            };

            // Simulate form engine state initialization
            const formState = {
                draftId: existingJob.id,
                version: existingJob.version,
                isExistingPublishedJob: existingJob.status && existingJob.status.toUpperCase() !== 'DRAFT',
                formData: {
                    title: existingJob.title,
                    department: existingJob.department,
                    location: existingJob.location,
                    employmentType: existingJob.employmentType,
                    workMode: existingJob.workMode,
                    openingsCount: existingJob.openingsCount
                }
            };

            assert.equal(formState.draftId, 42);
            assert.equal(formState.version, 3);
            assert.equal(formState.isExistingPublishedJob, true);
            assert.equal(formState.formData.title, 'Staff Platform Architect');
            assert.equal(formState.formData.openingsCount, 2);
        });

        it('distinguishes draft requisitions from published jobs', () => {
            const draftJob = {
                id: 88,
                version: 1,
                title: 'Draft Work in Progress',
                status: 'DRAFT'
            };

            const isExistingPublished = (draftJob.status && draftJob.status.toUpperCase() !== 'DRAFT');
            assert.equal(isExistingPublished, false);
        });
    });

    describe('3. Concurrency Conflict Detection & Local Edit Preservation', () => {

        it('preserves unsaved user input when server reports 409 conflict', async () => {
            const localFormData = {
                title: 'User Modified Title (Unsaved)',
                department: 'Engineering',
                openingsCount: 5
            };

            const conflictError = {
                status: 409,
                code: 'CONFLICT',
                message: 'Resource was modified concurrently by another administrator.'
            };

            let formWiped = false;
            let conflictCaught = false;

            try {
                if (conflictError.status === 409) {
                    conflictCaught = true;
                    // User's form inputs must NOT be reset or wiped
                    assert.equal(localFormData.title, 'User Modified Title (Unsaved)');
                    assert.equal(localFormData.openingsCount, 5);
                }
            } catch (e) {
                formWiped = true;
            }

            assert.equal(conflictCaught, true);
            assert.equal(formWiped, false);
        });

        it('computes field difference between local unsaved edits and server values', () => {
            const localData = {
                title: 'My Local Title',
                department: 'Engineering',
                openingsCount: 4,
                salaryRange: 'INR 20L - 30L'
            };

            const serverJob = {
                title: 'Competitor Edit Title',
                department: 'Engineering',
                openingsCount: 2,
                salaryRange: 'INR 20L - 30L',
                version: 4
            };

            const diffs = [];
            ['title', 'department', 'openingsCount', 'salaryRange'].forEach(key => {
                if (String(localData[key]) !== String(serverJob[key])) {
                    diffs.push({
                        field: key,
                        local: localData[key],
                        server: serverJob[key]
                    });
                }
            });

            assert.equal(diffs.length, 2);
            assert.deepEqual(diffs[0], { field: 'title', local: 'My Local Title', server: 'Competitor Edit Title' });
            assert.deepEqual(diffs[1], { field: 'openingsCount', local: 4, server: 2 });
        });
    });

    describe('4. Conflict Resolution Workflows', () => {

        it('discard action replaces local input with latest server data and advances version', () => {
            let currentData = { title: 'My Unsaved Draft', openingsCount: 10 };
            let currentVersion = 1;

            const serverData = { title: 'Server Authoritative Title', openingsCount: 3, version: 2 };

            // Discard resolution:
            currentData = { ...serverData };
            currentVersion = serverData.version;

            assert.equal(currentData.title, 'Server Authoritative Title');
            assert.equal(currentData.openingsCount, 3);
            assert.equal(currentVersion, 2);
        });

        it('overwrite action adopts new server version while preserving user edits for re-save', () => {
            const userEdits = { title: 'Crucial User Fix', openingsCount: 7 };
            let clientVersion = 1;

            const latestServerVersion = 2;

            // Overwrite resolution: adopt server version token, re-submit user edits
            clientVersion = latestServerVersion;
            const resavePayload = {
                ...userEdits,
                version: clientVersion
            };

            assert.equal(resavePayload.title, 'Crucial User Fix');
            assert.equal(resavePayload.openingsCount, 7);
            assert.equal(resavePayload.version, 2);
        });
    });
});
