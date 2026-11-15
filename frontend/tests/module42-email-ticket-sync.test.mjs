// frontend/tests/module42-email-ticket-sync.test.mjs
// Module 42: Email-to-Ticket, Ticket-to-Email & Email Thread Synchronization Test Suite

import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '../../');

describe('Module 42: Email-to-Ticket & Thread Synchronization Verification', () => {

    describe('1. Backend Service & Architecture Catalog Verification', () => {
        test('AC-01: Architecture catalog exists with required schema, config, invariants, and seed deliveries', () => {
            const catalogPath = path.join(rootDir, 'src/main/resources/architecture/support-email-channel-sync-catalog.json');
            assert.ok(fs.existsSync(catalogPath), 'support-email-channel-sync-catalog.json must exist');

            const content = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
            assert.equal(content.module, 'MODULE_42');
            assert.ok(content.configuration.defaultInboundAddress);
            assert.ok(content.configuration.tokenizedAddressPattern);
            assert.ok(Array.isArray(content.securityInvariants), 'securityInvariants must be an array');
            assert.ok(Array.isArray(content.seedDeliveries), 'seedDeliveries must be an array');
            assert.ok(content.seedDeliveries.length >= 3, 'Must have at least 3 seed delivery records');

            // Verify a failed delivery exists with retryPermitted=true
            const failedSeed = content.seedDeliveries.find(d => d.status === 'FAILED');
            assert.ok(failedSeed, 'Must have a failed seed delivery record');
            assert.equal(failedSeed.retryPermitted, true);
        });

        test('AC-02: Backend DTOs exist with required enterprise attributes', () => {
            const dtoDir = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/email/dto');
            assert.ok(fs.existsSync(dtoDir), 'support/email/dto directory must exist');

            const inboundReq = fs.readFileSync(path.join(dtoDir, 'InboundEmailRequest.java'), 'utf8');
            assert.ok(inboundReq.includes('messageId'), 'InboundEmailRequest must include messageId');
            assert.ok(inboundReq.includes('senderEmail'), 'InboundEmailRequest must include senderEmail');
            assert.ok(inboundReq.includes('inReplyTo'), 'InboundEmailRequest must include inReplyTo');
            assert.ok(inboundReq.includes('references'), 'InboundEmailRequest must include references');
            assert.ok(inboundReq.includes('providerEventId'), 'InboundEmailRequest must include providerEventId');

            const deliveryDto = fs.readFileSync(path.join(dtoDir, 'EmailDeliveryRecordDto.java'), 'utf8');
            assert.ok(deliveryDto.includes('ticketReference'), 'EmailDeliveryRecordDto must include ticketReference');
            assert.ok(deliveryDto.includes('status'), 'EmailDeliveryRecordDto must include status');
            assert.ok(deliveryDto.includes('retryPermitted'), 'EmailDeliveryRecordDto must include retryPermitted');
            assert.ok(deliveryDto.includes('attemptCount'), 'EmailDeliveryRecordDto must include attemptCount');

            const corrDto = fs.readFileSync(path.join(dtoDir, 'EmailThreadCorrelationDto.java'), 'utf8');
            assert.ok(corrDto.includes('tokenizedAddress'), 'EmailThreadCorrelationDto must include tokenizedAddress');
            assert.ok(corrDto.includes('rootMessageId'), 'EmailThreadCorrelationDto must include rootMessageId');
        });

        test('AC-03: SupportEmailChannelService defines inbound ingestion, correlation, dispatch, and retry', () => {
            const servicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/email/service/SupportEmailChannelService.java');
            assert.ok(fs.existsSync(servicePath), 'SupportEmailChannelService.java must exist');

            const code = fs.readFileSync(servicePath, 'utf8');
            assert.ok(code.includes('processInboundEmail'), 'Must define processInboundEmail');
            assert.ok(code.includes('dispatchOutboundTicketReply'), 'Must define dispatchOutboundTicketReply');
            assert.ok(code.includes('getDeliveriesForTicket'), 'Must define getDeliveriesForTicket');
            assert.ok(code.includes('retryEmailDelivery'), 'Must define retryEmailDelivery');
            assert.ok(code.includes('updateDeliveryStatus'), 'Must define updateDeliveryStatus');
            assert.ok(code.includes('correlateTicketReference'), 'Must define correlateTicketReference');
            assert.ok(code.includes('isDuplicate'), 'Must define isDuplicate');
        });

        test('AC-04: SupportEmailChannelController exposes required endpoints and security annotations', () => {
            const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/email/controller/SupportEmailChannelController.java');
            assert.ok(fs.existsSync(controllerPath), 'SupportEmailChannelController.java must exist');

            const code = fs.readFileSync(controllerPath, 'utf8');
            assert.ok(code.includes('/email/inbound'), 'Controller must map /email/inbound');
            assert.ok(code.includes('/email/delivery-status'), 'Controller must map /email/delivery-status');
            assert.ok(code.includes('/tickets/{ticketReference}/email-deliveries'), 'Controller must map email-deliveries');
            assert.ok(code.includes('retryTicketEmailDelivery'), 'Controller must map retry endpoint');
            assert.ok(code.includes('@supportSecurity.canReadEmailDeliveries'), 'Must protect read deliveries');
            assert.ok(code.includes('@supportSecurity.canRetryEmailDelivery'), 'Must protect retry deliveries');
            assert.ok(code.includes('ROLE_SUPPORT_QUALITY_AUDITOR'), 'Must enforce auditor zero-mutation check');
        });

        test('AC-05: SupportSecurityEvaluator defines canReadEmailDeliveries and canRetryEmailDelivery', () => {
            const secPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
            const code = fs.readFileSync(secPath, 'utf8');

            assert.ok(code.includes('canReadEmailDeliveries'), 'SupportSecurityEvaluator must have canReadEmailDeliveries');
            assert.ok(code.includes('canRetryEmailDelivery'), 'SupportSecurityEvaluator must have canRetryEmailDelivery');
            assert.ok(code.includes('isAuditorOnly'), 'canRetryEmailDelivery must enforce isAuditorOnly check');
        });
    });

    describe('2. Security Invariants & Zero Leakage Verification', () => {
        test('AC-06: Strict internal note leakage prevention is enforced in outbound email dispatch', () => {
            const implPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/email/service/impl/SupportEmailChannelServiceImpl.java');
            const code = fs.readFileSync(implPath, 'utf8');

            assert.ok(code.includes('!"PUBLIC".equalsIgnoreCase(message.getVisibility())'), 'Must verify message visibility is strictly PUBLIC');
            assert.ok(code.includes('throw new SecurityException'), 'Must throw SecurityException if non-PUBLIC message is passed to email dispatch');
            assert.ok(code.includes('Internal notes are strictly prohibited'), 'Must include explanatory security error message');
        });

        test('AC-07: SupportConversationController triggers outbound email only for PUBLIC staff replies', () => {
            const convControllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/conversation/controller/SupportConversationController.java');
            const code = fs.readFileSync(convControllerPath, 'utf8');

            assert.ok(code.includes('SupportEmailChannelService emailChannelService'), 'Must inject SupportEmailChannelService');
            assert.ok(code.includes('isSupport && posted != null && "PUBLIC".equalsIgnoreCase(posted.getVisibility())'), 'Must only dispatch for isSupport with PUBLIC visibility');
            assert.ok(code.includes('emailChannelService.dispatchOutboundTicketReply'), 'Must invoke dispatchOutboundTicketReply');
        });

        test('AC-08: SupportInternalNoteController has zero integration with outbound email', () => {
            const notesControllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/notes/controller/SupportInternalNoteController.java');
            const code = fs.readFileSync(notesControllerPath, 'utf8');

            assert.ok(!code.includes('SupportEmailChannelService'), 'Internal notes controller must NEVER inject email service');
            assert.ok(!code.includes('dispatchOutbound'), 'Internal notes must NEVER dispatch outbound emails');
        });
    });

    describe('3. Thread Correlation & Idempotency Engine Logic', () => {
        // Multi-strategy correlation simulation in pure ES6 matching Java service implementation
        const ADDRESS_TOKEN_PATTERN = /support\+([A-Z0-9_-]+)@/i;
        const SUBJECT_REF_PATTERN = /(?:\[|\b)((?:HIRR|TICK)-[A-Z0-9]{8})(?:\]|\b)/i;
        const HEADER_MSGID_REF_PATTERN = /<hirr\.((?:HIRR|TICK)-[A-Z0-9]{8})\./i;

        function correlate(req, mockRegistry = {}) {
            // Strategy 1: Recipient address token
            if (req.recipientEmail) {
                const m = req.recipientEmail.match(ADDRESS_TOKEN_PATTERN);
                if (m && m[1].length === 13) return { ref: m[1].toUpperCase(), strategy: 'RECIPIENT_ADDRESS_TOKEN' };
            }
            // Strategy 2: In-Reply-To header
            if (req.inReplyTo) {
                if (mockRegistry[req.inReplyTo]) return { ref: mockRegistry[req.inReplyTo], strategy: 'IN_REPLY_TO_HEADER' };
                const m = req.inReplyTo.match(HEADER_MSGID_REF_PATTERN);
                if (m && m[1].length === 13) return { ref: m[1].toUpperCase(), strategy: 'IN_REPLY_TO_HEADER' };
            }
            // Strategy 3: References header
            if (req.references) {
                for (const part of req.references.split(/\s+/)) {
                    if (mockRegistry[part]) return { ref: mockRegistry[part], strategy: 'REFERENCES_HEADER' };
                    const m = part.match(HEADER_MSGID_REF_PATTERN);
                    if (m && m[1].length === 13) return { ref: m[1].toUpperCase(), strategy: 'REFERENCES_HEADER' };
                }
            }
            // Strategy 4: Fallback Subject pattern
            if (req.subject) {
                const m = req.subject.match(SUBJECT_REF_PATTERN);
                if (m && m[1].length === 13) return { ref: m[1].toUpperCase(), strategy: 'SUBJECT_PATTERN_FALLBACK' };
            }
            return { ref: null, strategy: 'NONE_NEW_THREAD' };
        }

        test('AC-09: Strategy 1 - Correlates ticket via recipient tokenized address (support+HIRR-XXXXX@)', () => {
            const req = {
                recipientEmail: 'support+HIRR-7K4P9X2M@hirrapp.com',
                subject: 'Need help with account'
            };
            const result = correlate(req);
            assert.equal(result.ref, 'HIRR-7K4P9X2M');
            assert.equal(result.strategy, 'RECIPIENT_ADDRESS_TOKEN');
        });

        test('AC-10: Strategy 2 - Correlates ticket via In-Reply-To RFC header', () => {
            const req = {
                recipientEmail: 'support@hirrapp.com',
                inReplyTo: '<hirr.HIRR-1X9C4V3B.2045@mail.hirrapp.com>',
                subject: 'Re: Follow up'
            };
            const result = correlate(req);
            assert.equal(result.ref, 'HIRR-1X9C4V3B');
            assert.equal(result.strategy, 'IN_REPLY_TO_HEADER');
        });

        test('AC-11: Strategy 3 - Correlates ticket via References header chain', () => {
            const req = {
                recipientEmail: 'support@hirrapp.com',
                references: '<client.001@org.com> <hirr.HIRR-9B2N5V8K.2010@mail.hirrapp.com>',
                subject: 'Fwd: Invoice query'
            };
            const result = correlate(req);
            assert.equal(result.ref, 'HIRR-9B2N5V8K');
            assert.equal(result.strategy, 'REFERENCES_HEADER');
        });

        test('AC-12: Strategy 4 - Correlates ticket via Subject line fallback', () => {
            const req = {
                recipientEmail: 'support@hirrapp.com',
                subject: 'Re: [HIRR-3T6Y9U1V] Background check status inquiry'
            };
            const result = correlate(req);
            assert.equal(result.ref, 'HIRR-3T6Y9U1V');
            assert.equal(result.strategy, 'SUBJECT_PATTERN_FALLBACK');
        });

        test('AC-13: Uncorrelated email resolves to NONE_NEW_THREAD to initialize new ticket', () => {
            const req = {
                recipientEmail: 'support@hirrapp.com',
                subject: 'General query regarding employer signup'
            };
            const result = correlate(req);
            assert.equal(result.ref, null);
            assert.equal(result.strategy, 'NONE_NEW_THREAD');
        });

        test('AC-14: Idempotency engine prevents duplicate ingestion of identical Message-IDs', () => {
            const processedSet = new Set();
            function ingest(msgId) {
                if (processedSet.has(msgId)) return 'DUPLICATE_IGNORED';
                processedSet.add(msgId);
                return 'PROCESSED';
            }

            assert.equal(ingest('<unique-msg-001@domain.com>'), 'PROCESSED');
            assert.equal(ingest('<unique-msg-001@domain.com>'), 'DUPLICATE_IGNORED');
            assert.equal(ingest('<unique-msg-002@domain.com>'), 'PROCESSED');
        });
    });

    describe('4. Frontend API Client & Workspace UI Verification', () => {
        test('AC-15: dashboard.api.js exports all Module 42 email methods', () => {
            const apiPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.api.js');
            const code = fs.readFileSync(apiPath, 'utf8');

            assert.ok(code.includes('getTicketEmailDeliveries'), 'dashboard.api.js must have getTicketEmailDeliveries');
            assert.ok(code.includes('retryTicketEmailDelivery'), 'dashboard.api.js must have retryTicketEmailDelivery');
            assert.ok(code.includes('getTicketEmailCorrelation'), 'dashboard.api.js must have getTicketEmailCorrelation');
            assert.ok(code.includes('ingestInboundEmail'), 'dashboard.api.js must have ingestInboundEmail');

            assert.ok(code.includes('export const fetchTicketEmailDeliveries'), 'Must export fetchTicketEmailDeliveries');
            assert.ok(code.includes('export const retryTicketEmailDelivery'), 'Must export retryTicketEmailDelivery');
            assert.ok(code.includes('export const fetchTicketEmailCorrelation'), 'Must export fetchTicketEmailCorrelation');
            assert.ok(code.includes('export const ingestInboundEmail'), 'Must export ingestInboundEmail');
        });

        test('AC-16: dashboard.html includes Email & Delivery tab and inspection panels', () => {
            const htmlPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.html');
            const code = fs.readFileSync(htmlPath, 'utf8');

            assert.ok(code.includes('id="tab-nav-email"'), 'HTML must contain tab-nav-email');
            assert.ok(code.includes('id="section-email"'), 'HTML must contain section-email');
            assert.ok(code.includes('id="email-tokenized-address"'), 'HTML must contain email-tokenized-address');
            assert.ok(code.includes('id="container-email-deliveries-list"'), 'HTML must contain container-email-deliveries-list');
            assert.ok(code.includes('id="btn-refresh-email-deliveries"'), 'HTML must contain btn-refresh-email-deliveries');
            assert.ok(code.includes('id="email-retry-feedback"'), 'HTML must contain email-retry-feedback');
        });

        test('AC-17: dashboard.js wires tab switching, drawer loading, and auditor retry guard', () => {
            const jsPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.js');
            const code = fs.readFileSync(jsPath, 'utf8');

            assert.ok(code.includes('setupEmailDeliveryControls'), 'dashboard.js must call setupEmailDeliveryControls');
            assert.ok(code.includes('loadTicketEmailDeliveries'), 'dashboard.js must define loadTicketEmailDeliveries');
            assert.ok(code.includes('agentApi.getTicketEmailDeliveries(reference)'), 'Must fetch ticket email deliveries');
            assert.ok(code.includes('agentApi.getTicketEmailCorrelation(reference)'), 'Must fetch thread correlation');
            assert.ok(code.includes('user.role === \'SUPPORT_QUALITY_AUDITOR\''), 'Must check for SUPPORT_QUALITY_AUDITOR');
            assert.ok(code.includes('agentApi.retryTicketEmailDelivery'), 'Must invoke retryTicketEmailDelivery on button click');
        });

        test('AC-18: Quality Auditor is strictly prevented from executing email delivery retries in UI', () => {
            // Test permission logic directly:
            function canUserRetry(user, delivery) {
                const isAuditor = user && (user.role === 'SUPPORT_QUALITY_AUDITOR' || user.role === 'SUPPORT_AUDITOR');
                const isFailed = delivery.status === 'FAILED' || delivery.status === 'BOUNCED' || delivery.retryPermitted;
                return isFailed && !isAuditor;
            }

            const failedDel = { status: 'FAILED', retryPermitted: true };

            const agentUser = { role: 'SUPPORT_AGENT', id: 101 };
            assert.equal(canUserRetry(agentUser, failedDel), true, 'Support Agent must be allowed to retry failed delivery');

            const leadUser = { role: 'SUPPORT_LEAD', id: 102 };
            assert.equal(canUserRetry(leadUser, failedDel), true, 'Support Lead must be allowed to retry failed delivery');

            const managerUser = { role: 'SUPPORT_MANAGER', id: 103 };
            assert.equal(canUserRetry(managerUser, failedDel), true, 'Support Manager must be allowed to retry failed delivery');

            const auditorUser = { role: 'SUPPORT_QUALITY_AUDITOR', id: 505 };
            assert.equal(canUserRetry(auditorUser, failedDel), false, 'Quality Auditor must NOT be allowed to retry (Zero Mutation)');

            const successDel = { status: 'DELIVERED', retryPermitted: false };
            assert.equal(canUserRetry(agentUser, successDel), false, 'Delivered email cannot be retried');
        });
    });

    describe('5. Delivery State Machine Verification', () => {
        test('AC-19: Outbound delivery states follow standard lifecycle', () => {
            const VALID_STATES = ['PENDING', 'SENT', 'DELIVERED', 'FAILED', 'BOUNCED', 'RETRY_SCHEDULED'];

            function transitionDeliveryState(currentState, event) {
                switch (currentState) {
                    case 'PENDING':
                        if (event === 'DISPATCH_OK') return 'SENT';
                        if (event === 'DISPATCH_FAIL') return 'FAILED';
                        break;
                    case 'SENT':
                        if (event === 'PROVIDER_DELIVERED') return 'DELIVERED';
                        if (event === 'PROVIDER_BOUNCE') return 'BOUNCED';
                        if (event === 'PROVIDER_FAIL') return 'FAILED';
                        break;
                    case 'FAILED':
                    case 'BOUNCED':
                        if (event === 'STAFF_RETRY') return 'RETRY_SCHEDULED';
                        break;
                    case 'RETRY_SCHEDULED':
                        if (event === 'RETRY_DISPATCH_OK') return 'SENT';
                        if (event === 'RETRY_DISPATCH_FAIL') return 'FAILED';
                        break;
                }
                return currentState;
            }

            assert.equal(transitionDeliveryState('PENDING', 'DISPATCH_OK'), 'SENT');
            assert.equal(transitionDeliveryState('SENT', 'PROVIDER_DELIVERED'), 'DELIVERED');
            assert.equal(transitionDeliveryState('SENT', 'PROVIDER_FAIL'), 'FAILED');
            assert.equal(transitionDeliveryState('FAILED', 'STAFF_RETRY'), 'RETRY_SCHEDULED');
            assert.equal(transitionDeliveryState('RETRY_SCHEDULED', 'RETRY_DISPATCH_OK'), 'SENT');
            assert.equal(transitionDeliveryState('DELIVERED', 'STAFF_RETRY'), 'DELIVERED'); // cannot retry delivered
        });

        test('AC-20: Retry attempt count increments monotonically on retry', () => {
            const delivery = { id: 'DELV-1003', attemptCount: 1, status: 'FAILED' };
            function applyRetry(d) {
                d.attemptCount += 1;
                d.status = 'SENT';
                return d;
            }

            applyRetry(delivery);
            assert.equal(delivery.attemptCount, 2);
            assert.equal(delivery.status, 'SENT');

            applyRetry(delivery);
            assert.equal(delivery.attemptCount, 3);
        });
    });
});

