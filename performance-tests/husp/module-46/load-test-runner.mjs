/**
 * HUSP Module 46 — Search Performance, Capacity, and Resilience Load Test Runner
 *
 * Automated CLI utility to generate reproducible synthetic workload profiles against
 * Hirr Unified Search Platform (HUSP) endpoints with configurable concurrency,
 * warmup periods, query mix, latency percentile calculations (p50, p90, p95, p99),
 * and failure/fallback rate accounting.
 *
 * Usage:
 *   node load-test-runner.mjs --target=http://localhost:8080 --concurrency=10 --duration=30 --mode=mixed
 */

import http from 'node:http';
import https from 'node:https';
import { URL } from 'node:url';

// Parse command line arguments
const args = process.argv.slice(2).reduce((acc, arg) => {
  const [key, val] = arg.split('=');
  acc[key.replace(/^--/, '')] = val || true;
  return acc;
}, {});

const TARGET_BASE = args.target || process.env.HUSP_TARGET_URL || 'http://localhost:8080';
const CONCURRENCY = parseInt(args.concurrency || '10', 10);
const DURATION_SEC = parseInt(args.duration || '20', 10);
const WARMUP_SEC = parseInt(args.warmup || '3', 10);
const MODE = args.mode || 'mixed'; // 'simple', 'multifield', 'autocomplete', 'mixed'
const AUTH_TOKEN = args.token || process.env.HUSP_AUTH_TOKEN || null;

console.log('='.repeat(70));
console.log('HUSP Module 46 — Automated Search Performance & Load Test Runner');
console.log('='.repeat(70));
console.log(`Target:       ${TARGET_BASE}`);
console.log(`Concurrency:  ${CONCURRENCY} virtual threads`);
console.log(`Duration:     ${DURATION_SEC} seconds (warmup: ${WARMUP_SEC}s)`);
console.log(`Workload Mode: ${MODE}`);
console.log(`Auth Token:   ${AUTH_TOKEN ? '[Provided]' : '[Anonymous/Mock Mode]'}`);
console.log('='.repeat(70));

const QUERY_CORPUS = [
  { domain: 'job', query: 'java developer', type: 'simple' },
  { domain: 'job', query: 'senior software engineer', type: 'simple' },
  { domain: 'job', query: 'spring boot microservices', type: 'multifield' },
  { domain: 'job', query: 'postgresql performance dba', type: 'multifield' },
  { domain: 'company', query: 'fintech solutions', type: 'simple' },
  { domain: 'company', query: 'cloud enterprise tech', type: 'multifield' },
  { domain: 'candidate', query: 'full stack react node', type: 'multifield' },
  { domain: 'candidate', query: 'lead architect', type: 'simple' },
  { domain: 'all', query: 'engineering', type: 'simple' },
  { domain: 'job', query: 'jav', type: 'autocomplete' },
  { domain: 'job', query: 'soft', type: 'autocomplete' },
];

function selectQuery() {
  if (MODE === 'simple') {
    const list = QUERY_CORPUS.filter(q => q.type === 'simple');
    return list[Math.floor(Math.random() * list.length)];
  }
  if (MODE === 'multifield') {
    const list = QUERY_CORPUS.filter(q => q.type === 'multifield');
    return list[Math.floor(Math.random() * list.length)];
  }
  if (MODE === 'autocomplete') {
    const list = QUERY_CORPUS.filter(q => q.type === 'autocomplete');
    return list[Math.floor(Math.random() * list.length)];
  }
  return QUERY_CORPUS[Math.floor(Math.random() * QUERY_CORPUS.length)];
}

function buildRequestUrl(item) {
  const base = new URL(TARGET_BASE);
  if (item.type === 'autocomplete') {
    base.pathname = '/api/v1/search/autocomplete';
    base.searchParams.set('prefix', item.query);
    base.searchParams.set('domain', item.domain);
    base.searchParams.set('limit', '10');
  } else {
    base.pathname = '/api/v1/search/unified';
    base.searchParams.set('q', item.query);
    base.searchParams.set('domain', item.domain);
    base.searchParams.set('page', '0');
    base.searchParams.set('size', '20');
  }
  return base;
}

