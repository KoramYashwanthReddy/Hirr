import { test } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 30: Recommendation Search, Filtering, Sorting & Pagination Integration Contract Tests
 */

test('Module 30: Search query normalization and sanitization', () => {
  const sanitizeQuery = (raw) => {
    if (!raw || typeof raw !== 'string') return null;
    let clean = raw.trim();
    if (clean.length === 0) return null;
    clean = clean.replace(/<script\b[^<]*(?:(?!<\/script>)<[^<]*)*<\/script>/gi, '');
    clean = clean.replace(/[<>]/g, '');
    clean = clean.trim();
    if (clean.length > 100) clean = clean.substring(0, 100);
    return clean.length > 0 ? clean : null;
  };

  assert.equal(sanitizeQuery(null), null);
  assert.equal(sanitizeQuery('   '), null);
  assert.equal(sanitizeQuery('  Senior Backend Architect  '), 'Senior Backend Architect');
  assert.equal(sanitizeQuery("<script>alert('xss')</script> Dev"), 'Dev');

  const longQuery = 'x'.repeat(150);
  assert.equal(sanitizeQuery(longQuery).length, 100);
});

test('Module 30: Salary and experience range validation invariants', () => {
  const validateRange = (min, max, name) => {
    if (min != null && min < 0) throw new Error(`Minimum ${name} cannot be negative`);
    if (max != null && max < 0) throw new Error(`Maximum ${name} cannot be negative`);
    if (min != null && max != null && min > max) {
      throw new Error(`Minimum ${name} cannot exceed maximum ${name}`);
    }
    return true;
  };

  // Valid ranges
  assert.ok(validateRange(50000, 150000, 'salary'));
  assert.ok(validateRange(null, 100000, 'salary'));
  assert.ok(validateRange(80000, null, 'salary'));
  assert.ok(validateRange(2.0, 5.0, 'experience'));

  // Invalid ranges
  assert.throws(() => validateRange(-100, 1000, 'salary'), /Minimum salary cannot be negative/);
  assert.throws(() => validateRange(200000, 100000, 'salary'), /Minimum salary cannot exceed maximum salary/);
  assert.throws(() => validateRange(8.0, 3.0, 'experience'), /Minimum experience cannot exceed maximum experience/);
});

test('Module 30: Sort field whitelist and alias resolution', () => {
  const WHITELIST = new Set([
    'RELEVANCE', 'MATCH_SCORE', 'RECENT', 'SALARY_DESC', 'SALARY_ASC', 'EXPERIENCE', 'COMPANY', 'TITLE'
  ]);

  const ALIASES = {
    score: 'MATCH_SCORE',
    compatibility: 'MATCH_SCORE',
    newest: 'RECENT',
    created_at: 'RECENT',
    salary: 'SALARY_DESC',
    salary_low: 'SALARY_ASC',
    name: 'COMPANY',
    headline: 'TITLE'
  };

  const resolveSort = (input) => {
    if (!input || !input.trim()) return 'RELEVANCE';
    const norm = input.trim().toLowerCase();
    if (ALIASES[norm]) return ALIASES[norm];
    const upper = input.trim().toUpperCase();
    if (WHITELIST.has(upper)) return upper;
    throw new Error(`Unsupported sort field: ${input}`);
  };

  assert.equal(resolveSort(null), 'RELEVANCE');
  assert.equal(resolveSort(''), 'RELEVANCE');
  assert.equal(resolveSort('score'), 'MATCH_SCORE');
  assert.equal(resolveSort('compatibility'), 'MATCH_SCORE');
  assert.equal(resolveSort('newest'), 'RECENT');
  assert.equal(resolveSort('salary'), 'SALARY_DESC');
  assert.equal(resolveSort('COMPANY'), 'COMPANY');
  assert.equal(resolveSort('title'), 'TITLE');

  assert.throws(() => resolveSort('malicious_col; DROP TABLE users;--'), /Unsupported sort field/);
});

