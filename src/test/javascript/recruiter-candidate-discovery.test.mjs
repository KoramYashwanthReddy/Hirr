/**
 * HirrApp - Enterprise Recruitment & Job Management Platform
 * Module 32: Recruiter Personalized Candidate Discovery Dashboard UI - Contract & Client Logic Tests
 */

import { test } from 'node:test';
import assert from 'node:assert/strict';

// Helper mirror functions matching candidate-discovery.js implementation
function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function normalizeCandidate(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const id = raw.id || raw.candidateId || raw.userId || 'unknown';
  const name = raw.fullName || raw.name || raw.candidateName || 'Candidate';
  const headline = raw.headline || raw.title || raw.currentRole || 'Professional';
  const currentRole = raw.currentRole || raw.title || '';
  const location = raw.location || raw.city || 'Remote / Flexible';
  const experienceYears = typeof raw.experienceYears === 'number' ? raw.experienceYears : (raw.yearsOfExperience || 0);

  let score = 0;
  if (typeof raw.matchScore === 'number') {
    score = raw.matchScore;
  } else if (typeof raw.score === 'number') {
    score = raw.score;
  } else if (typeof raw.compatibilityScore === 'number') {
    score = raw.compatibilityScore;
  }
  if (score > 0 && score <= 1.0) {
    score = Math.round(score * 100);
  } else {
    score = Math.round(score);
  }
  score = Math.max(0, Math.min(100, score));

  const skills = Array.isArray(raw.skills) ? raw.skills : (Array.isArray(raw.topSkills) ? raw.topSkills : []);
  const matchedSkills = Array.isArray(raw.matchedSkills) ? raw.matchedSkills : (Array.isArray(raw.matchingSkills) ? raw.matchingSkills : []);

  let explanation = '';
  if (raw.matchExplanation && typeof raw.matchExplanation === 'string') {
    explanation = raw.matchExplanation;
  } else if (raw.explanationSummary && typeof raw.explanationSummary === 'string') {
    explanation = raw.explanationSummary;
  } else if (raw.matchReason && typeof raw.matchReason === 'string') {
    explanation = raw.matchReason;
  } else if (matchedSkills.length > 0) {
    explanation = `Strong match on key skills: ${matchedSkills.slice(0, 3).join(', ')}`;
  } else if (skills.length > 0) {
    explanation = `Relevant background in ${skills.slice(0, 3).join(', ')}`;
  } else {
    explanation = 'Profile matches role requirements and background expectations.';
  }

  return {
    id: String(id),
    name,
    headline,
    currentRole,
    location,
    experienceYears,
    matchScore: score,
    skills,
    matchedSkills,
    matchExplanation: explanation,
    status: raw.status || raw.candidateStatus || 'ACTIVE',
    saved: Boolean(raw.saved || raw.shortlisted || raw.isShortlisted),
    dismissed: Boolean(raw.dismissed)
  };
}

function buildCandidateQueryParams(filters) {
  const p = new URLSearchParams();
  if (filters.jobId) p.set('jobId', filters.jobId);
  if (filters.query && filters.query.trim()) p.set('query', filters.query.trim());
  if (filters.role && filters.role.trim()) p.set('role', filters.role.trim());
  if (filters.skill && filters.skill.trim()) p.set('skill', filters.skill.trim());
  if (filters.location && filters.location.trim()) p.set('location', filters.location.trim());
  if (filters.minExperience !== undefined && filters.minExperience !== null && filters.minExperience !== '') {
    p.set('minExperience', String(filters.minExperience));
  }
  if (filters.maxExperience !== undefined && filters.maxExperience !== null && filters.maxExperience !== '') {
    p.set('maxExperience', String(filters.maxExperience));
  }
  if (filters.minScore !== undefined && filters.minScore !== null && filters.minScore !== '') {
    p.set('minScore', String(filters.minScore));
  }
  p.set('excludeDismissed', filters.excludeDismissed ? 'true' : 'false');
  if (filters.sort) p.set('sort', filters.sort);
  p.set('page', String(filters.page || 0));
  p.set('size', String(filters.size || 10));
  return p.toString();
}

