import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 35 — Save, Skip, Apply & Job Navigation Workflow Integration', () => {

    const jobsJsContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.js'), 'utf-8');
    const jobsApiContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.api.js'), 'utf-8');
    const jobCardRenderContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/job-card.render.js'), 'utf-8');
    const jobDetailJsContent = fs.readFileSync(path.resolve('frontend/app/user/job-detail/job-detail.js'), 'utf-8');
    const jobDetailApiContent = fs.readFileSync(path.resolve('frontend/app/user/job-detail/job-detail.api.js'), 'utf-8');
    const jobDetailRenderContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/job-detail/job-detail.render.js'), 'utf-8');
    const jobsHtmlContent = fs.readFileSync(path.resolve('frontend/app/user/jobs/jobs.html'), 'utf-8');

    it('Scenario 1: Save and Unsave Job Workflow with optimistic updates and total count synchronization', () => {
        // jobs.js must define window.saveJob with optimistic update and rollback
        assert.ok(jobsJsContent.includes('window.saveJob = async function'), 'Must define window.saveJob');
        assert.ok(jobsJsContent.includes('updateSaveButtonState'), 'Must update save button state visually');
        assert.ok(jobsJsContent.includes('jobsApi.saveJob(jobId)'), 'Must call backend jobsApi.saveJob');
        assert.ok(jobsJsContent.includes('jobsApi.unsaveJob(jobId)'), 'Must call backend jobsApi.unsaveJob');

        // job-card.render.js renders save/star button with counts and star icons
        assert.ok(jobCardRenderContent.includes('star-btn'), 'Job card must render star-btn');
        assert.ok(jobCardRenderContent.includes('star-icon'), 'Job card must render star-icon');
        assert.ok(jobCardRenderContent.includes('star-count'), 'Job card must render star-count');

        // job-detail.js has save button wiring
        assert.ok(jobDetailJsContent.includes("document.getElementById('btn-full-save')"), 'Must wire #btn-full-save on job detail');
        assert.ok(jobDetailJsContent.includes('updateSaveButtonVisuals'), 'Must update save button visuals on job detail');
    });

    it('Scenario 2: Skip / Dismiss Recommendation Action with Animated Removal and Undo Toast', () => {
        // jobs.js defines window.dismissJob
        assert.ok(jobsJsContent.includes('window.dismissJob = async function'), 'Must define window.dismissJob');
        assert.ok(jobsJsContent.includes('jobsApi.dismissRecommendation'), 'Must call dismissRecommendation API');
        assert.ok(jobsJsContent.includes('showDismissalUndoToast'), 'Must display dismissal undo toast');
        assert.ok(jobsJsContent.includes('jobsApi.restoreRecommendationDismissal'), 'Undo toast must call restoreRecommendationDismissal');
        const dismissalRequestIndex = jobsJsContent.indexOf('await jobsApi.dismissRecommendation');
        const dismissalAnimationIndex = jobsJsContent.indexOf("target.style.opacity = '0'", dismissalRequestIndex);
        assert.ok(dismissalRequestIndex >= 0 && dismissalAnimationIndex > dismissalRequestIndex,
            'Dismissal must persist before removing its card');
        assert.ok(jobsJsContent.includes('currentResultsAreRecommendations'), 'Dismissal suppression must be limited to recommendation results');

        // Job card renders dismiss button
        assert.ok(jobCardRenderContent.includes('dismiss-btn'), 'Job card must render dismiss-btn');
        assert.ok(jobCardRenderContent.includes('window.dismissJob'), 'Dismiss button must trigger window.dismissJob');
    });

    it('Scenario 3: Application Initiation, Submission and Immediate Applied Status Reflection', () => {
        // jobs.js defines window.applyJob opening standard application modal
        assert.ok(jobsJsContent.includes('window.applyJob = async function'), 'Must define window.applyJob');
        assert.ok(jobsJsContent.includes('openApplyJobModal'), 'Must integrate openApplyJobModal');
        assert.ok(jobsJsContent.includes('markAppliedOnUI'), 'Must immediately mark job applied on UI');

        // job-card.render.js displays Applied status pill when hasApplied is true
        assert.ok(jobCardRenderContent.includes('lk-applied-status-pill'), 'Job card must render .lk-applied-status-pill');
        assert.ok(jobCardRenderContent.includes('job.hasApplied'), 'Job card must inspect job.hasApplied');

        // job-detail.render.js renders disabled Applied button
        assert.ok(jobDetailRenderContent.includes('✓ Applied'), 'Job detail must render ✓ Applied when already applied');

        // job-detail.js updates button and displays link to My Applications on submission
        assert.ok(jobDetailJsContent.includes('btn-view-my-application'), 'Job detail must provide view my application button');
        assert.ok(jobDetailJsContent.includes('/app/user/applications/applications.html'), 'Must link to applications management page');
    });

    it('Scenario 4: Cross-Surface State Synchronization Event System', () => {
        // Event hyrr:job-state-changed dispatched on application or save/unsave
        assert.ok(jobDetailJsContent.includes('hyrr:job-state-changed'), 'job-detail.js must dispatch hyrr:job-state-changed');
        assert.ok(jobsJsContent.includes('hyrr:job-state-changed'), 'jobs.js must listen for hyrr:job-state-changed');
        assert.ok(jobsJsContent.includes("detail: { jobId: String(jobId), action: 'applied', status: 'APPLIED' }"),
            'Successful applications from search must update state on other job surfaces');
    });

    it('Scenario 5: Search Query State and Back Navigation Context Continuity', () => {
        // jobs.js preserves current search URL in sessionStorage
        assert.ok(jobsJsContent.includes("sessionStorage.setItem('hyrr_last_jobs_search_url', window.location.href)"),
            'Must persist active search URL to sessionStorage');

        // job-detail.js resolves returnUrl and respects sessionStorage
        assert.ok(jobDetailJsContent.includes('resolveReturnUrl'), 'job-detail.js must define resolveReturnUrl');
        assert.ok(jobDetailJsContent.includes("sessionStorage.getItem('hyrr_last_jobs_search_url')"),
            'resolveReturnUrl must read hyrr_last_jobs_search_url');
        assert.ok(jobDetailJsContent.includes('btn-back-to-jobs'), 'job-detail.js must wire #btn-back-to-jobs');
    });

    it('Scenario 6: Dedicated Saved Jobs View Integration in Candidate Workspace', () => {
        // jobs.html includes #saved-jobs-view container
        assert.ok(jobsHtmlContent.includes('id="saved-jobs-view"'), 'jobs.html must include #saved-jobs-view container');
        assert.ok(jobsHtmlContent.includes('window.showSavedJobsView()'), 'jobs.html must invoke window.showSavedJobsView()');

        // jobs.js defines window.showSavedJobsView and renderSavedJobsFeed
        assert.ok(jobsJsContent.includes('window.showSavedJobsView = function'), 'jobs.js must define window.showSavedJobsView');
        assert.ok(jobsJsContent.includes('renderSavedJobsFeed'), 'jobs.js must define renderSavedJobsFeed');
        assert.ok(jobsJsContent.includes('jobsApi.getSavedJobs'), 'renderSavedJobsFeed must fetch from jobsApi.getSavedJobs');
        assert.ok(!jobsJsContent.includes('using cache:'), 'Saved jobs must not be presented from a stale local-only fallback');
    });

    it('Scenario 7: Application preflight and employer screening questions use existing APIs', () => {
        assert.ok(jobDetailApiContent.includes('/api/v1/applications/jobs/${jobId}/eligibility'),
            'Application initiation must verify backend eligibility');
        assert.ok(jobDetailApiContent.includes('/api/v1/jobs/manage/${jobId}/screening-questions'),
            'Application initiation must load existing employer screening questions');
        assert.ok(jobDetailApiContent.includes('throw err'), 'Eligibility lookup failures must block application initiation');
        assert.ok(jobDetailJsContent.includes('Saved-job service is unavailable.'),
            'The job detail save control must not fake a successful save when the API is unavailable');
    });
});

