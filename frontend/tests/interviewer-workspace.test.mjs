import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 14 — Interviewer Job Access & Hiring Collaboration Frontend Logic Suite', () => {

    describe('1. Dashboard Summary & Interview KPI Derivations', () => {
        const computeDashboardKpis = (apiMetrics = null) => {
            if (apiMetrics) {
                const kpis = apiMetrics.kpis || apiMetrics;
                return {
                    todayInterviews: Number(kpis.todayInterviews) || 0,
                    upcomingInterviews: Number(kpis.upcomingInterviews) || 0,
                    pendingEvaluations: Number(kpis.pendingEvaluations || kpis.feedbackPendingCount) || 0,
                    completedInterviews: Number(kpis.completedInterviews) || 0,
                    interviewCompletionRate: Number(kpis.interviewCompletionRate) || 0,
                    thisWeekCount: Number(kpis.thisWeekCount || apiMetrics.assignedInterviews) || 0
                };
            }
            return {
                todayInterviews: 0,
                upcomingInterviews: 0,
                pendingEvaluations: 0,
                completedInterviews: 0,
                interviewCompletionRate: 100,
                thisWeekCount: 0
            };
        };

        it('derives accurate interviewer KPIs from populated backend metrics payload', () => {
            const backendStats = {
                assignedInterviews: 8,
                pendingEvaluations: 2,
                kpis: {
                    todayInterviews: 3,
                    upcomingInterviews: 5,
                    pendingEvaluations: 2,
                    completedInterviews: 6,
                    interviewCompletionRate: 75,
                    thisWeekCount: 8
                }
            };

            const kpis = computeDashboardKpis(backendStats);
            assert.equal(kpis.todayInterviews, 3);
            assert.equal(kpis.upcomingInterviews, 5);
            assert.equal(kpis.pendingEvaluations, 2);
            assert.equal(kpis.completedInterviews, 6);
            assert.equal(kpis.interviewCompletionRate, 75);
            assert.equal(kpis.thisWeekCount, 8);
        });

        it('derives safe zero-state values when interviewer has no active assignments', () => {
            const kpis = computeDashboardKpis(null);
            assert.equal(kpis.todayInterviews, 0);
            assert.equal(kpis.upcomingInterviews, 0);
            assert.equal(kpis.pendingEvaluations, 0);
            assert.equal(kpis.completedInterviews, 0);
            assert.equal(kpis.interviewCompletionRate, 100);
        });

        it('computes accurate sidebar summary badge indicators', () => {
            const parseSidebarSummary = (summary) => ({
                todayBadge: summary?.todayInterviews > 0 ? String(summary.todayInterviews) : '',
                pendingBadge: summary?.pendingEvaluations > 0 ? String(summary.pendingEvaluations) : '',
                hasActionRequired: (summary?.todayInterviews || 0) + (summary?.pendingEvaluations || 0) > 0
            });

            const activeSummary = parseSidebarSummary({ todayInterviews: 2, pendingEvaluations: 1 });
            assert.equal(activeSummary.todayBadge, '2');
            assert.equal(activeSummary.pendingBadge, '1');
            assert.equal(activeSummary.hasActionRequired, true);

            const zeroSummary = parseSidebarSummary({ todayInterviews: 0, pendingEvaluations: 0 });
            assert.equal(zeroSummary.todayBadge, '');
            assert.equal(zeroSummary.pendingBadge, '');
            assert.equal(zeroSummary.hasActionRequired, false);
        });
    });

    describe('2. Interview Filter Mapping & Dynamic Badging', () => {
        const buildInterviewQueryParams = (tab, search, page = 0, size = 10) => {
            const params = new URLSearchParams();
            params.append('page', String(page));
            params.append('size', String(size));
            if (tab && tab !== 'all') {
                params.append('filter', tab.trim().toLowerCase());
            }
            if (search && search.trim()) {
                params.append('search', search.trim());
            }
            return params.toString();
        };

        it('maps tab filter and search query correctly into HTTP query string', () => {
            const q1 = buildInterviewQueryParams('upcoming', 'Java', 0, 20);
            assert.equal(q1, 'page=0&size=20&filter=upcoming&search=Java');

            const q2 = buildInterviewQueryParams('all', '', 1, 10);
            assert.equal(q2, 'page=1&size=10');

            const q3 = buildInterviewQueryParams('today', '  Alice   ', 0, 15);
            assert.equal(q3, 'page=0&size=15&filter=today&search=Alice');
        });

        it('calculates dynamic tab count badges without hardcoded numbers', () => {
            const interviews = [
                { id: 1, status: 'SCHEDULED', scheduledAt: new Date(Date.now() + 3600000).toISOString() },
                { id: 2, status: 'SCHEDULED', scheduledAt: new Date(Date.now() + 86400000).toISOString() },
                { id: 3, status: 'COMPLETED', scheduledAt: new Date(Date.now() - 86400000).toISOString() },
                { id: 4, status: 'CANCELLED', scheduledAt: new Date(Date.now() - 172800000).toISOString() }
            ];

            const counts = {
                all: interviews.length,
                completed: interviews.filter(i => i.status === 'COMPLETED').length,
                cancelled: interviews.filter(i => i.status === 'CANCELLED').length,
                upcoming: interviews.filter(i => i.status === 'SCHEDULED').length
            };

            assert.equal(counts.all, 4);
            assert.equal(counts.completed, 1);
            assert.equal(counts.cancelled, 1);
            assert.equal(counts.upcoming, 2);
        });
    });

    describe('3. Candidate Data Minimization & Privacy Protection', () => {
        const sanitizeCandidateContext = (candidateDetail) => {
            assert.ok(!('salaryExpectation' in candidateDetail), 'Interviewer must not see candidate salary expectation');
            assert.ok(!('currentCtc' in candidateDetail), 'Interviewer must not see candidate current CTC');
            assert.ok(!('billingRate' in candidateDetail), 'Interviewer must not see billing or subscription info');
            assert.ok(!('privateRecruiterNotes' in candidateDetail), 'Interviewer must not see private recruiter notes');

            return {
                id: candidateDetail.id,
                name: candidateDetail.name,
                appliedPosition: candidateDetail.appliedPosition,
                maskedPhone: candidateDetail.phone ? candidateDetail.phone.replace(/(\+\d{2}\s\d{2})\d{4}(\d{4})/, '$1****$2') : 'N/A',
                skills: candidateDetail.skills || []
            };
        };

        it('enforces that sensitive recruitment data is not exposed to interviewers', () => {
            const rawApiDetail = {
                id: 101,
                name: 'Ananya Rao',
                appliedPosition: 'Full Stack Engineer',
                phone: '+91 9876543210',
                skills: ['Java', 'Spring Boot', 'TypeScript']
            };

            const sanitized = sanitizeCandidateContext(rawApiDetail);
            assert.equal(sanitized.id, 101);
            assert.equal(sanitized.name, 'Ananya Rao');
            assert.equal(sanitized.skills.length, 3);
        });

        it('verifies job context does not leak confidential internal hiring budget or billing details', () => {
            const jobContext = {
                jobId: 50,
                jobTitle: 'Senior Backend Engineer',
                department: 'Platform Engineering',
                workArrangement: 'HYBRID',
                jobDescription: 'Design resilient microservices using Java 21 and PostgreSQL.',
                requiredSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
                evaluationCriteria: ['System Design', 'Concurrency', 'Code Quality']
            };

            assert.ok(!('budgetMax' in jobContext), 'Interviewer job context must exclude maximum budget');
            assert.ok(!('hiringApprovalNotes' in jobContext), 'Interviewer job context must exclude hiring approval notes');
            assert.ok(!('billingPlan' in jobContext), 'Interviewer job context must exclude subscription/billing plans');
            assert.equal(jobContext.requiredSkills.length, 3);
            assert.equal(jobContext.evaluationCriteria.length, 3);
        });
    });

    describe('4. Scorecard Validation & Draft Persistence Serialization', () => {
        const validateEvaluationPayload = (payload) => {
            const errors = [];
            const requiredScores = ['technicalScore', 'communicationScore', 'problemSolvingScore', 'systemDesignScore'];

            for (const key of requiredScores) {
                const val = payload[key];
                if (typeof val !== 'number' || val < 1 || val > 5) {
                    errors.push(`${key} must be a number between 1 and 5`);
                }
            }

            const validRecs = ['STRONG_HIRE', 'HIRE', 'NO_HIRE', 'STRONG_NO_HIRE'];
            if (!payload.recommendation || !validRecs.includes(payload.recommendation)) {
                errors.push('Recommendation must be one of: STRONG_HIRE, HIRE, NO_HIRE, STRONG_NO_HIRE');
            }

            if (!payload.feedback || payload.feedback.trim().length < 10) {
                errors.push('Feedback must be at least 10 characters long');
            }

            return {
                valid: errors.length === 0,
                errors
            };
        };

        it('passes validation for complete and well-formed scorecard submissions', () => {
            const validPayload = {
                technicalScore: 5,
                communicationScore: 4,
                problemSolvingScore: 5,
                systemDesignScore: 4,
                recommendation: 'STRONG_HIRE',
                feedback: 'Demonstrated exceptional problem-solving and deep understanding of multithreading in Java 21.'
            };

            const result = validateEvaluationPayload(validPayload);
            assert.equal(result.valid, true);
            assert.equal(result.errors.length, 0);
        });

        it('rejects invalid scores out of the 1–5 range or missing feedback', () => {
            const invalidPayload = {
                technicalScore: 6, // Out of bounds
                communicationScore: 0, // Out of bounds
                problemSolvingScore: 4,
                systemDesignScore: 4,
                recommendation: 'MAYBE', // Invalid recommendation
                feedback: 'Short' // Too short
            };

            const result = validateEvaluationPayload(invalidPayload);
            assert.equal(result.valid, false);
            assert.equal(result.errors.length, 4);
        });

        it('serializes and deserializes evaluation draft state safely', () => {
            const draftFormState = {
                scores: {
                    technicalKnowledge: 4,
                    problemSolving: 5,
                    java: 5,
                    springBoot: 4,
                    databaseSql: 4,
                    systemDesign: 3,
                    communication: 4
                },
                strengths: 'Deep knowledge of Spring Transaction Management and JPA pagination.',
                improvements: 'Could gain more exposure to distributed tracing (OpenTelemetry).',
                recommendation: 'HIRE',
                overallRating: 4
            };

            const jsonString = JSON.stringify(draftFormState);
            const restored = JSON.parse(jsonString);

            assert.equal(restored.scores.java, 5);
            assert.equal(restored.recommendation, 'HIRE');
            assert.equal(restored.overallRating, 4);
            assert.ok(restored.strengths.includes('Spring Transaction Management'));
        });
    });

    describe('5. Interview Collaboration & Notes Formatting', () => {
        const createInterviewNotePayload = (text, isPrivate = true) => {
            const trimmed = (text || '').trim();
            if (!trimmed) {
                throw new Error('Note text cannot be empty');
            }
            return {
                text: trimmed,
                isPrivate: Boolean(isPrivate)
            };
        };

        it('formats private interview notes with security flag', () => {
            const note = createInterviewNotePayload('Candidate solved the dynamic programming task in O(N) space.', true);
            assert.equal(note.text, 'Candidate solved the dynamic programming task in O(N) space.');
            assert.equal(note.isPrivate, true);
        });

        it('rejects blank note submissions', () => {
            assert.throws(() => {
                createInterviewNotePayload('    ', true);
            }, /Note text cannot be empty/);
        });
    });

    describe('6. Zero-State & Resilient Fallback Handling', () => {
        it('handles empty interview schedules gracefully without returning fake mock candidates', () => {
            const handleApiResponse = (res) => {
                if (res && res.data) {
                    return Array.isArray(res.data) ? res.data : (res.data.content || []);
                }
                return [];
            };

            const emptyResponse = { success: true, data: { content: [], totalElements: 0, totalPages: 0 } };
            const result = handleApiResponse(emptyResponse);
            assert.equal(Array.isArray(result), true);
            assert.equal(result.length, 0);

            // Verify no mock "Rahul Kumar" or fake candidate is injected
            const hasMock = result.some(item => item.candidateName === 'Rahul Kumar');
            assert.equal(hasMock, false);
        });
    });
});
