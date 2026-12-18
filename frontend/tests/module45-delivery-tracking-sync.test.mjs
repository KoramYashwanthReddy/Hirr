import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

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

    test('Module 45 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
        assertSupportModuleReactSurface({ roles: ["support-agent"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
    });
});
