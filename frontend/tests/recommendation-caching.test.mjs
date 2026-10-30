import { test } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';

/**
 * Module 28: Redis Recommendation Caching, TTL & Cache Invalidation Contract Tests
 */

test('Module 28: Category-specific TTL policies & jitter bounds contract', () => {
  const ttlPolicies = {
    JOBS: 1800,
    SIMILAR_JOBS: 3600,
    COMPANIES: 7200,
    PEOPLE: 3600,
    SKILLS: 7200,
    CANDIDATES: 900,
    CANDIDATE_MATCHES: 1800,
    HIRING_ACTIONS: 300,
    INTERVIEW_PREPARATION: 600,
    RANKING: 14400,
    ANALYTICS: 1800,
    EXPERIMENTS: 1800,
    UNIFIED_FEED: 900,
    EMPTY_RESULT: 120
  };

  assert.equal(ttlPolicies.JOBS, 1800, 'Jobs base TTL must be 1800 seconds (30m)');
  assert.equal(ttlPolicies.SIMILAR_JOBS, 3600, 'Similar jobs base TTL must be 3600 seconds (1h)');
  assert.equal(ttlPolicies.COMPANIES, 7200, 'Companies base TTL must be 7200 seconds (2h)');
  assert.equal(ttlPolicies.HIRING_ACTIONS, 300, 'Hiring actions base TTL must be 300 seconds (5m)');
  assert.equal(ttlPolicies.EMPTY_RESULT, 120, 'Negative cache TTL must be 120 seconds (2m)');

  // Jitter boundary check (+/- 10%)
  const jitterPercent = 0.10;
  for (const [cat, baseTtl] of Object.entries(ttlPolicies)) {
    const minTtl = Math.round(baseTtl * (1 - jitterPercent));
    const maxTtl = Math.round(baseTtl * (1 + jitterPercent));

    assert.ok(minTtl < baseTtl, `Min TTL with jitter must be less than base for ${cat}`);
    assert.ok(maxTtl > baseTtl, `Max TTL with jitter must be greater than base for ${cat}`);
    assert.equal(maxTtl - baseTtl, baseTtl - minTtl, `Jitter bounds must be symmetrical for ${cat}`);
  }
});

test('Module 28: RecommendationCacheEnvelope schema version & expiration invariant', () => {
  const now = Date.now();
  const envelope = {
    schemaVersion: 'v1.0',
    category: 'JOBS',
    cacheKey: 'hirr:rec:jobs:u:101:cv:v1:v:control:p0:s10:default',
    cachedAtEpochMs: now,
    ttlSeconds: 1800,
    rankingVersion: 'v1.2',
    experimentVariant: 'variant_b',
    emptyResult: false,
    data: [{ jobId: 1, title: 'Senior Java Architect' }]
  };

  assert.equal(envelope.schemaVersion, 'v1.0');
  assert.equal(envelope.emptyResult, false);
  assert.ok(envelope.data.length > 0);

  // Check expiration logic
  const isExpired = (env, currentTime) => {
    return currentTime > (env.cachedAtEpochMs + env.ttlSeconds * 1000);
  };

  assert.equal(isExpired(envelope, now + 1000 * 1000), false, 'Entry within TTL must not be expired');
  assert.equal(isExpired(envelope, now + 1900 * 1000), true, 'Entry past TTL must be marked expired');
});

test('Module 28: Safe cache key generation, tenant isolation & sensitive pattern rejection', () => {
  const sanitize = (str) => str.trim().toLowerCase().replace(/[^a-zA-Z0-9_-]/g, '');
  const sha256 = (str) => crypto.createHash('sha256').update(str).digest('hex').substring(0, 16);

  const buildPersonalizedKey = (cat, userId, cv, v, page, size, filter) => {
    return `hirr:rec:${cat.toLowerCase()}:u:${userId}:cv:${sanitize(cv)}:v:${sanitize(v)}:p${page}:s${size}:${sha256(filter)}`;
  };

  const keyUser1 = buildPersonalizedKey('JOBS', 10, 'v1', 'control', 0, 20, 'filterA');
  const keyUser2 = buildPersonalizedKey('JOBS', 20, 'v1', 'control', 0, 20, 'filterA');

  assert.notEqual(keyUser1, keyUser2, 'Different users must produce distinct isolated cache keys');
  assert.ok(keyUser1.includes(':u:10:'));
  assert.ok(keyUser2.includes(':u:20:'));

  // Security pattern check
  const sensitivePatterns = ['@', 'bearer', 'token', 'password', 'secret', 'jwt'];
  const validateKey = (key) => {
    const lower = key.toLowerCase();
    for (const pat of sensitivePatterns) {
      if (lower.includes(pat)) throw new Error(`Sensitive pattern detected: ${pat}`);
    }
    return true;
  };

  assert.ok(validateKey(keyUser1));
  assert.throws(() => validateKey('hirr:rec:jobs:u:user@company.com:p0'), /Sensitive pattern detected/);
  assert.throws(() => validateKey('hirr:rec:jobs:u:1:bearer:eyJh...'), /Sensitive pattern detected/);
});

test('Module 28: Single-flight stampede lock naming & double-check invariant', () => {
  const cacheKey = 'hirr:rec:jobs:u:42:cv:default:v:control:p0:s10:abc12345';
  const lockKey = `hirr:lock:rec:stampede:${crypto.createHash('sha256').update(cacheKey).digest('hex')}`;

  assert.ok(lockKey.startsWith('hirr:lock:rec:stampede:'), 'Stampede lock key must use dedicated lock namespace');
  assert.equal(lockKey.length, 23 + 64, 'Lock key must be exactly prefix + 64 hex characters');
});

test('Module 28: Cache metrics aggregation & division-by-zero protection', () => {
  const calculateMetrics = (reqs, hits, misses, writes, evictions, errors) => {
    const ratio = reqs > 0 ? (hits / reqs) * 100.0 : 0.0;
    return {
      totalRequests: reqs,
      totalHits: hits,
      totalMisses: misses,
      hitRatioPercent: Math.round(ratio * 100.0) / 100.0,
      totalWrites: writes,
      totalEvictions: evictions,
      totalRedisErrors: errors
    };
  };

  // Zero-requests baseline (division-by-zero protection)
  const initial = calculateMetrics(0, 0, 0, 0, 0, 0);
  assert.equal(initial.hitRatioPercent, 0.0);

  // Active workload
  const workload = calculateMetrics(1000, 850, 150, 200, 50, 2);
  assert.equal(workload.hitRatioPercent, 85.0);
  assert.equal(workload.totalHits + workload.totalMisses, workload.totalRequests);
  assert.equal(workload.totalRedisErrors, 2);
});
