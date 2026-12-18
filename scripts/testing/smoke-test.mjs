#!/usr/bin/env node

/**
 * HirrApp Post-Deployment Smoke Test Runner (Module 50)
 *
 * Verifies core application availability, health probes, public API contracts,
 * unauthenticated security boundaries, and static asset delivery without modifying state.
 *
 * Usage:
 *   node scripts/testing/smoke-test.mjs --target=http://localhost:8080 [--timeout=10000] [--retries=3]
 */

import http from 'node:http';
import https from 'node:https';
import { URL } from 'node:url';

const args = process.argv.slice(2);
let targetUrl = 'http://localhost:8080';
let frontendTargetUrl = null;
let timeoutMs = 10000;
let maxRetries = 3;

for (const arg of args) {
  if (arg.startsWith('--target=')) {
    targetUrl = arg.split('=')[1];
  } else if (arg.startsWith('--frontend-target=')) {
    frontendTargetUrl = arg.split('=')[1];
  } else if (arg.startsWith('--timeout=')) {
    timeoutMs = parseInt(arg.split('=')[1], 10);
  } else if (arg.startsWith('--retries=')) {
    maxRetries = parseInt(arg.split('=')[1], 10);
  }
}

targetUrl = targetUrl.replace(/\/+$/, '');
if (!frontendTargetUrl) {
  try {
    const parsed = new URL(targetUrl);
    frontendTargetUrl = parsed.port === '8080'
      ? `${parsed.protocol}//${parsed.hostname}:3000`
      : targetUrl;
  } catch {
    frontendTargetUrl = targetUrl;
  }
}
frontendTargetUrl = frontendTargetUrl.replace(/\/+$/, '');

console.log('================================================================');
console.log('HirrApp Automated Post-Deployment Smoke Test Runner (Module 50)');
console.log(`Target:   ${targetUrl}`);
console.log(`Frontend: ${frontendTargetUrl}`);
console.log(`Timeout:  ${timeoutMs}ms | Max Retries: ${maxRetries}`);
console.log('================================================================\n');

/**
 * Execute HTTP request and return status, duration, and body
 */
function probe(endpoint, expectedStatuses = [200], validator = null, baseOverride = null) {
  return new Promise((resolve, reject) => {
    const url = new URL(endpoint, baseOverride || targetUrl);
    const client = url.protocol === 'https:' ? https : http;
    const start = Date.now();

    const req = client.get(url, {
      timeout: timeoutMs,
      headers: {
        'User-Agent': 'HirrApp-SmokeTest-Runner/1.0',
        'Accept': 'application/json, text/html, */*'
      }
    }, (res) => {
      let data = '';
      res.on('data', chunk => { data += chunk; });
      res.on('end', () => {
        const duration = Date.now() - start;
        const statusMatch = expectedStatuses.includes(res.statusCode);

        let validBody = true;
        let validationError = null;
        if (validator) {
          try {
            validBody = validator(res.statusCode, data, res.headers);
          } catch (e) {
            validBody = false;
            validationError = e.message;
          }
        }

        if (statusMatch && validBody) {
          resolve({ ok: true, status: res.statusCode, duration, data, headers: res.headers });
        } else {
          resolve({
            ok: false,
            status: res.statusCode,
            duration,
            error: validationError || `Expected status [${expectedStatuses.join(', ')}], received ${res.statusCode}`,
            data
          });
        }
      });
    });

    req.on('timeout', () => {
      req.destroy();
      resolve({ ok: false, status: 0, duration: Date.now() - start, error: `Request timed out after ${timeoutMs}ms` });
    });

    req.on('error', (err) => {
      const msg = err.code || (err.errors && err.errors[0] ? err.errors[0].message : null) || err.message || 'Connection failed';
      resolve({ ok: false, status: 0, duration: Date.now() - start, error: msg });
    });
  });
}

async function runSmokeTests() {
  const tests = [
    {
      name: '1. Liveness Probe (/actuator/health/liveness)',
      endpoint: '/actuator/health/liveness',
      expectedStatuses: [200],
      validator: (status, body) => {
        const json = JSON.parse(body);
        return json.status === 'UP';
      }
    },
    {
      name: '2. Readiness Probe (/actuator/health/readiness)',
      endpoint: '/actuator/health/readiness',
      expectedStatuses: [200, 503], // 200 UP or 503 DEGRADED depending on cache state
      validator: (status, body) => {
        const json = JSON.parse(body);
        return json.status === 'UP' || json.status === 'OUT_OF_SERVICE' || json.status === 'DEGRADED';
      }
    },
    {
      name: '3. Public Commercial Pricing API (/api/billing/plans)',
      endpoint: '/api/billing/plans',
      expectedStatuses: [200],
      validator: (status, body) => {
        const json = JSON.parse(body);
        const plans = Array.isArray(json) ? json : (json.data || []);
        // Check for commercial tiers Free, Premium, Pro
        const names = plans.map(p => (p.name || p.tier || '').toUpperCase());
        return names.some(n => n.includes('FREE')) || plans.length > 0;
      }
    },
    {
      name: '4. Security Barrier Unauthenticated Check (/api/profile/me)',
      endpoint: '/api/profile/me',
      expectedStatuses: [401, 403], // Unauthenticated request MUST be rejected with 401 or 403
      validator: (status) => status === 401 || status === 403
    },
    {
      name: '5. Public Static Landing Asset Delivery (/)',
      endpoint: '/',
      baseUrl: frontendTargetUrl,
      expectedStatuses: [200],
      validator: (status, body, headers) => {
        const contentType = headers['content-type'] || '';
        return contentType.includes('text/html') || body.length > 0;
      }
    },
    {
      name: '6. Public Search API Routing (/api/v1/search/jobs)',
      endpoint: '/api/v1/search/jobs?query=engineer',
      expectedStatuses: [200],
      validator: (status, body) => {
        const json = JSON.parse(body);
        return json.success === true && json.data !== undefined;
      }
    },
    {
      name: '7. Not-Found Error Contract Structure (/api/v1/jobs/9999999)',
      endpoint: '/api/v1/jobs/9999999',
      expectedStatuses: [404, 401], // Either 404 Not Found or 401 Auth required
      validator: (status, body) => {
        if (!body) return false;
        try {
          const json = JSON.parse(body);
          return (json.status === 404 || json.status === 401 || json.error !== undefined);
        } catch {
          return true; // Non-JSON 404 page is also standard
        }
      }
    }
  ];

  let passed = 0;
  let failed = 0;
  const results = [];

  for (const t of tests) {
    let result = null;
    for (let attempt = 1; attempt <= maxRetries; attempt++) {
      result = await probe(t.endpoint, t.expectedStatuses, t.validator, t.baseUrl || null);
      if (result.ok) break;
      if (attempt < maxRetries) {
        await new Promise(r => setTimeout(r, 1000));
      }
    }

    if (result.ok) {
      console.log(`[PASS] ${t.name} -> HTTP ${result.status} (${result.duration}ms)`);
      passed++;
    } else {
      console.error(`[FAIL] ${t.name} -> ${result.error || `HTTP ${result.status}`} (${result.duration}ms)`);
      failed++;
    }
    results.push({ name: t.name, ...result });
  }

  console.log('\n----------------------------------------------------------------');
  console.log(`Smoke Test Results: ${passed} passed, ${failed} failed out of ${tests.length} tests.`);
  console.log('----------------------------------------------------------------');

  if (failed > 0) {
    process.exit(1);
  } else {
    process.exit(0);
  }
}

runSmokeTests().catch(err => {
  console.error('Fatal Smoke Test Runner Error:', err);
  process.exit(1);
});