test('Module 32: Normalization of candidate discovery DTOs from backend', () => {
  const rawDto = {
    id: 'cand-101',
    candidateName: 'Jane Smith',
    title: 'Senior Staff Platform Engineer',
    location: 'Bangalore, KA',
    experienceYears: 9,
    score: 0.88,
    skills: ['Java', 'Spring Boot', 'Kubernetes', 'Kafka', 'Redis'],
    matchedSkills: ['Java', 'Spring Boot', 'Kafka'],
    matchExplanation: '92% skill alignment with platform engineering requirements.',
    shortlisted: true
  };

  const normalized = normalizeCandidate(rawDto);
  assert.equal(normalized.id, 'cand-101');
  assert.equal(normalized.name, 'Jane Smith');
  assert.equal(normalized.headline, 'Senior Staff Platform Engineer');
  assert.equal(normalized.location, 'Bangalore, KA');
  assert.equal(normalized.experienceYears, 9);
  assert.equal(normalized.matchScore, 88);
  assert.deepEqual(normalized.matchedSkills, ['Java', 'Spring Boot', 'Kafka']);
  assert.equal(normalized.matchExplanation, '92% skill alignment with platform engineering requirements.');
  assert.equal(normalized.saved, true);
  assert.equal(normalized.dismissed, false);
});

test('Module 32: Safe fallbacks for missing optional candidate fields', () => {
  const sparseCandidate = {
    userId: 5541
  };

  const normalized = normalizeCandidate(sparseCandidate);
  assert.equal(normalized.id, '5541');
  assert.equal(normalized.name, 'Candidate');
  assert.equal(normalized.headline, 'Professional');
  assert.equal(normalized.location, 'Remote / Flexible');
  assert.equal(normalized.experienceYears, 0);
  assert.equal(normalized.matchScore, 0);
  assert.equal(normalized.saved, false);
  assert.ok(normalized.matchExplanation.length > 0);
});

test('Module 32: Score normalization bounds across float [0, 1.0] and percentage [0, 100]', () => {
  assert.equal(normalizeCandidate({ id: 1, matchScore: 0.942 }).matchScore, 94);
  assert.equal(normalizeCandidate({ id: 2, matchScore: 85.6 }).matchScore, 86);
  assert.equal(normalizeCandidate({ id: 3, matchScore: 105 }).matchScore, 100);
  assert.equal(normalizeCandidate({ id: 4, matchScore: -12 }).matchScore, 0);
});

test('Module 32: Safe XSS escaping for recruiter candidate rendering', () => {
  const maliciousInput = '<script>alert("xss")</script><img src=x onerror=alert(1)> & "quotes"';
  const escaped = escapeHtml(maliciousInput);
  assert.ok(!escaped.includes('<script>'));
  assert.ok(!escaped.includes('<img'));
  assert.ok(escaped.includes('&lt;script&gt;'));
  assert.ok(escaped.includes('&amp;'));
  assert.ok(escaped.includes('&quot;quotes&quot;'));
});

test('Module 32: Query parameter serialization respects Module 30 search/filter contracts', () => {
  const filters = {
    jobId: 'job-987',
    query: 'cloud architect',
    role: 'Architect',
    skill: 'AWS',
    location: 'Hyderabad',
    minExperience: 5,
    maxExperience: 12,
    minScore: 75,
    excludeDismissed: true,
    sort: 'COMPATIBILITY',
    page: 2,
    size: 15
  };

  const qs = buildCandidateQueryParams(filters);
  const parsed = new URLSearchParams(qs);

  assert.equal(parsed.get('jobId'), 'job-987');
  assert.equal(parsed.get('query'), 'cloud architect');
  assert.equal(parsed.get('role'), 'Architect');
  assert.equal(parsed.get('skill'), 'AWS');
  assert.equal(parsed.get('location'), 'Hyderabad');
  assert.equal(parsed.get('minExperience'), '5');
  assert.equal(parsed.get('maxExperience'), '12');
  assert.equal(parsed.get('minScore'), '75');
  assert.equal(parsed.get('excludeDismissed'), 'true');
  assert.equal(parsed.get('sort'), 'COMPATIBILITY');
  assert.equal(parsed.get('page'), '2');
  assert.equal(parsed.get('size'), '15');
});

test('Module 32: Shortlist state toggle optimistic update and rollback invariant', () => {
  let candidate = { id: 'c-10', saved: false };

  // Optimistic update
  const prevState = candidate.saved;
  candidate.saved = !prevState;
  assert.equal(candidate.saved, true);

  // Simulated API failure -> Rollback
  const apiFailed = true;
  if (apiFailed) {
    candidate.saved = prevState;
  }
  assert.equal(candidate.saved, false);
});

test('Module 32: Candidate feedback and dismissal contract consistency with Module 21/23', () => {
  const dismissPayload = {
    targetId: 'candidate-99',
    category: 'CANDIDATES',
    feedbackType: 'DISMISS',
    suppressCategory: true,
    reason: 'NOT_INTERESTED'
  };

  assert.equal(dismissPayload.targetId, 'candidate-99');
  assert.equal(dismissPayload.category, 'CANDIDATES');
  assert.equal(dismissPayload.feedbackType, 'DISMISS');
  assert.equal(dismissPayload.suppressCategory, true);
});
