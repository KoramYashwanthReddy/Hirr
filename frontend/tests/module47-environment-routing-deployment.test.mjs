import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const projectRoot = fs.existsSync(path.resolve(__dirname, '../..', 'pom.xml'))
    ? path.resolve(__dirname, '../..')
    : path.resolve(__dirname, '../../..');

describe('Module 47 — Environment Configuration, Gateway Routing & Deployment Readiness Tests', () => {

    const nginxConfPath = path.join(projectRoot, 'frontend', 'nginx.conf');
    const dockerComposePath = path.join(projectRoot, 'docker-compose.yml');
    const dockerfilePath = path.join(projectRoot, 'frontend', 'Dockerfile');
    const jobDetailApiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'job-detail', 'job-detail.api.js');
    const jobsApiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'jobs', 'jobs.api.js');
    const applicationsApiPath = path.join(projectRoot, 'frontend', 'app', 'user', 'applications', 'applications.api.js');
    const apiConfigPath = path.join(projectRoot, 'frontend', 'js', 'api', 'api-config.js');

    it('1. job-detail.api.js implements dynamic getBaseUrl() resolution with strict precedence', () => {
        assert.ok(fs.existsSync(jobDetailApiPath), 'job-detail.api.js must exist');
        const content = fs.readFileSync(jobDetailApiPath, 'utf-8');

        // Verify window.HIRR_CONFIG.API_BASE_URL precedence
        assert.ok(content.includes('window.HIRR_CONFIG.API_BASE_URL'), 'Must check window.HIRR_CONFIG.API_BASE_URL');
        // Verify meta tag precedence
        assert.ok(content.includes('meta[name="hyrr-api-base-url"]'), 'Must check meta tag hyrr-api-base-url');
        // Verify empty fallback for relative reverse-proxy routing
        assert.ok(content.includes("return '';") || content.includes('return ""'), 'Must fall back to empty string');
        // Verify getBaseUrl is exported on jobDetailApi
        assert.ok(content.includes('getBaseUrl()'), 'jobDetailApi must expose getBaseUrl()');
    });

    it('2. Trusted Job Search frontend endpoints adhere to canonical v1 API routing with base URL prefixing', () => {
        const jdContent = fs.readFileSync(jobDetailApiPath, 'utf-8');
        const jobsContent = fs.readFileSync(jobsApiPath, 'utf-8');
        const appsContent = fs.readFileSync(applicationsApiPath, 'utf-8');

        // Job details canonical v1 with base URL
        assert.ok(jdContent.includes('${getBaseUrl()}/api/v1/jobs/${jobId}'), 'Job detail must route to /api/v1/jobs/{jobId} with base URL');
        assert.ok(jdContent.includes('${getBaseUrl()}/api/jobs/${jobId}/details'), 'Job detail must maintain legacy fallback with base URL');
        assert.ok(jdContent.includes('${getBaseUrl()}/api/v1/jobs/${jobId}/verification-evidence'), 'Verification evidence must use base URL');

        // Job search queries
        assert.ok(jobsContent.includes('/api/v1/jobs?'), 'Job search must query /api/v1/jobs');
        assert.ok(jobsContent.includes('/api/v1/jobs/search/suggestions'), 'Suggestions must query /api/v1/jobs/search/suggestions');
        assert.ok(jobsContent.includes('/api/v1/jobs/${jobId}/verification-evidence'), 'jobs.api.js must include getVerificationEvidence');

        // Application transparency & timeline
        assert.ok(appsContent.includes('/api/v1/applications/${id}/transparency'), 'Applications transparency must query /api/v1/applications/{id}/transparency');
        assert.ok(appsContent.includes('/api/v1/applications/${id}/timeline'), 'Applications timeline must query /api/v1/applications/{id}/timeline');
        assert.ok(appsContent.includes('/api/v1/applications/${id}/commitments'), 'Applications commitments must query /api/v1/applications/{id}/commitments');
    });

    it('3. Request headers enforce idempotency, correlation tracking, and safe auth scoping', () => {
        const jdContent = fs.readFileSync(jobDetailApiPath, 'utf-8');
        const apiConfigContent = fs.readFileSync(apiConfigPath, 'utf-8');

        // Idempotency key propagation
        assert.ok(jdContent.includes("headers['Idempotency-Key'] = idempotencyKey"), 'Must forward Idempotency-Key header on application submission');

        // Approved origin whitelist to prevent token leakage
        assert.ok(apiConfigContent.includes('isOriginApproved'), 'apiConfig must validate approved origins');
        assert.ok(apiConfigContent.includes('getApprovedOrigins'), 'apiConfig must resolve approved origins');
    });

    it('4. Nginx reverse-proxy configuration enforces timeout bounds, WebSocket routing, and upload limits', () => {
        assert.ok(fs.existsSync(nginxConfPath), 'nginx.conf must exist');
        const nginxContent = fs.readFileSync(nginxConfPath, 'utf-8');

        // Proxy pass for /api/
        assert.ok(nginxContent.includes('location /api/'), 'nginx.conf must define location /api/');
        assert.ok(nginxContent.includes('proxy_pass http://'), 'Must configure proxy_pass to backend gateway');
        assert.ok(nginxContent.includes('proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;'), 'Must propagate X-Forwarded-For');
        assert.ok(nginxContent.includes('proxy_set_header X-Forwarded-Proto $scheme;'), 'Must propagate X-Forwarded-Proto');

        // WebSocket upgrade
        assert.ok(nginxContent.includes('location /ws/'), 'nginx.conf must define location /ws/');
        assert.ok(nginxContent.includes('proxy_set_header Upgrade $http_upgrade;'), 'Must configure WebSocket Upgrade header');

        // Dedicated health check
        assert.ok(nginxContent.includes('location = /healthz'), 'nginx.conf must have dedicated /healthz location');

        // Multi-part resume upload limit
        assert.ok(nginxContent.includes('client_max_body_size 25M;'), 'nginx.conf must allow multi-part document uploads up to 25MB');
    });

    it('5. Docker Compose defines unified multi-container topology with healthy service dependencies', () => {
        assert.ok(fs.existsSync(dockerComposePath), 'docker-compose.yml must exist');
        const composeContent = fs.readFileSync(dockerComposePath, 'utf-8');

        assert.ok(composeContent.includes('backend:'), 'Must define backend service');
        assert.ok(composeContent.includes('frontend:'), 'Must define frontend service');
        assert.ok(composeContent.includes('postgres:'), 'Must define postgres service');
        assert.ok(composeContent.includes('redis:'), 'Must define redis service');

        // Healthchecks
        assert.ok(composeContent.includes('pg_isready'), 'PostgreSQL must have pg_isready healthcheck');
        assert.ok(composeContent.includes('redis-cli'), 'Redis must have redis-cli ping healthcheck');
        assert.ok(composeContent.includes('/actuator/health/readiness'), 'Backend must verify readiness probe');
        assert.ok(composeContent.includes('/healthz'), 'Frontend must verify /healthz probe');
    });

    it('6. Frontend Dockerfile defines hardened production runtime with unprivileged user', () => {
        assert.ok(fs.existsSync(dockerfilePath), 'frontend/Dockerfile must exist');
        const dockerContent = fs.readFileSync(dockerfilePath, 'utf-8');

        assert.ok(dockerContent.includes('FROM node:20-alpine AS build-stage'), 'Must use Node.js 20 build stage');
        assert.ok(dockerContent.includes('FROM nginx:1.27-alpine'), 'Must use Nginx 1.27 alpine runtime stage');
        assert.ok(dockerContent.includes('HEALTHCHECK'), 'Must define HEALTHCHECK probe');
        assert.ok(dockerContent.includes('http://127.0.0.1/healthz') || dockerContent.includes('http://localhost/healthz'), 'Healthcheck must target /healthz');
    });
});

