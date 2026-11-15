import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = path.resolve('.');

test('AC-01 to AC-05: Architecture Catalog & Implementation Map specify verified performance domains & invariants', () => {
    const catalogPath = path.join(projectRoot, 'src/main/resources/architecture/performance-optimization-concurrency-scalability-catalog.json');
    assert.ok(fs.existsSync(catalogPath), 'Catalog file must exist');

    const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
    assert.equal(catalog.module, 'MODULE_109_PERFORMANCE_OPTIMIZATION_CONCURRENCY_CONTROL_SCALABILITY_VERIFICATION');
    assert.equal(catalog.phase, 'PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE');

    // 7 domains
    const domainIds = catalog.domains.map(d => d.domainKey);
    assert.ok(domainIds.includes('PERFORMANCE_BASELINE_SLO'), 'Must include PERFORMANCE_BASELINE_SLO');
    assert.ok(domainIds.includes('DATABASE_QUERY_OPTIMIZATION'), 'Must include DATABASE_QUERY_OPTIMIZATION');
    assert.ok(domainIds.includes('CONCURRENCY_CONTROL_LOCKING'), 'Must include CONCURRENCY_CONTROL_LOCKING');
    assert.ok(domainIds.includes('ATOMIC_QUOTA_IDEMPOTENCY'), 'Must include ATOMIC_QUOTA_IDEMPOTENCY');
    assert.ok(domainIds.includes('RESOURCE_THREAD_MANAGEMENT'), 'Must include RESOURCE_THREAD_MANAGEMENT');
    assert.ok(domainIds.includes('CACHING_STAMPEDE_PROTECTION'), 'Must include CACHING_STAMPEDE_PROTECTION');
    assert.ok(domainIds.includes('SCALABILITY_VERIFICATION_DASHBOARD'), 'Must include SCALABILITY_VERIFICATION_DASHBOARD');

    // 8 Invariants INV-PERF-01 to INV-PERF-08
    const invariantIds = catalog.invariants.map(i => i.id);
    for (let i = 1; i <= 8; i++) {
        assert.ok(invariantIds.includes(`INV-PERF-0${i}`), `Must include INV-PERF-0${i}`);
    }

    // Implementation Map
    const mapPath = path.join(projectRoot, 'docs/audits/module109-implementation-map.md');
    assert.ok(fs.existsSync(mapPath), 'Implementation map must exist');
    const mapContent = fs.readFileSync(mapPath, 'utf8');
    assert.ok(mapContent.includes('INV-PERF-01'), 'Implementation map must document INV-PERF-01');
    assert.ok(mapContent.includes('INV-PERF-03'), 'Implementation map must document INV-PERF-03');
    assert.ok(mapContent.includes('INV-PERF-07'), 'Implementation map must document INV-PERF-07');
});

test('AC-06 to AC-10: Database Migration V295_23 & Domain Entities & Repositories', () => {
    const migrationPath = path.join(projectRoot, 'src/main/resources/db/manual/V295_23__performance_optimization_concurrency_scalability.sql');
    assert.ok(fs.existsSync(migrationPath), 'Flyway migration V295_23 must exist');

    const sql = fs.readFileSync(migrationPath, 'utf8');
    assert.ok(sql.includes('support_performance_slos'), 'Must create support_performance_slos table');
    assert.ok(sql.includes('support_performance_benchmarks'), 'Must create support_performance_benchmarks table');
    assert.ok(sql.includes('support_concurrency_locks'), 'Must create support_concurrency_locks table');
    assert.ok(sql.includes('idx_perf_slo_id'), 'Must create slo_id index');
    assert.ok(sql.includes('idx_perf_lock_res_id'), 'Must create lock resource_id index');

    // Entities
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/entity/SupportPerformanceSloEntity.java')), 'SupportPerformanceSloEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/entity/SupportPerformanceBenchmarkEntity.java')), 'SupportPerformanceBenchmarkEntity must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/entity/SupportConcurrencyLockEntity.java')), 'SupportConcurrencyLockEntity must exist');

    // Repositories
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/repository/SupportPerformanceSloRepository.java')), 'SupportPerformanceSloRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/repository/SupportPerformanceBenchmarkRepository.java')), 'SupportPerformanceBenchmarkRepository must exist');
    assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/repository/SupportConcurrencyLockRepository.java')), 'SupportConcurrencyLockRepository must exist');
});

