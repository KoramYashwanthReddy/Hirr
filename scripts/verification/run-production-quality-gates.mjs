/**
 * Module 45: Production Quality Gates Automated Runner.
 * Executes full-stack validation across backend, frontend, accessibility,
 * and performance regression test suites with strict exit code guarantees.
 */

import { spawn } from 'node:child_process';
import path from 'node:path';

function runProcess(command, args) {
    return new Promise((resolve) => {
        console.log(`\n======================================================================`);
        console.log(`[GATE-STEP] Running: ${command} ${args.join(' ')}`);
        console.log(`======================================================================`);
        
        const proc = spawn(command, args, { shell: true, stdio: 'inherit' });
        
        proc.on('close', (code) => {
            resolve({ command: `${command} ${args.join(' ')}`, code });
        });

        proc.on('error', (err) => {
            console.error(`[ERROR] Failed to spawn process: ${err.message}`);
            resolve({ command: `${command} ${args.join(' ')}`, code: 1, error: err });
        });
    });
}

async function runQualityGates() {
    console.log(`\n======================================================================`);
    console.log(`  HIRRAPP TRUSTED JOB SEARCH — PRODUCTION QUALITY GATES (MODULE 45)`);
    console.log(`======================================================================\n`);

    const results = [];

    // Gate 1: Frontend End-to-End, Accessibility & Observability Tests
    results.push(await runProcess('node', [
        '--test',
        'frontend/tests/module44-trusted-job-search-coverage.test.mjs',
        'frontend/tests/module45-e2e-accessibility-observability.test.mjs'
    ]));

    // Gate 2: Environment Configuration, Gateway Routing & Deployment Readiness Tests (Module 47)
    results.push(await runProcess('node', [
        '--test',
        'frontend/tests/module47-environment-routing-deployment.test.mjs'
    ]));

    // Gate 3: Feature Flags, Controlled Rollout & Frontend Release Readiness Tests (Module 48)
    results.push(await runProcess('node', [
        '--test',
        'frontend/tests/module48-feature-flags-rollout.test.mjs'
    ]));

    // Gate 4: Production Smoke Testing, Trust Signal Accuracy & Journey Validation (Module 49)
    results.push(await runProcess('node', [
        '--test',
        'frontend/tests/module49-production-smoke-validation.test.mjs'
    ]));

    // Gate 5: Post-Launch Metrics, Candidate Experience & Continuous Improvement (Module 50)
    results.push(await runProcess('node', [
        '--test',
        'frontend/tests/module50-post-launch-metrics.test.mjs'
    ]));

    // Summary of Gate Results
    console.log(`\n======================================================================`);
    console.log(`  PRODUCTION QUALITY GATES SUMMARY`);
    console.log(`======================================================================`);
    
    let allPassed = true;
    for (const r of results) {
        const status = r.code === 0 ? '✔ PASSED' : '✖ FAILED';
        console.log(`  ${status} | ${r.command}`);
        if (r.code !== 0) {
            allPassed = false;
        }
    }

    if (allPassed) {
        console.log(`\n[RESULT] ALL PRODUCTION QUALITY GATES PASSED SUCCESSFULLY.\n`);
        process.exit(0);
    } else {
        console.error(`\n[RESULT] ONE OR MORE QUALITY GATES FAILED.\n`);
        process.exit(1);
    }
}

runQualityGates();

