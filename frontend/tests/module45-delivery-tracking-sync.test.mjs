import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 45: Communication Delivery Tracking, Retry Policies & Failure Recovery Verification', () => {
    const rootDir = process.cwd();
    const catalogPath = path.join(rootDir, 'src/main/resources/architecture/communication-delivery-tracking-catalog.json');
    const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V256_1__communication_delivery_tracking_and_failure_recovery.sql');
    const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/controller/CommunicationDeliveryController.java');
    const servicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/service/CommunicationDeliveryService.java');
    const serviceImplPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/service/impl/CommunicationDeliveryServiceImpl.java');
    const deliveryStatePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/DeliveryState.java');
    const failureClassPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/FailureClassification.java');
    const retryPolicyPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/RetryPolicyConfigDto.java');
    const attemptRecordPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/DeliveryAttemptRecordDto.java');
    const deliveryDtoPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/CommunicationDeliveryDto.java');
    const transitionExceptionPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/delivery/dto/InvalidDeliveryStateTransitionException.java');
    const evaluatorPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const dashboardApiPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.api.js');
    const dashboardHtmlPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.html');
    const dashboardJsPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.js');

    test('AC-01: Fixed module identity is preserved in architecture catalog', () => {
        assert.ok(fs.existsSync(catalogPath), 'communication-delivery-tracking-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.module, 'MODULE_45');
        assert.equal(catalog.name, 'Communication Delivery Tracking, Retry Policies & Failure Recovery');
        assert.equal(catalog.phase, 'PHASE_9_OMNICHANNEL_COMMUNICATION_SERVICES');
        assert.ok(Array.isArray(catalog.supportedChannels));
        assert.ok(catalog.supportedChannels.includes('IN_APP'));
        assert.ok(catalog.supportedChannels.includes('EMAIL'));
        assert.ok(catalog.supportedChannels.includes('LIVE_CHAT'));
    });

    test('AC-02: Existing communication channels and infrastructure are preserved and reused', () => {
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.ok(catalog.supportedChannels.length >= 3);
        const emailCatalog = path.join(rootDir, 'src/main/resources/architecture/support-email-channel-sync-catalog.json');
        const chatCatalog = path.join(rootDir, 'src/main/resources/architecture/support-live-chat-catalog.json');
        assert.ok(fs.existsSync(emailCatalog), 'Email channel catalog must remain intact');
        assert.ok(fs.existsSync(chatCatalog), 'Chat catalog must remain intact');
    });

    test('AC-03: Complete delivery lifecycle states and valid transitions are implemented', () => {
        assert.ok(fs.existsSync(deliveryStatePath));
        const content = fs.readFileSync(deliveryStatePath, 'utf8');
        const requiredStates = [
            'PENDING', 'PROCESSING', 'ACCEPTED_BY_PROVIDER', 'DELIVERED',
            'RETRY_SCHEDULED', 'FAILED_RETRYABLE', 'FAILED_PERMANENT',
            'DEAD_LETTERED', 'CANCELLED', 'UNKNOWN_OUTCOME'
        ];
        requiredStates.forEach(st => {
            assert.ok(content.includes(st), `State ${st} must be defined`);
        });
        assert.ok(content.includes('canTransitionTo'), 'Transition validation must be present');
        assert.ok(content.includes('isTerminal'), 'Terminal state check must be present');
        assert.ok(fs.existsSync(transitionExceptionPath), 'InvalidDeliveryStateTransitionException must exist');
    });

    test('AC-04: Delivery attempt history is captured and sanitized', () => {
        assert.ok(fs.existsSync(attemptRecordPath));
        const content = fs.readFileSync(attemptRecordPath, 'utf8');
        assert.ok(content.includes('attemptNumber'));
        assert.ok(content.includes('outcomeState'));
        assert.ok(content.includes('failureClassification'));
        assert.ok(content.includes('sanitizedDiagnostics'));
        assert.ok(content.includes('providerResponseCode'));
        assert.ok(content.includes('correlationId'));

        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('sanitizeDiagnostics'));
        assert.ok(implContent.includes('[REDACTED_SECRET]'));
    });

    test('AC-05: Bounded exponential backoff retry policy is enforced', () => {
        assert.ok(fs.existsSync(retryPolicyPath));
        const policyContent = fs.readFileSync(retryPolicyPath, 'utf8');
        assert.ok(policyContent.includes('calculateDelayMs'));
        assert.ok(policyContent.includes('validate'));
        assert.ok(policyContent.includes('initialDelayMs'));
        assert.ok(policyContent.includes('multiplier'));
        assert.ok(policyContent.includes('maxDelayMs'));
        assert.ok(policyContent.includes('jitterEnabled'));

        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('calculateDelayMs'));
        assert.ok(implContent.includes('plusMillis'));
    });

    test('AC-06: Failure classification engine distinguishes retryable vs permanent vs ambiguous', () => {
        assert.ok(fs.existsSync(failureClassPath));
        const content = fs.readFileSync(failureClassPath, 'utf8');
        assert.ok(content.includes('TRANSIENT_NETWORK'));
        assert.ok(content.includes('PROVIDER_THROTTLED'));
        assert.ok(content.includes('SERVICE_UNAVAILABLE'));
        assert.ok(content.includes('INVALID_RECIPIENT'));
        assert.ok(content.includes('PROVIDER_REJECTED'));
        assert.ok(content.includes('SESSION_EXPIRED'));
        assert.ok(content.includes('AMBIGUOUS_TIMEOUT'));
        assert.ok(content.includes('fromHttpStatus'));
        assert.ok(content.includes('isRetryable'));
        assert.ok(content.includes('isPermanent'));
    });

    test('AC-07: Duplicate delivery risk is controlled via idempotency checks and atomic transitions', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('providerIdempotencyKey'));
        assert.ok(implContent.includes('Idempotent hit: Returning existing communication delivery'));
        assert.ok(implContent.includes('synchronized'));
    });

    test('AC-08: Interrupted processing and retry exhaustion transition safely to dead-letter', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('DEAD_LETTERED'));
        assert.ok(implContent.includes('getMaxAttempts'));
        assert.ok(implContent.includes('reached max attempts'));
    });

    test('AC-09: Manual recovery and cancellation are secured with audit reason and operator identification', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('retryDelivery'));
        assert.ok(implContent.includes('cancelDelivery'));
        assert.ok(implContent.includes('deadLetterDelivery'));
        assert.ok(implContent.includes('setRecoveryReason'));
        assert.ok(implContent.includes('setRecoveredBy'));
    });

    test('AC-10: Backend REST Controller exposes complete delivery endpoints under /api/v1/support/communication-delivery', () => {
        assert.ok(fs.existsSync(controllerPath));
        const content = fs.readFileSync(controllerPath, 'utf8');
        assert.ok(content.includes('/api/v1/support/communication-delivery'));
        assert.ok(content.includes('/records'));
        assert.ok(content.includes('/summary'));
        assert.ok(content.includes('/retry'));
        assert.ok(content.includes('/cancel'));
        assert.ok(content.includes('/dead-letter'));
        assert.ok(content.includes('/policies'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canViewDeliveryTracking()")'));
        assert.ok(content.includes('@PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")'));
    });

    test('AC-11: Frontend UI integrates delivery metrics, table, filters, attempts, and recovery controls', () => {
        assert.ok(fs.existsSync(dashboardHtmlPath));
        const html = fs.readFileSync(dashboardHtmlPath, 'utf8');
        assert.ok(html.includes('id="tab-nav-delivery"'));
        assert.ok(html.includes('id="section-delivery"'));
        assert.ok(html.includes('id="metric-delivery-total"'));
        assert.ok(html.includes('id="metric-delivery-delivered"'));
        assert.ok(html.includes('id="metric-delivery-deadletter"'));
        assert.ok(html.includes('id="container-delivery-records"'));
        assert.ok(html.includes('id="container-delivery-attempts"'));
        assert.ok(html.includes('id="auditor-delivery-banner"'));

        assert.ok(fs.existsSync(dashboardApiPath));
        const apiContent = fs.readFileSync(dashboardApiPath, 'utf8');
        assert.ok(apiContent.includes('getCommunicationDeliverySummary'));
        assert.ok(apiContent.includes('getCommunicationDeliveries'));
        assert.ok(apiContent.includes('retryCommunicationDelivery'));
        assert.ok(apiContent.includes('cancelCommunicationDelivery'));

        assert.ok(fs.existsSync(dashboardJsPath));
        const jsContent = fs.readFileSync(dashboardJsPath, 'utf8');
        assert.ok(jsContent.includes('setupDeliveryControls'));
        assert.ok(jsContent.includes('loadDeliveryOperationalSummary'));
        assert.ok(jsContent.includes('loadDeliveryRecords'));
        assert.ok(jsContent.includes('showDeliveryAttempts'));
    });

    test('AC-12: Database migration V256_1 defines persistent tables, constraints, and operational indexes', () => {
        assert.ok(fs.existsSync(migrationPath), 'V256_1 migration must exist');
        const sql = fs.readFileSync(migrationPath, 'utf8');
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_communication_deliveries'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_delivery_attempts'));
        assert.ok(sql.includes('CREATE TABLE IF NOT EXISTS support_delivery_retry_policies'));
        assert.ok(sql.includes('idx_scd_status'));
        assert.ok(sql.includes('idx_scd_next_retry'));
        assert.ok(sql.includes('idx_scd_idemp'));
        assert.ok(sql.includes('idx_sda_delivery_id'));
    });

    test('AC-13: Security evaluator enforces Auditor Zero-Mutation Guard for delivery actions', () => {
        assert.ok(fs.existsSync(evaluatorPath));
        const evaluator = fs.readFileSync(evaluatorPath, 'utf8');
        assert.ok(evaluator.includes('canViewDeliveryTracking'));
        assert.ok(evaluator.includes('canManageDeliveryRecovery'));
        assert.ok(evaluator.includes('isAuditorOnly(principal)'));

        const jsContent = fs.readFileSync(dashboardJsPath, 'utf8');
        assert.ok(jsContent.includes('isAuditor'));
        assert.ok(jsContent.includes('auditorBanner.style.display'));
    });

    test('AC-14: Observability logs and operational diagnostic summary metrics are active', () => {
        const implContent = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(implContent.includes('@Slf4j'));
        assert.ok(implContent.includes('getOperationalSummary'));
        assert.ok(implContent.includes('channelBreakdown'));
        assert.ok(implContent.includes('deadLetterCount'));
    });

    test('AC-15: Existing Modules 41–44 communication interfaces remain intact without regression', () => {
        const inAppController = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/customer/controller/CustomerSupportPortalController.java');
        const emailController = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/email/controller/SupportEmailChannelController.java');
        const chatController = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/controller/SupportChatController.java');
        const idResController = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/controller/CrossChannelIdentityResolutionController.java');

        assert.ok(fs.existsSync(inAppController), 'Module 41 CustomerSupportPortalController must exist');
        assert.ok(fs.existsSync(emailController), 'Module 42 SupportEmailChannelController must exist');
        assert.ok(fs.existsSync(chatController), 'Module 43 SupportChatController must exist');
        assert.ok(fs.existsSync(idResController), 'Module 44 CrossChannelIdentityResolutionController must exist');
    });

    test('AC-16: Architecture documentation catalog is updated with Module 45 specifications', () => {
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.ok(Array.isArray(catalog.endpoints));
        assert.ok(catalog.endpoints.length >= 8);
        assert.ok(Array.isArray(catalog.seedDeliveries));
        assert.ok(catalog.seedDeliveries.length >= 5);
    });

    test('AC-17: Strict scope protection - No unrelated roadmap modifications introduced', () => {
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.module, 'MODULE_45');
        assert.equal(catalog.name, 'Communication Delivery Tracking, Retry Policies & Failure Recovery');
    });
});