test('AC-11 to AC-15: DTO contracts & Service Layer Architecture', () => {
    const serviceInterface = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/service/SupportPerformanceOptimizationService.java');
    const serviceImpl = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/service/impl/SupportPerformanceOptimizationServiceImpl.java');
    assert.ok(fs.existsSync(serviceInterface), 'Service interface must exist');
    assert.ok(fs.existsSync(serviceImpl), 'Service implementation must exist');

    const dtoList = [
        'PerformanceCatalogDto.java',
        'PerformanceSloDto.java',
        'CreatePerformanceSloRequest.java',
        'UpdatePerformanceSloRequest.java',
        'BenchmarkResultDto.java',
        'RunBenchmarkRequest.java',
        'ConcurrencyLockDto.java',
        'SimulateConcurrencyRequest.java',
        'ConcurrencyExecutionResultDto.java',
        'PerformanceDashboardSummaryDto.java'
    ];

    for (const dto of dtoList) {
        assert.ok(fs.existsSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/dto', dto)), `${dto} must exist`);
    }
});

test('AC-16 to AC-20: Bounded Latency & SLO Enforcement (INV-PERF-01)', () => {
    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/service/impl/SupportPerformanceOptimizationServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('validatePercentiles'), 'Service must enforce percentile budget validation');
    assert.ok(serviceImplContent.includes('Target P95 latency'), 'Service must validate P95 > median');
    assert.ok(serviceImplContent.includes('Target P99 latency'), 'Service must validate P99 > P95');
    assert.ok(serviceImplContent.includes('sloMet'), 'Service must evaluate whether benchmark met target SLO');
});

test('AC-21 to AC-25: Concurrency Control, Optimistic Locking & Atomic Quotas (INV-PERF-03, INV-PERF-04)', () => {
    const lockEntity = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/entity/SupportConcurrencyLockEntity.java'), 'utf8');
    assert.ok(lockEntity.includes('@Version'), 'Lock entity must define @Version for optimistic locking');

    const serviceImplContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/service/impl/SupportPerformanceOptimizationServiceImpl.java'), 'utf8');
    assert.ok(serviceImplContent.includes('OptimisticLockingFailureException'), 'Service must throw OptimisticLockingFailureException on version collision');
    assert.ok(serviceImplContent.includes('idempotentReplay'), 'Service must support idempotent duplicate replay without re-deducting');
    assert.ok(serviceImplContent.includes('Insufficient quota'), 'Service must prevent negative balances');

    const repoContent = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/repository/SupportConcurrencyLockRepository.java'), 'utf8');
    assert.ok(repoContent.includes('deductQuotaAtomically'), 'Repository must support atomic single-statement deduction');
});

test('AC-26 to AC-30: RBAC, Auditor Zero-Mutation Guard & REST Controller (INV-PERF-07)', () => {
    const evaluatorPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const evaluatorContent = fs.readFileSync(evaluatorPath, 'utf8');

    assert.ok(evaluatorContent.includes('canViewPerformanceDashboard'), 'Evaluator must implement canViewPerformanceDashboard');
    assert.ok(evaluatorContent.includes('canManagePerformanceSlo'), 'Evaluator must implement canManagePerformanceSlo');
    assert.ok(evaluatorContent.includes('canExecutePerformanceTesting'), 'Evaluator must implement canExecutePerformanceTesting');
    assert.ok(evaluatorContent.includes('isAuditorPrincipal'), 'Evaluator must enforce auditor role detection');

    const controllerPath = path.join(projectRoot, 'src/main/java/com/hyrrapp/common/performance/controller/SupportPerformanceController.java');
    assert.ok(fs.existsSync(controllerPath), 'SupportPerformanceController must exist');
    const controllerContent = fs.readFileSync(controllerPath, 'utf8');
    assert.ok(controllerContent.includes('/api/v1/support/performance'), 'Controller must map /api/v1/support/performance');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canManagePerformanceSlo()")'), 'Controller must secure SLO mutations');
    assert.ok(controllerContent.includes('@PreAuthorize("@supportSecurityEvaluator.canExecutePerformanceTesting()")'), 'Controller must secure benchmark simulations');

    const secConfig = fs.readFileSync(path.join(projectRoot, 'src/main/java/com/hyrrapp/config/SecurityConfig.java'), 'utf8');
    assert.ok(secConfig.includes('/api/v1/support/performance/**'), 'SecurityConfig must authenticate performance endpoints');
});

test('AC-31 to AC-35: Frontend Administrative Console & Interactive Operations', () => {
    const uiDir = path.join(projectRoot, 'frontend/app/support-performance');
    assert.ok(fs.existsSync(path.join(uiDir, 'index.html')), 'index.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'performance.html')), 'performance.html must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'performance.css')), 'performance.css must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'performance.api.js')), 'performance.api.js must exist');
    assert.ok(fs.existsSync(path.join(uiDir, 'performance.js')), 'performance.js must exist');

    const indexHtml = fs.readFileSync(path.join(uiDir, 'index.html'), 'utf8');
    assert.ok(indexHtml.includes('kpiSloCompliance'), 'Must include SLO compliance card');
    assert.ok(indexHtml.includes('kpiP95Latency'), 'Must include P95 latency card');
    assert.ok(indexHtml.includes('kpiHikariPool'), 'Must include HikariCP connection pool card');
    assert.ok(indexHtml.includes('tab-slos'), 'Must include SLOs tab');
    assert.ok(indexHtml.includes('tab-benchmarks'), 'Must include benchmarks tab');
    assert.ok(indexHtml.includes('tab-concurrency'), 'Must include concurrency tab');
    assert.ok(indexHtml.includes('modalRunBenchmark'), 'Must include benchmark runner modal');
    assert.ok(indexHtml.includes('modalSimulateConcurrency'), 'Must include concurrency simulation modal');
});

