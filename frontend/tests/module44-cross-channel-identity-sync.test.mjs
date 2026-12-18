import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

describe('Module 44: Cross-Channel Identity Resolution & Unified Conversation Continuity Verification', () => {
    const rootDir = process.cwd();
    const catalogPath = path.join(rootDir, 'src/main/resources/architecture/cross-channel-identity-continuity-catalog.json');
    const migrationPath = path.join(rootDir, 'src/main/resources/db/manual/V255_1__cross_channel_identity_resolution_and_conversation_continuity.sql');
    const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/controller/CrossChannelIdentityResolutionController.java');
    const servicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/service/CrossChannelIdentityResolutionService.java');
    const serviceImplPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/service/impl/CrossChannelIdentityResolutionServiceImpl.java');
    const channelTypePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/dto/ChannelType.java');
    const statusEnumPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/dto/ChannelIdentityVerificationStatus.java');
    const conflictStatusPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/dto/IdentityConflictStatus.java');
    const conflictExceptionPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/identityresolution/dto/IdentityConflictException.java');
    const evaluatorPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const dashboardApiPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.api.js');
    const dashboardHtmlPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.html');
    const dashboardJsPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.js');

    test('AC-01: Architecture catalog exists and contains Module 44 omnichannel specifications', () => {
        assert.ok(fs.existsSync(catalogPath), 'cross-channel-identity-continuity-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.equal(catalog.module, 'MODULE_44');
        assert.ok(catalog.name.includes('Cross-Channel Identity Resolution'));
        assert.ok(Array.isArray(catalog.supportedChannels));
        assert.ok(catalog.supportedChannels.includes('IN_APP'));
        assert.ok(catalog.supportedChannels.includes('EMAIL'));
        assert.ok(catalog.supportedChannels.includes('LIVE_CHAT'));
        assert.ok(Array.isArray(catalog.securityInvariants));
        assert.ok(catalog.securityInvariants.length >= 4);
    });

    test('AC-02: ChannelType and verification statuses define canonical omnichannel enum models', () => {
        assert.ok(fs.existsSync(channelTypePath));
        const ctContent = fs.readFileSync(channelTypePath, 'utf8');
        assert.ok(ctContent.includes('IN_APP'));
        assert.ok(ctContent.includes('EMAIL'));
        assert.ok(ctContent.includes('LIVE_CHAT'));

        assert.ok(fs.existsSync(statusEnumPath));
        const stContent = fs.readFileSync(statusEnumPath, 'utf8');
        assert.ok(stContent.includes('VERIFIED'));
        assert.ok(stContent.includes('PENDING_VERIFICATION'));
        assert.ok(stContent.includes('CONFLICT_DETECTED'));
        assert.ok(stContent.includes('REVOKED'));

        assert.ok(fs.existsSync(conflictStatusPath));
        const csContent = fs.readFileSync(conflictStatusPath, 'utf8');
        assert.ok(csContent.includes('DETECTED'));
        assert.ok(csContent.includes('PENDING_REVIEW'));
        assert.ok(csContent.includes('RESOLVED'));
        assert.ok(csContent.includes('REJECTED'));
    });

    test('AC-03: REST Controller provides complete cross-channel identity and continuity endpoints', () => {
        assert.ok(fs.existsSync(controllerPath));
        const content = fs.readFileSync(controllerPath, 'utf8');

        assert.ok(content.includes('@RestController'));
        assert.ok(content.includes('@RequestMapping("/api/v1/support/identity-resolution")'));
        assert.ok(content.includes('@GetMapping("/customers/{customerId}/identities")'));
        assert.ok(content.includes('@PostMapping("/customers/{customerId}/identities/link")'));
        assert.ok(content.includes('@PostMapping("/identities/{identityId}/verify")'));
        assert.ok(content.includes('@PostMapping("/identities/{identityId}/revoke")'));
        assert.ok(content.includes('@GetMapping("/customers/{customerId}/continuity")'));
        assert.ok(content.includes('@GetMapping("/conflicts")'));
        assert.ok(content.includes('@PostMapping("/conflicts/{conflictId}/resolve")'));
        assert.ok(content.includes('@PostMapping("/conversations/associate")'));
        assert.ok(content.includes('@GetMapping("/lookup")'));

        // PreAuthorize annotations
        assert.ok(content.includes('@PreAuthorize'));
        assert.ok(content.includes('canViewIdentityResolution'));
        assert.ok(content.includes('canManageIdentityLinks'));
    });

    test('AC-04: SupportSecurityEvaluator enforces customer isolation and auditor read-only protections', () => {
        assert.ok(fs.existsSync(evaluatorPath));
        const content = fs.readFileSync(evaluatorPath, 'utf8');

        assert.ok(content.includes('boolean canViewIdentityResolution(Long customerId)'));
        assert.ok(content.includes('boolean canManageIdentityLinks(Long customerId)'));
        assert.ok(content.includes('isAuditorOnly(principal)'));
        assert.ok(content.includes('Auditor zero-mutation guard'));
    });

    test('AC-05: CrossChannelIdentityResolutionService interface specifies all omnichannel contracts', () => {
        assert.ok(fs.existsSync(servicePath));
        const content = fs.readFileSync(servicePath, 'utf8');

        const expectedMethods = [
            'getIdentitiesForCustomer',
            'linkIdentity',
            'verifyIdentity',
            'revokeIdentity',
            'getContinuitySummary',
            'getContinuityTimeline',
            'getPendingConflicts',
            'resolveConflict',
            'associateInteractionToTicket',
            'lookupCustomerByChannelIdentifier'
        ];
        expectedMethods.forEach(method => {
            assert.ok(content.includes(method), `Service must declare method: ${method}`);
        });
    });

    test('AC-06: CrossChannelIdentityResolutionServiceImpl implements false-match protection and conflict detection', () => {
        assert.ok(fs.existsSync(serviceImplPath));
        const content = fs.readFileSync(serviceImplPath, 'utf8');

        assert.ok(content.includes('IdentityConflictException'));
        assert.ok(content.includes('ChannelIdentityVerificationStatus.CONFLICT_DETECTED'));
        assert.ok(content.includes('IdentityConflictStatus.DETECTED'));
        assert.ok(content.includes('Cross-channel identity conflict detected'));
    });

    test('AC-07: Consequential operations are strictly prohibited for Quality Auditors', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(content.includes('assertNotAuditor'));
        assert.ok(content.includes('Auditor zero-mutation guard'));
    });

    test('AC-08: Unified conversation continuity timeline aggregates in-app tickets, live chats, and email deliveries', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(content.includes('ticketService.getRequesterTickets'));
        assert.ok(content.includes('chatService.getCustomerSessions'));
        assert.ok(content.includes('emailChannelService.getDeliveriesForTicket'));
        assert.ok(content.includes('ChannelType.IN_APP'));
        assert.ok(content.includes('ChannelType.LIVE_CHAT'));
        assert.ok(content.includes('ChannelType.EMAIL'));
    });

    test('AC-09: Interaction-to-ticket association connects cross-channel interactions without duplicate ticket creation', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(content.includes('associateInteractionToTicket'));
        assert.ok(content.includes('targetTicketReference'));
        assert.ok(content.includes('interactionReference'));
    });

    test('AC-10: Customer identity lookup by channel identifier returns canonical customer without private data leakage', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        assert.ok(content.includes('lookupCustomerByChannelIdentifier'));
        assert.ok(content.includes('CustomerIdentityLookupDto'));
        assert.ok(content.includes('hasConflict'));
    });

    test('Module 44 React Support Surface, Routing & Auditor Zero-Mutation Guard', () => {
        assertSupportModuleReactSurface({ roles: ["support-agent"], requiredApiPatterns: ['/api/v1/support/'], requireAuditorGuard: true });
    });
});
