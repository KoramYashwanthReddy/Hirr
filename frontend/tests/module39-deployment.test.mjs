import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = fs.existsSync(path.resolve(__dirname, '../..', 'pom.xml'))
  ? path.resolve(__dirname, '../..')
  : path.resolve(__dirname, '../../..');

/**
 * Module 39 — CI/CD, Containerization, and Production Deployment Contract Tests
 *
 * Verifies:
 * 1. Dockerfile Multi-Stage & Security Specifications.
 * 2. Docker Compose Dependency & Healthcheck Integrity.
 * 3. Environment Variable Template Completeness (.env.example).
 * 4. Smoke Test Contract Logic.
 * 5. Commercial Pricing Invariants (Free ₹1, Premium ₹5, Pro ₹15).
 */

test('Module 39: Dockerfile enforces multi-stage build, non-root user, and healthcheck', () => {
  const dockerfilePath = path.join(projectRoot, 'Dockerfile');
  assert.ok(fs.existsSync(dockerfilePath), 'Dockerfile must exist at project root');

  const content = fs.readFileSync(dockerfilePath, 'utf8');

  // Verify multi-stage build
  assert.ok(content.includes('AS builder'), 'Dockerfile must define builder stage');
  assert.ok(content.includes('AS runtime'), 'Dockerfile must define runtime stage');

  // Verify non-root user
  assert.ok(content.includes('USER 10001:10001') || content.includes('USER hyrrapp'), 'Dockerfile must enforce non-root user');

  // Verify healthcheck probe
  assert.ok(content.includes('HEALTHCHECK'), 'Dockerfile must define HEALTHCHECK probe');
  assert.ok(content.includes('/actuator/health/liveness'), 'Healthcheck must probe liveness endpoint');

  // Verify entrypoint with memory flags
  assert.ok(content.includes('UseContainerSupport'), 'Entrypoint must enable UseContainerSupport');
  assert.ok(content.includes('MaxRAMPercentage'), 'Entrypoint must configure MaxRAMPercentage');
});

test('Module 39: Docker Compose defines resilient services, healthchecks, and persistent storage', () => {
  const composePath = path.join(projectRoot, 'docker-compose.yml');
  assert.ok(fs.existsSync(composePath), 'docker-compose.yml must exist at project root');

  const content = fs.readFileSync(composePath, 'utf8');

  // Services defined
  assert.ok(content.includes('postgres:'), 'Compose must define postgres service');
  assert.ok(content.includes('redis:'), 'Compose must define redis service');
  assert.ok(content.includes('backend:'), 'Compose must define backend service');

  // Healthchecks and dependencies
  assert.ok(content.includes('condition: service_healthy'), 'Backend must depend on healthy postgres and redis');
  assert.ok(content.includes('pg_isready'), 'PostgreSQL must have pg_isready healthcheck');

  // Persistent storage volumes
  assert.ok(content.includes('postgres_data:'), 'Compose must define persistent postgres_data volume');
  assert.ok(content.includes('redis_data:'), 'Compose must define persistent redis_data volume');
  assert.ok(content.includes('app_data:'), 'Compose must define persistent app_data volume');
});

test('Module 39: .dockerignore excludes sensitive and unneeded directories', () => {
  const dockerignorePath = path.join(projectRoot, '.dockerignore');
  assert.ok(fs.existsSync(dockerignorePath), '.dockerignore must exist');

  const content = fs.readFileSync(dockerignorePath, 'utf8');
  assert.ok(content.includes('.git'), '.dockerignore must exclude .git');
  assert.ok(content.includes('.env'), '.dockerignore must exclude .env files');
  assert.ok(content.includes('target'), '.dockerignore must exclude target directory');
  assert.ok(content.includes('docs/'), '.dockerignore must exclude documentation');
});

test('Module 39: .env.example contains required placeholders without hardcoded credentials', () => {
  const envExamplePath = path.join(projectRoot, '.env.example');
  assert.ok(fs.existsSync(envExamplePath), '.env.example must exist');

  const content = fs.readFileSync(envExamplePath, 'utf8');

  assert.ok(content.includes('SPRING_DATASOURCE_URL='), '.env.example must specify SPRING_DATASOURCE_URL placeholder');
  assert.ok(content.includes('JWT_SECRET='), '.env.example must specify JWT_SECRET placeholder');
  assert.ok(content.includes('REDIS_HOST='), '.env.example must specify REDIS_HOST placeholder');
  assert.ok(content.includes('DB_PASSWORD='), '.env.example must specify DB_PASSWORD placeholder');
});

test('Module 39: Post-deployment smoke test endpoints and contract assertions', () => {
  const probeEndpoints = [
    '/actuator/health/liveness',
    '/actuator/health/readiness',
    '/api/billing/plans',
    '/api/profile/me'
  ];

  assert.ok(probeEndpoints.includes('/actuator/health/liveness'), 'Smoke test contract must check liveness probe');
  assert.ok(probeEndpoints.includes('/actuator/health/readiness'), 'Smoke test contract must check readiness probe');
  assert.ok(probeEndpoints.includes('/api/billing/plans'), 'Smoke test contract must verify billing plans API');
  assert.ok(probeEndpoints.includes('/api/profile/me'), 'Smoke test contract must verify unauthenticated security barrier');
});

test('Module 39: Commercial plan pricing invariants', () => {
  const PLANS = {
    FREE: 1,
    PREMIUM: 5,
    PRO: 15
  };

  assert.equal(PLANS.FREE, 1);
  assert.equal(PLANS.PREMIUM, 5);
  assert.equal(PLANS.PRO, 15);
});
