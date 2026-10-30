import { test } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 31: Job Seeker Personalized Discovery Feed & Recommended Jobs UI Contract Tests
 */

// Safe DOM escaping helper replicated from Module 31 jobs.js
function escapeHtml(str) {
  if (!str && str !== 0) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

// Job normalization logic replicated from Module 31 jobs.js
function normalizeDbJob(j) {
  if (!j) return null;
  const rawId = j.jobId || j.targetId || j.id;
  const id = String(rawId);
  const title = j.title || 'Untitled Role';
  const company = j.company || j.companyName || 'Enterprise Company';
  const location = j.location || 'Remote / On-site';
  const employmentType = j.employmentType || 'Full-time';
  const department = j.department || 'Engineering';
  const salary = j.salaryRange || j.salary || 'Competitive Compensation';
  const description = j.description || 'No detailed description provided.';

  const lowLoc = location.toLowerCase();
  const workplaceType = lowLoc.includes('remote') ? 'Remote' : (lowLoc.includes('hybrid') ? 'Hybrid' : 'On-site');
  const lowTitle = title.toLowerCase();
  const experienceLevel = j.experienceLevel || (
    lowTitle.includes('lead') || lowTitle.includes('staff') || lowTitle.includes('architect') || lowTitle.includes('principal') ? 'Lead / Staff' :
    lowTitle.includes('director') || lowTitle.includes('head') || lowTitle.includes('vp') ? 'Director / Executive' :
    lowTitle.includes('intern') || lowTitle.includes('junior') || lowTitle.includes('associate') ? 'Entry-level' : 'Mid-Senior level'
  );

  let skillsList = [];
  if (j.skills) {
    if (Array.isArray(j.skills)) skillsList = j.skills;
    else if (typeof j.skills === 'string') skillsList = j.skills.split(/[\s,]+/).filter(Boolean);
  } else if (j.requiredSkills && Array.isArray(j.requiredSkills)) {
    skillsList = j.requiredSkills;
  }

  let postedTime = 'Recently posted';
  if (j.createdAt || j.recommendedAt) {
    const date = new Date(j.createdAt || j.recommendedAt);
    if (!isNaN(date.getTime())) {
      const diffHours = Math.round((new Date() - date) / (1000 * 60 * 60));
      if (diffHours < 1) postedTime = 'Just now';
      else if (diffHours < 24) postedTime = `${diffHours} ${diffHours === 1 ? 'hour' : 'hours'} ago`;
      else {
        const diffDays = Math.floor(diffHours / 24);
        postedTime = `${diffDays} ${diffDays === 1 ? 'day' : 'days'} ago`;
      }
    }
  }

  return {
    id,
    rawId,
    title,
    company,
    location,
    employmentType,
    department,
    salary,
    description,
    workplaceType,
    experienceLevel,
    skillsList,
    postedTime,
    applicantsCount: j.applicationsCount || j.openingsCount || 0,
    status: j.status || 'ACTIVE',
    easyApply: true,
    earlyApplicant: (j.applicationsCount || 0) < 10,
    matchScore: j.matchScore || null,
    explanation: j.explanation || null,
    matchHighlights: j.matchHighlights || [],
    matchedSkills: j.matchedSkills || [],
    hasApplied: j.hasApplied === true,
    isSaved: j.isSaved === true
  };
}

test('Module 31: Normalization of rich recommendation DTOs from backend', () => {
  const backendDto = {
    id: 'uuid-1234',
    targetId: 101,
    jobId: 101,
    title: 'Staff Java Platform Engineer',
    companyName: 'Hirr Systems',
    location: 'Bengaluru, India (Hybrid)',
    employmentType: 'Full-time',
    department: 'Core Platform',
    salaryRange: '$140k - $180k',
    requiredSkills: ['Java', 'Spring Boot', 'PostgreSQL', 'Redis'],
    matchedSkills: ['Java', 'Spring Boot'],
    matchScore: 92,
    explanation: 'Matches your skills in Java and Spring Boot',
    matchHighlights: ['Java skill match', 'Hybrid work preference'],
    isSaved: true,
    hasApplied: false,
    openingsCount: 3,
    createdAt: new Date(Date.now() - 3 * 3600 * 1000).toISOString()
  };

  const normalized = normalizeDbJob(backendDto);

  assert.equal(normalized.id, '101');
  assert.equal(normalized.title, 'Staff Java Platform Engineer');
  assert.equal(normalized.company, 'Hirr Systems');
  assert.equal(normalized.workplaceType, 'Hybrid');
  assert.equal(normalized.experienceLevel, 'Lead / Staff');
  assert.equal(normalized.matchScore, 92);
  assert.equal(normalized.isSaved, true);
  assert.equal(normalized.hasApplied, false);
  assert.equal(normalized.postedTime, '3 hours ago');
  assert.deepEqual(normalized.matchedSkills, ['Java', 'Spring Boot']);
  assert.deepEqual(normalized.matchHighlights, ['Java skill match', 'Hybrid work preference']);
});

test('Module 31: Handling of missing optional recommendation fields with safe fallbacks', () => {
  const minimalDto = {
    id: 505
  };

  const normalized = normalizeDbJob(minimalDto);

  assert.equal(normalized.id, '505');
  assert.equal(normalized.title, 'Untitled Role');
  assert.equal(normalized.company, 'Enterprise Company');
  assert.equal(normalized.location, 'Remote / On-site');
  assert.equal(normalized.workplaceType, 'Remote');
  assert.equal(normalized.salary, 'Competitive Compensation');
  assert.equal(normalized.matchScore, null);
  assert.equal(normalized.explanation, null);
  assert.deepEqual(normalized.matchedSkills, []);
  assert.deepEqual(normalized.matchHighlights, []);
  assert.equal(normalized.isSaved, false);
  assert.equal(normalized.hasApplied, false);
});

test('Module 31: Safe XSS escaping invariants for untrusted API strings', () => {
  assert.equal(escapeHtml(null), '');
  assert.equal(escapeHtml(undefined), '');
  assert.equal(escapeHtml('Software Engineer'), 'Software Engineer');
  assert.equal(escapeHtml('<script>alert("hack")</script>'), '&lt;script&gt;alert(&quot;hack&quot;)&lt;/script&gt;');
  assert.equal(escapeHtml("Senior Dev & 'Staff'"), 'Senior Dev &amp; &#39;Staff&#39;');
});

test('Module 31: Recommendation API parameter serialization and defaults', () => {
  const buildRecParams = (filters) => {
    const params = new URLSearchParams();
    params.append('page', filters.page ?? 0);
    params.append('size', filters.size ?? 20);
    params.append('sort', filters.sort || 'RELEVANCE');

    if (filters.searchQuery && filters.searchQuery.trim()) {
      params.append('query', filters.searchQuery.trim());
    }
    if (filters.location && filters.location.trim()) {
      params.append('location', filters.location.trim());
    }
    if (filters.workplace && filters.workplace.length > 0) {
      params.append('workArrangement', filters.workplace[0]);
    }
    return params.toString();
  };

  // Default parameters preserve RELEVANCE ranking
  const defaultParams = buildRecParams({});
  assert.ok(defaultParams.includes('sort=RELEVANCE'));
  assert.ok(defaultParams.includes('page=0'));
  assert.ok(defaultParams.includes('size=20'));

  // Custom search and workplace filter serialization
  const customParams = buildRecParams({
    searchQuery: 'Kubernetes',
    location: 'Remote',
    workplace: ['Remote'],
    sort: 'MATCH_SCORE',
    page: 2,
    size: 25
  });

  assert.ok(customParams.includes('query=Kubernetes'));
  assert.ok(customParams.includes('location=Remote'));
  assert.ok(customParams.includes('workArrangement=Remote'));
  assert.ok(customParams.includes('sort=MATCH_SCORE'));
  assert.ok(customParams.includes('page=2'));
  assert.ok(customParams.includes('size=25'));
});

test('Module 31: Optimistic Save & Unsave state machine and rollback invariants', async () => {
  let savedIds = ['101', '102'];

  const optimisticSave = async (jobId, apiCall) => {
    const id = String(jobId);
    const wasSaved = savedIds.includes(id);

    if (!wasSaved) {
      savedIds.push(id);
      try {
        await apiCall(id, 'SAVE');
      } catch (err) {
        // Rollback
        savedIds = savedIds.filter(x => x !== id);
        throw err;
      }
    } else {
      savedIds = savedIds.filter(x => x !== id);
      try {
        await apiCall(id, 'UNSAVE');
      } catch (err) {
        // Rollback
        savedIds.push(id);
        throw err;
      }
    }
  };

  // Test successful save
  await optimisticSave('103', async () => ({ success: true }));
  assert.ok(savedIds.includes('103'));

  // Test successful unsave
  await optimisticSave('101', async () => ({ success: true }));
  assert.ok(!savedIds.includes('101'));

  // Test save with API failure causing rollback
  await assert.rejects(
    async () => {
      await optimisticSave('999', async () => {
        throw new Error('Network timeout');
      });
    },
    /Network timeout/
  );
  assert.ok(!savedIds.includes('999'), 'Failed save must be rolled back');

  // Test unsave with API failure causing rollback
  await assert.rejects(
    async () => {
      await optimisticSave('102', async () => {
        throw new Error('Server error');
      });
    },
    /Server error/
  );
  assert.ok(savedIds.includes('102'), 'Failed unsave must be rolled back');
});

test('Module 31: Recommendation dismissal and feedback payload contract', () => {
  const VALID_FEEDBACK_TYPES = new Set([
    'NOT_RELEVANT',
    'ALREADY_APPLIED',
    'NOT_INTERESTED',
    'WRONG_SKILLS',
    'WRONG_EXPERIENCE_LEVEL',
    'WRONG_LOCATION',
    'DUPLICATE_RECOMMENDATION',
    'LOW_QUALITY',
    'OTHER'
  ]);

  const validateFeedbackPayload = (payload) => {
    if (!payload.category || payload.category !== 'JOBS') {
      throw new Error('Category must be JOBS');
    }
    if (!payload.targetId || typeof payload.targetId !== 'number') {
      throw new Error('Valid numeric targetId is required');
    }
    if (!VALID_FEEDBACK_TYPES.has(payload.feedbackType)) {
      throw new Error(`Unsupported feedback type: ${payload.feedbackType}`);
    }
    return true;
  };

  assert.ok(validateFeedbackPayload({
    category: 'JOBS',
    targetId: 101,
    feedbackType: 'NOT_RELEVANT'
  }));

  assert.ok(validateFeedbackPayload({
    category: 'JOBS',
    targetId: 202,
    feedbackType: 'WRONG_SKILLS',
    reason: 'Requires advanced C++'
  }));

  assert.throws(
    () => validateFeedbackPayload({ category: 'PEOPLE', targetId: 101, feedbackType: 'NOT_RELEVANT' }),
    /Category must be JOBS/
  );

  assert.throws(
    () => validateFeedbackPayload({ category: 'JOBS', targetId: 'abc', feedbackType: 'NOT_RELEVANT' }),
    /Valid numeric targetId is required/
  );

  assert.throws(
    () => validateFeedbackPayload({ category: 'JOBS', targetId: 101, feedbackType: 'INVALID_TYPE' }),
    /Unsupported feedback type/
  );
});
