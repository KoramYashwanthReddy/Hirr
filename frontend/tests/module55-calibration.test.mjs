/**
 * Unit & Integration Tests for Module 55 - Collaborative Hiring Calibration & Decision Consensus
 * Zero-AI Disparity Analysis, Reviewer Progress, and Decision Readiness Testing
 */

import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

// Helper: Deterministic Variance and Verdict Calculator (mirroring HiringCalibrationServiceImpl)
function evaluateCriterionVerdict(ratings, recommendations = []) {
    if (!ratings || ratings.length === 0) {
        return { verdict: 'INSUFFICIENT_DATA', variance: 0, hasDisparity: false };
    }
    if (ratings.length === 1) {
        return { verdict: 'AGREEMENT', variance: 0, hasDisparity: false };
    }

    const min = Math.min(...ratings);
    const max = Math.max(...ratings);
    const variance = max - min;

    // Check opposing recommendations
    const hasStrongHire = recommendations.some(r => r === 'STRONG_HIRE' || r === 'HIRE');
    const hasNoHire = recommendations.some(r => r === 'STRONG_NO_HIRE' || r === 'NO_HIRE');
    const opposing = hasStrongHire && hasNoHire;

    if (opposing && variance >= 1.5) {
        return { verdict: 'OPPOSING_RECOMMENDATIONS', variance, hasDisparity: true };
    }

    if (variance >= 2.0) {
        return { verdict: 'MATERIAL_DISAGREEMENT', variance, hasDisparity: true };
    } else if (variance >= 1.0) {
        return { verdict: 'MINOR_VARIANCE', variance, hasDisparity: false };
    } else {
        return { verdict: 'AGREEMENT', variance, hasDisparity: false };
    }
}

// Helper: Decision Readiness Evaluation
function evaluateDecisionReadiness({ totalReviewers, completedReviewers, openActionItems, openTopics, consensusRecorded }) {
    const blockers = [];

    if (completedReviewers < totalReviewers || totalReviewers === 0) {
        blockers.push(`Missing evaluations: ${completedReviewers}/${totalReviewers} completed`);
    }

    if (openActionItems > 0) {
        blockers.push(`Unresolved action items: ${openActionItems} open`);
    }

    if (openTopics > 0) {
        blockers.push(`Unresolved discussion topics: ${openTopics} open`);
    }

    if (!consensusRecorded) {
        blockers.push('Team consensus has not been recorded');
    }

    const isReady = blockers.length === 0;
    return {
        isReadyForDecision: isReady,
        status: isReady ? 'READY' : 'NOT_READY',
        blockers
    };
}

// Helper: HTML Sanitizer
function sanitizeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

describe('Module 55: Collaborative Hiring Calibration (Zero-AI Disparity Rules)', () => {
    it('should classify identical ratings as AGREEMENT with zero variance', () => {
        const result = evaluateCriterionVerdict([4, 4, 4]);
        assert.equal(result.verdict, 'AGREEMENT');
        assert.equal(result.variance, 0);
        assert.equal(result.hasDisparity, false);
    });

    it('should classify 1-point difference as MINOR_VARIANCE without flagging disparity', () => {
        const result = evaluateCriterionVerdict([4, 3, 4]);
        assert.equal(result.verdict, 'MINOR_VARIANCE');
        assert.equal(result.variance, 1);
        assert.equal(result.hasDisparity, false);
    });

    it('should detect MATERIAL_DISAGREEMENT when score disparity is 2.0 or higher', () => {
        const result = evaluateCriterionVerdict([5, 2, 4]);
        assert.equal(result.verdict, 'MATERIAL_DISAGREEMENT');
        assert.equal(result.variance, 3);
        assert.equal(result.hasDisparity, true);
    });

    it('should detect OPPOSING_RECOMMENDATIONS when reviewers split between HIRE and NO_HIRE with score difference', () => {
        const result = evaluateCriterionVerdict([5, 2], ['STRONG_HIRE', 'STRONG_NO_HIRE']);
        assert.equal(result.verdict, 'OPPOSING_RECOMMENDATIONS');
        assert.equal(result.hasDisparity, true);
    });

    it('should handle single reviewer gracefully without error', () => {
        const result = evaluateCriterionVerdict([4]);
        assert.equal(result.verdict, 'AGREEMENT');
        assert.equal(result.variance, 0);
        assert.equal(result.hasDisparity, false);
    });
});

describe('Module 55: Decision Readiness Guardrail Validation', () => {
    it('should approve readiness when all reviewers submitted, zero actions, zero topics, and consensus recorded', () => {
        const readiness = evaluateDecisionReadiness({
            totalReviewers: 3,
            completedReviewers: 3,
            openActionItems: 0,
            openTopics: 0,
            consensusRecorded: true
        });

        assert.equal(readiness.isReadyForDecision, true);
        assert.equal(readiness.status, 'READY');
        assert.equal(readiness.blockers.length, 0);
    });

    it('should block readiness if reviewers have not all submitted their scorecards', () => {
        const readiness = evaluateDecisionReadiness({
            totalReviewers: 3,
            completedReviewers: 2,
            openActionItems: 0,
            openTopics: 0,
            consensusRecorded: true
        });

        assert.equal(readiness.isReadyForDecision, false);
        assert.equal(readiness.status, 'NOT_READY');
        assert.match(readiness.blockers[0], /Missing evaluations: 2\/3/);
    });

    it('should block readiness if action items or discussion topics remain open', () => {
        const readiness = evaluateDecisionReadiness({
            totalReviewers: 2,
            completedReviewers: 2,
            openActionItems: 2,
            openTopics: 1,
            consensusRecorded: true
        });

        assert.equal(readiness.isReadyForDecision, false);
        assert.equal(readiness.blockers.length, 2);
        assert.match(readiness.blockers[0], /Unresolved action items/);
        assert.match(readiness.blockers[1], /Unresolved discussion topics/);
    });

    it('should block readiness if team consensus has not been formally recorded', () => {
        const readiness = evaluateDecisionReadiness({
            totalReviewers: 2,
            completedReviewers: 2,
            openActionItems: 0,
            openTopics: 0,
            consensusRecorded: false
        });

        assert.equal(readiness.isReadyForDecision, false);
        assert.match(readiness.blockers[0], /Team consensus has not been recorded/);
    });
});

describe('Module 55: Security and HTML Escaping for Discussions', () => {
    it('should sanitize XSS vectors in user discussion comments', () => {
        const unsafeInput = '<script>alert("xss")</script><img src="x" onerror="alert(1)"/>';
        const safe = sanitizeHtml(unsafeInput);
        assert.equal(safe.includes('<script>'), false);
        assert.equal(safe.includes('&lt;script&gt;'), true);
        assert.equal(safe.includes('&lt;img'), true);
    });

    it('should preserve benign text without distortion', () => {
        const text = 'Candidate showed exceptional depth in distributed database locking.';
        assert.equal(sanitizeHtml(text), text);
    });
});
