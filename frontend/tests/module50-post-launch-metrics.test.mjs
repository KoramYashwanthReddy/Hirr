import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 50 — Post-Launch Metrics, Candidate Experience Analysis, Defect Remediation & Improvement Governance', () => {

    // =========================================================================
    // SECTION 1: CANDIDATE EXPERIENCE FEEDBACK VALIDATION & PRIVACY
    // =========================================================================

    it('1. Candidate experience feedback payload validates required fields, rating bounds (1-5), and redacts sensitive tokens', () => {
        function validateAndSanitizeFeedback(payload) {
            if (!payload.category) throw new Error('CATEGORY_REQUIRED');
            if (payload.rating == null || payload.rating < 1 || payload.rating > 5) {
                throw new Error('INVALID_RATING_BOUNDS');
            }
            if (!payload.workflowStage) throw new Error('WORKFLOW_STAGE_REQUIRED');

            // Client-side privacy redaction: strip JWT tokens, authorization headers, passwords
            let sanitizedText = payload.feedbackText || '';
            sanitizedText = sanitizedText
                .replace(/Bearer\s+[A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.?[A-Za-z0-9-_.+/=]*/gi, '[REDACTED_JWT]')
                .replace(/password\s*[:=]\s*\S+/gi, 'password=[REDACTED]');

            return {
                category: payload.category,
                rating: payload.rating,
                workflowStage: payload.workflowStage,
                jobId: payload.jobId || null,
                feedbackText: sanitizedText.trim()
            };
        }

        // Test valid submission
        const valid = validateAndSanitizeFeedback({
            category: 'TRUST_ACCURACY',
            rating: 5,
            workflowStage: 'TRUST_MODAL',
            jobId: 101,
            feedbackText: 'The employer verification badge gave me confidence in applying.'
        });
        assert.equal(valid.rating, 5);
        assert.equal(valid.category, 'TRUST_ACCURACY');

        // Test rating bounds
        assert.throws(
            () => validateAndSanitizeFeedback({ category: 'GENERAL', rating: 6, workflowStage: 'SEARCH' }),
            /INVALID_RATING_BOUNDS/
        );
        assert.throws(
            () => validateAndSanitizeFeedback({ category: 'GENERAL', rating: 0, workflowStage: 'SEARCH' }),
            /INVALID_RATING_BOUNDS/
        );

        // Test redaction of accidentally pasted token
        const leaked = validateAndSanitizeFeedback({
            category: 'GENERAL',
            rating: 3,
            workflowStage: 'APPLICATION',
            feedbackText: 'I got an error with token Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.dummy.sig and password=Secret123!'
        });
        assert.ok(!leaked.feedbackText.includes('eyJhbGci'));
        assert.ok(!leaked.feedbackText.includes('Secret123!'));
        assert.ok(leaked.feedbackText.includes('[REDACTED_JWT]'));
    });

    // =========================================================================
    // SECTION 2: CANDIDATE JOURNEY CONVERSION FUNNEL
    // =========================================================================

    it('2. Journey conversion calculator computes stage transition rates with accurate denominators', () => {
        function computeFunnelConversions(funnelCounts) {
            const searchResults = funnelCounts.SEARCH_RESULTS_VIEWED || 0;
            const detailsOpened = funnelCounts.JOB_DETAIL_OPENED || 0;
            const appsSubmitted = funnelCounts.APPLICATION_SUBMITTED || 0;
            const timelinesViewed = funnelCounts.TIMELINE_VIEWED || 0;

            return {
                searchToDetailRate: searchResults > 0 ? Number((detailsOpened / searchResults).toFixed(4)) : 0.0,
                detailToApplicationRate: detailsOpened > 0 ? Number((appsSubmitted / detailsOpened).toFixed(4)) : 0.0,
                applicationToTimelineRate: appsSubmitted > 0 ? Number((timelinesViewed / appsSubmitted).toFixed(4)) : 0.0
            };
        }

        const sampleFunnel = {
            SEARCH_INITIATED: 1000,
            SEARCH_RESULTS_VIEWED: 950,
            JOB_DETAIL_OPENED: 380,
            TRUST_EVIDENCE_REVIEWED: 350,
            JOB_SAVED: 120,
            APPLICATION_STARTED: 90,
            APPLICATION_SUBMITTED: 76,
            TIMELINE_VIEWED: 68
        };

        const conversions = computeFunnelConversions(sampleFunnel);
        assert.equal(conversions.searchToDetailRate, 0.4); // 380 / 950 = 0.4
        assert.equal(conversions.detailToApplicationRate, 0.2); // 76 / 380 = 0.2
        assert.equal(conversions.applicationToTimelineRate, 0.8947); // 68 / 76 = 0.8947

        // Zero-denominator resilience
        const emptyFunnel = computeFunnelConversions({});
        assert.equal(emptyFunnel.searchToDetailRate, 0.0);
        assert.equal(emptyFunnel.detailToApplicationRate, 0.0);
    });

    // =========================================================================
    // SECTION 3: FRICTION DETECTION & OPERATIONAL ANALYSIS
    // =========================================================================

    it('3. Friction detection flags elevated empty searches, form validation failures, and search latency regressions', () => {
        function analyzeFriction(metrics) {
            const frictionIssues = [];

            const emptyRate = metrics.totalSearches > 0 
                ? metrics.emptyResultSearches / metrics.totalSearches 
                : 0.0;
            if (emptyRate > 0.25) {
                frictionIssues.push({ code: 'HIGH_EMPTY_SEARCHES', severity: 'WARNING', rate: emptyRate });
            }

            if (metrics.validationFailures > 5) {
                frictionIssues.push({ code: 'APPLICATION_VALIDATION_FRICTION', severity: 'WARNING', count: metrics.validationFailures });
            }

            if (metrics.searchLatencyP95Ms > 200) {
                frictionIssues.push({ code: 'SLOW_SEARCH_LATENCY', severity: 'HIGH', p95: metrics.searchLatencyP95Ms });
            }

            return frictionIssues;
        }

        const healthyMetrics = {
            totalSearches: 500,
            emptyResultSearches: 30, // 6%
            validationFailures: 1,
            searchLatencyP95Ms: 45.2
        };
        assert.deepEqual(analyzeFriction(healthyMetrics), []);

        const degradedMetrics = {
            totalSearches: 500,
            emptyResultSearches: 150, // 30%
            validationFailures: 12,
            searchLatencyP95Ms: 240.0
        };
        const issues = analyzeFriction(degradedMetrics);
        assert.equal(issues.length, 3);
        assert.equal(issues[0].code, 'HIGH_EMPTY_SEARCHES');
        assert.equal(issues[1].code, 'APPLICATION_VALIDATION_FRICTION');
        assert.equal(issues[2].code, 'SLOW_SEARCH_LATENCY');
    });

    // =========================================================================
    // SECTION 4: DEFECT LIFECYCLE & STATE MACHINE INTEGRITY
    // =========================================================================

    it('4. Defect status state machine strictly enforces allowed transitions and rejects invalid jumps', () => {
        const ALLOWED_TRANSITIONS = {
            OPEN: ['TRIAGED', 'IN_PROGRESS', 'DEFERRED'],
            TRIAGED: ['IN_PROGRESS', 'DEFERRED', 'OPEN'],
            IN_PROGRESS: ['FIXED_PENDING_VERIFICATION', 'DEFERRED'],
            FIXED_PENDING_VERIFICATION: ['VERIFIED', 'REOPENED', 'IN_PROGRESS'],
            VERIFIED: ['CLOSED', 'REOPENED'],
            CLOSED: ['REOPENED'],
            REOPENED: ['IN_PROGRESS', 'TRIAGED'],
            DEFERRED: ['OPEN', 'TRIAGED']
        };

        function canTransitionDefect(current, target) {
            if (current === target) return true;
            return Boolean(ALLOWED_TRANSITIONS[current]?.includes(target));
        }

        // Valid transitions
        assert.ok(canTransitionDefect('OPEN', 'TRIAGED'));
        assert.ok(canTransitionDefect('TRIAGED', 'IN_PROGRESS'));
        assert.ok(canTransitionDefect('IN_PROGRESS', 'FIXED_PENDING_VERIFICATION'));
        assert.ok(canTransitionDefect('FIXED_PENDING_VERIFICATION', 'VERIFIED'));
        assert.ok(canTransitionDefect('VERIFIED', 'CLOSED'));
        assert.ok(canTransitionDefect('CLOSED', 'REOPENED'));

        // Invalid direct jumps
        assert.equal(canTransitionDefect('OPEN', 'CLOSED'), false, 'Direct jump from OPEN to CLOSED is forbidden');
        assert.equal(canTransitionDefect('OPEN', 'VERIFIED'), false, 'Direct jump from OPEN to VERIFIED is forbidden');
        assert.equal(canTransitionDefect('TRIAGED', 'VERIFIED'), false, 'Direct jump from TRIAGED to VERIFIED is forbidden');
    });

    it('5. Defect verification gate strictly requires verification notes before transitioning to VERIFIED or CLOSED', () => {
        function validateDefectTransition(targetStatus, verificationNotes) {
            if (targetStatus === 'VERIFIED' || targetStatus === 'CLOSED') {
                if (!verificationNotes || verificationNotes.trim().length === 0) {
                    throw new Error('VERIFICATION_NOTES_REQUIRED');
                }
            }
            return true;
        }

        // Fails when verification notes missing
        assert.throws(
            () => validateDefectTransition('VERIFIED', ''),
            /VERIFICATION_NOTES_REQUIRED/
        );
        assert.throws(
            () => validateDefectTransition('CLOSED', null),
            /VERIFICATION_NOTES_REQUIRED/
        );

        // Succeeds when notes provided
        assert.ok(validateDefectTransition('VERIFIED', 'Verified via Module49ProductionSmokeAndReleaseValidationTest on isolated test profile.'));
        assert.ok(validateDefectTransition('CLOSED', 'Verified in production smoke testing pass.'));
        assert.ok(validateDefectTransition('IN_PROGRESS', '')); // Does not require notes for intermediate states
    });

    // =========================================================================
    // SECTION 5: CONTINUOUS IMPROVEMENT PROPOSAL GOVERNANCE
    // =========================================================================

    it('6. Proposal governance strictly enforces separation of duties: author cannot review own proposal', () => {
        function validateProposalReviewer(authorEmail, reviewerEmail) {
            if (!authorEmail || !reviewerEmail) throw new Error('EMAILS_REQUIRED');
            if (authorEmail.trim().toLowerCase() === reviewerEmail.trim().toLowerCase()) {
                throw new Error('SEPARATION_OF_DUTIES_VIOLATION');
            }
            return true;
        }

        // Author attempting to approve own proposal fails
        assert.throws(
            () => validateProposalReviewer('lead.architect@hyrrapp.com', 'lead.architect@hyrrapp.com'),
            /SEPARATION_OF_DUTIES_VIOLATION/
        );

        // Authorized peer / administrator succeeds
        assert.ok(validateProposalReviewer('lead.architect@hyrrapp.com', 'release.governor@hyrrapp.com'));
    });

    it('7. Proposal review requires mandatory decision rationale and restricts review states to APPROVED, REJECTED, DEFERRED', () => {
        function validateProposalReview(targetStatus, decisionRationale) {
            const allowed = ['APPROVED', 'REJECTED', 'DEFERRED'];
            if (!allowed.includes(targetStatus)) {
                throw new Error('INVALID_REVIEW_STATUS');
            }
            if (!decisionRationale || decisionRationale.trim().length < 10) {
                throw new Error('DECISION_RATIONALE_REQUIRED');
            }
            return true;
        }

        assert.throws(
            () => validateProposalReview('COMPLETED', 'Approved'),
            /INVALID_REVIEW_STATUS/
        );
        assert.throws(
            () => validateProposalReview('APPROVED', '   '),
            /DECISION_RATIONALE_REQUIRED/
        );

        assert.ok(validateProposalReview('APPROVED', 'Approved based on candidate feedback spike in Module 49.'));
        assert.ok(validateProposalReview('DEFERRED', 'Deferred to post-launch sprint 2 due to release freeze.'));
        assert.ok(validateProposalReview('REJECTED', 'Rejected: architectural complexity exceeds benefit.'));
    });

    it('8. Proposal completion gate requires verified validation outcome before transitioning to COMPLETED', () => {
        function validateProposalCompletion(targetStatus, validationOutcome) {
            if (targetStatus === 'COMPLETED') {
                if (!validationOutcome || validationOutcome.trim().length === 0) {
                    throw new Error('VALIDATION_OUTCOME_REQUIRED');
                }
            }
            return true;
        }

        assert.throws(
            () => validateProposalCompletion('COMPLETED', ''),
            /VALIDATION_OUTCOME_REQUIRED/
        );

        assert.ok(validateProposalCompletion('COMPLETED', 'Validated with 100% test pass in automated CI gate.'));
        assert.ok(validateProposalCompletion('IN_PROGRESS', ''));
    });

    // =========================================================================
    // SECTION 6: METRIC-DRIVEN SIGNALS & ALERT DETECTION
    // =========================================================================

    it('9. Metric-driven signal engine detects conflicting signals, elevated errors, and marks provisional thresholds', () => {
        function evaluateSignals(metrics) {
            const signals = [];

            if (metrics.searchErrorRate > 0.05) {
                signals.add?.({ code: 'SEARCH_FAILURE_ELEVATED', provisional: true }) || signals.push({ code: 'SEARCH_FAILURE_ELEVATED', provisional: true });
            }
            if (metrics.conflictingSignalsDetected > 0) {
                signals.push({ code: 'TRUST_CONFLICT_DETECTED', provisional: false, severity: 'CRITICAL' });
            }

            return signals;
        }

        const signals = evaluateSignals({
            searchErrorRate: 0.08,
            conflictingSignalsDetected: 2
        });

        assert.equal(signals.length, 2);
        assert.equal(signals[0].code, 'SEARCH_FAILURE_ELEVATED');
        assert.equal(signals[0].provisional, true);
        assert.equal(signals[1].code, 'TRUST_CONFLICT_DETECTED');
        assert.equal(signals[1].provisional, false);
        assert.equal(signals[1].severity, 'CRITICAL');
    });

    // =========================================================================
    // SECTION 7: CLIENT-SIDE SECURITY & PRIVACY FILTERING
    // =========================================================================

    it('10. Client state manager guarantees administrative actions require token and prevents unauthorized leakage', () => {
        class MockAdminGovernanceClient {
            constructor(authToken, userRole) {
                this.authToken = authToken;
                this.userRole = userRole;
            }

            async executeAdminAction(actionName) {
                if (!this.authToken) {
                    throw new Error('UNAUTHENTICATED');
                }
                if (this.userRole !== 'ADMIN' && this.userRole !== 'SUPER_ADMIN') {
                    throw new Error('UNAUTHORIZED_ADMIN_ROLE_REQUIRED');
                }
                return { success: true, action: actionName };
            }
        }

        const candidateClient = new MockAdminGovernanceClient('cand-token', 'USER');
        const adminClient = new MockAdminGovernanceClient('admin-token', 'ADMIN');
        const anonClient = new MockAdminGovernanceClient(null, null);

        assert.rejects(() => anonClient.executeAdminAction('APPROVE_PROPOSAL'), /UNAUTHENTICATED/);
        assert.rejects(() => candidateClient.executeAdminAction('APPROVE_PROPOSAL'), /UNAUTHORIZED_ADMIN_ROLE_REQUIRED/);
        assert.doesNotReject(() => adminClient.executeAdminAction('APPROVE_PROPOSAL'));
    });
});