function executeRequest(item) {
  return new Promise((resolve) => {
    const url = buildRequestUrl(item);
    const client = url.protocol === 'https:' ? https : http;
    const start = process.hrtime.bigint();

    const headers = {
      'Accept': 'application/json',
      'User-Agent': 'HUSP-Module46-LoadTest/1.0',
    };
    if (AUTH_TOKEN) {
      headers['Authorization'] = `Bearer ${AUTH_TOKEN}`;
    }

    const req = client.get(url, { headers, timeout: 5000 }, (res) => {
      let data = '';
      res.on('data', chunk => { data += chunk; });
      res.on('end', () => {
        const end = process.hrtime.bigint();
        const durationMs = Number(end - start) / 1_000_000;
        resolve({
          status: res.statusCode,
          durationMs,
          success: res.statusCode >= 200 && res.statusCode < 400,
          cached: res.headers['x-cache-hit'] === 'true' || res.headers['x-search-cached'] === 'true',
        });
      });
    });

    req.on('timeout', () => {
      req.destroy();
      const end = process.hrtime.bigint();
      resolve({
        status: 408,
        durationMs: Number(end - start) / 1_000_000,
        success: false,
        error: 'TIMEOUT',
      });
    });

    req.on('error', (err) => {
      const end = process.hrtime.bigint();
      resolve({
        status: 500,
        durationMs: Number(end - start) / 1_000_000,
        success: false,
        error: err.code || err.message,
      });
    });
  });
}

function calculatePercentiles(latencies) {
  if (latencies.length === 0) return { p50: 0, p90: 0, p95: 0, p99: 0, min: 0, max: 0, avg: 0 };
  const sorted = [...latencies].sort((a, b) => a - b);
  const getP = (p) => sorted[Math.min(Math.floor((p / 100) * sorted.length), sorted.length - 1)];
  const sum = sorted.reduce((a, b) => a + b, 0);

  return {
    min: sorted[0],
    max: sorted[sorted.length - 1],
    avg: sum / sorted.length,
    p50: getP(50),
    p90: getP(90),
    p95: getP(95),
    p99: getP(99),
  };
}

async function run() {
  const startTime = Date.now();
  const warmupEndTime = startTime + (WARMUP_SEC * 1000);
  const testEndTime = startTime + ((WARMUP_SEC + DURATION_SEC) * 1000);

  let activeRequests = 0;
  let totalRequests = 0;
  let successfulRequests = 0;
  let failedRequests = 0;
  let cachedRequests = 0;
  const recordedLatencies = [];

  let running = true;

  async function worker() {
    while (running) {
      if (Date.now() > testEndTime) {
        running = false;
        break;
      }

      const isWarmup = Date.now() < warmupEndTime;
      const query = selectQuery();
      activeRequests++;
      try {
        const result = await executeRequest(query);
        if (!isWarmup) {
          totalRequests++;
          if (result.success) {
            successfulRequests++;
            recordedLatencies.push(result.durationMs);
            if (result.cached) cachedRequests++;
          } else {
            failedRequests++;
          }
        }
      } catch (e) {
        if (!isWarmup) {
          totalRequests++;
          failedRequests++;
        }
      } finally {
        activeRequests--;
      }
    }
  }

  console.log(`[${new Date().toISOString()}] Starting load test with ${CONCURRENCY} workers...`);
  const workers = Array.from({ length: CONCURRENCY }, () => worker());
  await Promise.all(workers);

  const durationActual = DURATION_SEC;
  const throughput = totalRequests / durationActual;
  const stats = calculatePercentiles(recordedLatencies);

  console.log('\n' + '='.repeat(70));
  console.log('LOAD TEST EXECUTION SUMMARY');
  console.log('='.repeat(70));
  console.log(`Total Duration:        ${durationActual}s (excluding ${WARMUP_SEC}s warmup)`);
  console.log(`Total Requests Sent:   ${totalRequests}`);
  console.log(`Successful Requests:   ${successfulRequests} (${((successfulRequests / Math.max(1, totalRequests)) * 100).toFixed(2)}%)`);
  console.log(`Failed Requests:       ${failedRequests} (${((failedRequests / Math.max(1, totalRequests)) * 100).toFixed(2)}%)`);
  console.log(`Throughput:            ${throughput.toFixed(2)} req/sec`);
  console.log(`Cache Hit Rate:        ${((cachedRequests / Math.max(1, successfulRequests)) * 100).toFixed(2)}%`);
  console.log('-'.repeat(70));
  console.log('LATENCY METRICS (ms):');
  console.log(`  Min:                 ${stats.min.toFixed(2)} ms`);
  console.log(`  Average:             ${stats.avg.toFixed(2)} ms`);
  console.log(`  Median (p50):        ${stats.p50.toFixed(2)} ms`);
  console.log(`  p90:                 ${stats.p90.toFixed(2)} ms`);
  console.log(`  p95:                 ${stats.p95.toFixed(2)} ms`);
  console.log(`  p99:                 ${stats.p99.toFixed(2)} ms`);
  console.log(`  Max:                 ${stats.max.toFixed(2)} ms`);
  console.log('='.repeat(70));
}

run().catch(err => {
  console.error('Fatal error during load test execution:', err);
  process.exit(1);
});

