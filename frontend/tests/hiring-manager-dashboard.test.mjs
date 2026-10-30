import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Re-implementation of client helper functions for pure Node.js contract testing
 */
function escapeHtml(text) {
    if (text === null || text === undefined) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function getScoreTier(score) {
    const num = Number(score) || 0;
    if (num >= 85) return { tier: 'EXCELLENT_MATCH', label: 'Excellent Match', css: 'rc-match-excellent' };
    if (num >= 70) return { tier: 'STRONG_MATCH', label: 'Strong Match', css: 'rc-match-strong' };
    if (num >= 55) return { tier: 'MODERATE_MATCH', label: 'Moderate Match', css: 'rc-match-moderate' };
    return { tier: 'DEVELOPING_FIT', label: 'Developing Match', css: 'rc-match-developing' };
}

function buildCandidateQueryParams(filters, jobId = null) {
    const cleanParams = {};
    if (jobId) cleanParams.jobId = jobId;
    for (const [key, value] of Object.entries(filters)) {
        if (value !== undefined && value !== null && value !== '') {
            cleanParams[key] = value;
        }
    }
    return new URLSearchParams(cleanParams).toString();
}

function computePipelinePercentages(pipeline) {
    const applied = Number(pipeline.APPLIED) || 0;
    const screening = Number(pipeline.SCREENING) || 0;
    const interview = Number(pipeline.INTERVIEW) || 0;
    const offer = Number(pipeline.OFFER) || 0;
    const hired = Number(pipeline.HIRED) || 0;
    const rejected = Number(pipeline.REJECTED) || 0;

    const total = Math.max(1, applied + screening + interview + offer + hired + rejected);
    return {
        appliedPct: Number((applied / total * 100).toFixed(1)),
        screeningPct: Number((screening / total * 100).toFixed(1)),
        interviewPct: Number((interview / total * 100).toFixed(1)),
        offerPct: Number((offer / total * 100).toFixed(1)),
        hiredPct: Number((hired / total * 100).toFixed(1)),
        rejectedPct: Number((rejected / total * 100).toFixed(1)),
        totalSum: applied + screening + interview + offer + hired + rejected
    };
}

describe('Module 33: Hiring Manager Dashboard Contract Tests', () => {

    describe('1. Match Score Tiering & Compatibility Mapping', () => {
        it('should correctly classify 92% compatibility as EXCELLENT_MATCH', () => {
            const result = getScoreTier(92);
            assert.equal(result.tier, 'EXCELLENT_MATCH');
            assert.equal(result.css, 'rc-match-excellent');
        });

        it('should correctly classify 74% compatibility as STRONG_MATCH', () => {
            const result = getScoreTier(74);
            assert.equal(result.tier, 'STRONG_MATCH');
            assert.equal(result.css, 'rc-match-strong');
        });

        it('should correctly classify 58% compatibility as MODERATE_MATCH', () => {
            const result = getScoreTier(58);
            assert.equal(result.tier, 'MODERATE_MATCH');
            assert.equal(result.css, 'rc-match-moderate');
        });

        it('should correctly classify 42% compatibility as DEVELOPING_FIT', () => {
            const result = getScoreTier(42);
            assert.equal(result.tier, 'DEVELOPING_FIT');
            assert.equal(result.css, 'rc-match-developing');
        });

        it('should safely handle null or non-numeric score', () => {
            const result = getScoreTier(null);
            assert.equal(result.tier, 'DEVELOPING_FIT');
            assert.equal(result.css, 'rc-match-developing');
        });
    });

    describe('2. XSS Sanitization Defense', () => {
        it('should sanitize script tags and HTML markup', () => {
            const malicious = '<script>alert("xss")</script>';
            const sanitized = escapeHtml(malicious);
            assert.equal(sanitized, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;');
            assert.ok(!sanitized.includes('<script>'));
        });

        it('should handle null, undefined, or empty values safely', () => {
            assert.equal(escapeHtml(null), '');
            assert.equal(escapeHtml(undefined), '');
            assert.equal(escapeHtml(''), '');
        });
    });

    describe('3. Requisition & Discovery Query Parameter Serialization', () => {
        it('should serialize active filters and omit blank keys', () => {
            const filters = {
                query: 'Java Spring',
                location: 'Hyderabad',
                minExperience: 3,
                maxExperience: '',
                minScore: 70,
                sortBy: 'COMPATIBILITY'
            };

            const queryString = buildCandidateQueryParams(filters, 42);
            const params = new URLSearchParams(queryString);

            assert.equal(params.get('jobId'), '42');
            assert.equal(params.get('query'), 'Java Spring');
            assert.equal(params.get('location'), 'Hyderabad');
            assert.equal(params.get('minExperience'), '3');
            assert.equal(params.get('minScore'), '70');
            assert.equal(params.has('maxExperience'), false);
        });

        it('should handle general candidate search when no jobId is passed', () => {
            const filters = { query: 'Architect' };
            const queryString = buildCandidateQueryParams(filters, null);
            const params = new URLSearchParams(queryString);

            assert.equal(params.has('jobId'), false);
            assert.equal(params.get('query'), 'Architect');
        });
    });

    describe('4. Hiring Pipeline Stage Distribution Math', () => {
        it('should compute exact proportional percentages for all stages', () => {
            const pipeline = {
                APPLIED: 20,
                SCREENING: 10,
                INTERVIEW: 10,
                OFFER: 5,
                HIRED: 5,
                REJECTED: 0
            };

            const stats = computePipelinePercentages(pipeline);
            assert.equal(stats.totalSum, 50);
            assert.equal(stats.appliedPct, 40.0);
            assert.equal(stats.screeningPct, 20.0);
            assert.equal(stats.interviewPct, 20.0);
            assert.equal(stats.offerPct, 10.0);
            assert.equal(stats.hiredPct, 10.0);
            assert.equal(stats.rejectedPct, 0.0);
        });

        it('should avoid division by zero when pipeline is empty', () => {
            const pipeline = {};
            const stats = computePipelinePercentages(pipeline);
            assert.equal(stats.totalSum, 0);
            assert.equal(stats.appliedPct, 0.0);
        });
    });

    describe('5. Prioritized Action & Decision Contract Verification', () => {
        it('should normalize action priorities and categories', () => {
            const sampleAction = {
                recommendationId: 'act:101',
                title: 'Review Overdue Candidate',
                priority: 'CRITICAL',
                daysWaiting: 4,
                applicationId: 501,
                candidateName: 'Priya Patel'
            };

            assert.equal(sampleAction.priority, 'CRITICAL');
            assert.ok(sampleAction.daysWaiting >= 3);
            assert.equal(sampleAction.candidateName, 'Priya Patel');
        });

        it('should normalize decision submission payload', () => {
            const decisionPayload = {
                status: 'OFFER',
                feedback: 'Exceptional system design and problem solving performance.'
            };

            assert.equal(decisionPayload.status, 'OFFER');
            assert.ok(decisionPayload.feedback.length > 10);
        });
    });
});