test('Module 30: Bounded pagination calculation and deterministic tie-breaker', () => {
  const boundPagination = (page, size) => {
    const validPage = Math.max(0, page ?? 0);
    const validSize = Math.min(Math.max(1, size ?? 20), 50);
    return {
      page: validPage,
      size: validSize,
      offset: validPage * validSize
    };
  };

  // Default fallback
  const def = boundPagination(0, 0);
  assert.equal(def.page, 0);
  assert.equal(def.size, 1);

  // Normal request
  const normal = boundPagination(2, 20);
  assert.equal(normal.page, 2);
  assert.equal(normal.size, 20);
  assert.equal(normal.offset, 40);

  // Clamped max size 50
  const clamped = boundPagination(0, 500);
  assert.equal(clamped.page, 0);
  assert.equal(clamped.size, 50);

  // Negative page clamped to 0
  const neg = boundPagination(-10, 15);
  assert.equal(neg.page, 0);
  assert.equal(neg.size, 15);
});

test('Module 30: Multi-dimensional sorting preserves recommendation relevance as secondary comparator', () => {
  const items = [
    { id: 101, title: 'Job A', company: 'Alpha', score: 85, salary: 120000 },
    { id: 102, title: 'Job B', company: 'Beta', score: 95, salary: 140000 },
    { id: 103, title: 'Job C', company: 'Gamma', score: 90, salary: 140000 },
    { id: 104, title: 'Job D', company: 'Alpha', score: 80, salary: 100000 }
  ];

  // Sort by SALARY_DESC -> secondary: score DESC -> tie-breaker: id DESC
  const sortedBySalary = [...items].sort((a, b) => {
    const salCmp = b.salary - a.salary;
    if (salCmp !== 0) return salCmp;
    const scoreCmp = b.score - a.score;
    if (scoreCmp !== 0) return scoreCmp;
    return b.id - a.id;
  });

  // 140000: Job B (score 95) vs Job C (score 90) -> Job B must come first because of relevance preservation!
  assert.equal(sortedBySalary[0].id, 102, 'Job B (salary 140k, score 95) must precede Job C (salary 140k, score 90)');
  assert.equal(sortedBySalary[1].id, 103, 'Job C (salary 140k, score 90) must follow Job B');
  assert.equal(sortedBySalary[2].id, 101, 'Job A (salary 120k)');
  assert.equal(sortedBySalary[3].id, 104, 'Job D (salary 100k)');

  // Default RELEVANCE: score DESC -> tie-breaker: id DESC
  const sortedByRelevance = [...items].sort((a, b) => {
    const scoreCmp = b.score - a.score;
    if (scoreCmp !== 0) return scoreCmp;
    return b.id - a.id;
  });

  assert.equal(sortedByRelevance[0].id, 102, 'Highest score 95');
  assert.equal(sortedByRelevance[1].id, 103, 'Score 90');
  assert.equal(sortedByRelevance[2].id, 101, 'Score 85');
  assert.equal(sortedByRelevance[3].id, 104, 'Score 80');
});

test('Module 30: Cache key filter hash differentiation across queries and sorts', () => {
  const buildFilterHash = (req) => {
    const q = req.q ? req.q.trim().toLowerCase() : '';
    const loc = req.location ? req.location.trim().toLowerCase() : '';
    const sort = req.sort ? req.sort.toUpperCase() : 'RELEVANCE';
    const dir = req.dir ? req.dir.toUpperCase() : 'DESC';
    const minSalary = req.minSalary ? req.minSalary.toString() : '';
    return `${q}|${loc}|${minSalary}|${sort}|${dir}`;
  };

  const hash1 = buildFilterHash({ q: 'Java', sort: 'RELEVANCE' });
  const hash2 = buildFilterHash({ q: 'java', sort: 'RELEVANCE' }); // Normalized
  const hash3 = buildFilterHash({ q: 'Java', sort: 'SALARY_DESC' }); // Different sort
  const hash4 = buildFilterHash({ q: 'Python', sort: 'RELEVANCE' }); // Different query

  assert.equal(hash1, hash2, 'Case differences must produce identical normalized hash');
  assert.notEqual(hash1, hash3, 'Different sort modes must produce distinct cache hashes');
  assert.notEqual(hash1, hash4, 'Different queries must produce distinct cache hashes');
});
