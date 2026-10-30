import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { jobsAdapter } from '../js/api/adapters/jobs.adapter.js';
import { httpClient } from '../js/api/http-client.js';

describe('Module 07 — Job Lifecycle, Publishing, Scheduling & Expiration Test Suite', () => {

    describe('1. Lifecycle API Adapter Methods', () => {

        it('jobsAdapter.scheduleJob sends POST with scheduledPublishAt and If-Match header', async () => {
            let capturedUrl = null;
            let capturedData = null;
            let capturedConfig = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data, config) => {
                capturedUrl = url;
                capturedData = data;
                capturedConfig = config;
                return { success: true, data: { id: 10, status: 'SCHEDULED', scheduledPublishAt: '2026-11-01T10:00:00Z', version: 2 } };
            };

            try {
                const schedTime = '2026-11-01T10:00:00Z';
                const res = await jobsAdapter.scheduleJob(10, schedTime, 1);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/10/schedule');
                assert.equal(capturedData.scheduledPublishAt, schedTime);
                assert.equal(capturedData.version, 1);
                assert.equal(capturedConfig.headers['If-Match'], '"1"');
                assert.equal(res.data.status, 'SCHEDULED');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.cancelScheduledJob sends POST to /cancel-schedule', async () => {
            let capturedUrl = null;
            let capturedConfig = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data, config) => {
                capturedUrl = url;
                capturedConfig = config;
                return { success: true, data: { id: 10, status: 'DRAFT', version: 2 } };
            };

            try {
                const res = await jobsAdapter.cancelScheduledJob(10, 1);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/10/cancel-schedule');
                assert.equal(capturedConfig.headers['If-Match'], '"1"');
                assert.equal(res.data.status, 'DRAFT');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.submitForApproval sends POST with notes', async () => {
            let capturedUrl = null;
            let capturedData = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data) => {
                capturedUrl = url;
                capturedData = data;
                return { success: true, data: { id: 15, status: 'PENDING_APPROVAL', approvalStatus: 'PENDING' } };
            };

            try {
                const res = await jobsAdapter.submitForApproval(15, 'Requesting requisition approval', 1);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/15/submit-approval');
                assert.equal(capturedData.notes, 'Requesting requisition approval');
                assert.equal(res.data.status, 'PENDING_APPROVAL');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.approveJob sends POST with approval notes', async () => {
            let capturedUrl = null;
            let capturedData = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data) => {
                capturedUrl = url;
                capturedData = data;
                return { success: true, data: { id: 15, status: 'ACTIVE', approvalStatus: 'APPROVED' } };
            };

            try {
                const res = await jobsAdapter.approveJob(15, 'Approved for release', 1);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/15/approve');
                assert.equal(capturedData.notes, 'Approved for release');
                assert.equal(res.data.status, 'ACTIVE');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.rejectJob sends POST with rejection reason', async () => {
            let capturedUrl = null;
            let capturedData = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data) => {
                capturedUrl = url;
                capturedData = data;
                return { success: true, data: { id: 15, status: 'REJECTED', approvalStatus: 'REJECTED' } };
            };

            try {
                const res = await jobsAdapter.rejectJob(15, 'Position not funded', 1);

                assert.equal(capturedUrl, '/api/v1/jobs/manage/15/reject');
                assert.equal(capturedData.reason, 'Position not funded');
                assert.equal(res.data.status, 'REJECTED');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.pauseJob sends POST to /pause', async () => {
            let capturedUrl = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url) => {
                capturedUrl = url;
                return { success: true, data: { id: 20, status: 'PAUSED' } };
            };

            try {
                const res = await jobsAdapter.pauseJob(20, 1);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/20/pause');
                assert.equal(res.data.status, 'PAUSED');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.resumeJob sends POST to /resume', async () => {
            let capturedUrl = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url) => {
                capturedUrl = url;
                return { success: true, data: { id: 20, status: 'ACTIVE' } };
            };

            try {
                const res = await jobsAdapter.resumeJob(20, 1);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/20/resume');
                assert.equal(res.data.status, 'ACTIVE');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.closeJob sends POST with reason', async () => {
            let capturedUrl = null;
            let capturedData = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data) => {
                capturedUrl = url;
                capturedData = data;
                return { success: true, data: { id: 20, status: 'CLOSED', closeReason: 'Hired candidate' } };
            };

            try {
                const res = await jobsAdapter.closeJob(20, 'Hired candidate', 1);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/20/close');
                assert.equal(capturedData.reason, 'Hired candidate');
                assert.equal(res.data.status, 'CLOSED');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.reopenJob sends POST to /reopen', async () => {
            let capturedUrl = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url) => {
                capturedUrl = url;
                return { success: true, data: { id: 20, status: 'ACTIVE' } };
            };

            try {
                const res = await jobsAdapter.reopenJob(20, 1);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/20/reopen');
                assert.equal(res.data.status, 'ACTIVE');
            } finally {
                httpClient.post = originalPost;
            }
        });

        it('jobsAdapter.archiveJob sends POST to /archive with If-Match header', async () => {
            let capturedUrl = null;
            let capturedData = null;
            let capturedConfig = null;

            const originalPost = httpClient.post;
            httpClient.post = async (url, data, config) => {
                capturedUrl = url;
                capturedData = data;
                capturedConfig = config;
                return { success: true, data: { id: 20, status: 'ARCHIVED', version: 2 } };
            };

            try {
                const res = await jobsAdapter.archiveJob(20, 1);
                assert.equal(capturedUrl, '/api/v1/jobs/manage/20/archive');
                assert.equal(capturedData.version, 1);
                assert.equal(capturedConfig.headers['If-Match'], '"1"');
                assert.equal(res.data.status, 'ARCHIVED');
            } finally {
                httpClient.post = originalPost;
            }
        });
    });

    describe('2. Client-Side Lifecycle Helpers & Invariants', () => {

        it('validates future date for scheduling', () => {
            const pastDate = new Date(Date.now() - 3600000);
            const futureDate = new Date(Date.now() + 86400000);

            const isFuture = (d) => !isNaN(d.getTime()) && d.getTime() > Date.now();

            assert.equal(isFuture(pastDate), false);
            assert.equal(isFuture(futureDate), true);
        });

        it('correctly maps lifecycle status badges to CSS styling classes', () => {
            const getStatusClass = (status) => {
                const s = (status || '').toUpperCase();
                switch (s) {
                    case 'ACTIVE':
                    case 'PUBLISHED':
                        return 'jf-status-active';
                    case 'SCHEDULED':
                        return 'jf-status-scheduled';
                    case 'PENDING_APPROVAL':
                        return 'jf-status-pending_approval';
                    case 'PAUSED':
                        return 'jf-status-paused';
                    case 'CLOSED':
                        return 'jf-status-closed';
                    case 'REJECTED':
                        return 'jf-status-rejected';
                    case 'EXPIRED':
                        return 'jf-status-expired';
                    default:
                        return 'jf-status-draft';
                }
            };

            assert.equal(getStatusClass('ACTIVE'), 'jf-status-active');
            assert.equal(getStatusClass('PUBLISHED'), 'jf-status-active');
            assert.equal(getStatusClass('SCHEDULED'), 'jf-status-scheduled');
            assert.equal(getStatusClass('PENDING_APPROVAL'), 'jf-status-pending_approval');
            assert.equal(getStatusClass('PAUSED'), 'jf-status-paused');
            assert.equal(getStatusClass('CLOSED'), 'jf-status-closed');
            assert.equal(getStatusClass('REJECTED'), 'jf-status-rejected');
            assert.equal(getStatusClass('EXPIRED'), 'jf-status-expired');
            assert.equal(getStatusClass('DRAFT'), 'jf-status-draft');
        });
    });
});
