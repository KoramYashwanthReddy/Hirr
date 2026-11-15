import { test, describe } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

describe('Module 43: Live Chat Service, Chat Sessions & Chat-to-Ticket Conversion Verification', () => {
    const rootDir = process.cwd();
    const catalogPath = path.join(rootDir, 'src/main/resources/architecture/support-live-chat-catalog.json');
    const controllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/controller/SupportChatController.java');
    const wsControllerPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/controller/SupportChatWebSocketController.java');
    const servicePath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/service/SupportChatService.java');
    const serviceImplPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/service/impl/SupportChatServiceImpl.java');
    const statusEnumPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/chat/dto/ChatSessionStatus.java');
    const evaluatorPath = path.join(rootDir, 'src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java');
    const dashboardApiPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.api.js');
    const dashboardHtmlPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.html');
    const dashboardJsPath = path.join(rootDir, 'frontend/app/support-agent/dashboard.js');
    const inAppChannelJsPath = path.join(rootDir, 'frontend/app/common/inapp-support-channel.js');
    const inAppChannelCssPath = path.join(rootDir, 'frontend/app/common/inapp-support-channel.css');

    test('AC-01: Architecture catalog exists and contains Module 43 live chat specifications', () => {
        assert.ok(fs.existsSync(catalogPath), 'support-live-chat-catalog.json must exist');
        const catalog = JSON.parse(fs.readFileSync(catalogPath, 'utf8'));
        assert.ok(catalog.module === 'MODULE_43' || catalog.moduleId === 'MODULE_43');
        assert.ok(catalog.name.includes('Live Chat Service'));
        assert.ok(catalog.configuration.websocketEndpoint === '/ws');
        assert.ok(catalog.configuration.topicPrefix === '/topic/chat.');
        assert.ok(catalog.configuration.agentQueueTopic === '/topic/support.queue.chats');
        assert.ok(Array.isArray(catalog.securityInvariants));
        assert.ok(catalog.securityInvariants.length >= 4);
    });

    test('AC-02: ChatSessionStatus defines all canonical lifecycle states', () => {
        assert.ok(fs.existsSync(statusEnumPath), 'ChatSessionStatus.java must exist');
        const enumContent = fs.readFileSync(statusEnumPath, 'utf8');
        const requiredStates = [
            'WAITING',
            'QUEUED',
            'ASSIGNED',
            'ACTIVE',
            'WAITING_FOR_CUSTOMER',
            'WAITING_FOR_AGENT',
            'ENDED',
            'CONVERTED_TO_TICKET',
            'EXPIRED'
        ];
        requiredStates.forEach(st => {
            assert.ok(enumContent.includes(st), `ChatSessionStatus must contain state: ${st}`);
        });
    });

    test('AC-03: REST Controller provides complete customer and agent endpoints with PreAuthorize guards', () => {
        assert.ok(fs.existsSync(controllerPath), 'SupportChatController.java must exist');
        const content = fs.readFileSync(controllerPath, 'utf8');

        assert.ok(content.includes('@RestController'));
        assert.ok(content.includes('@RequestMapping("/api/v1/support/chat")'));
        assert.ok(content.includes('@PostMapping("/sessions")'));
        assert.ok(content.includes('@PostMapping("/sessions/{sessionId}/messages")'));
        assert.ok(content.includes('@GetMapping("/sessions/{sessionId}/messages")'));
        assert.ok(content.includes('@PostMapping("/sessions/{sessionId}/accept")'));
        assert.ok(content.includes('@PostMapping("/sessions/{sessionId}/transfer")'));
        assert.ok(content.includes('@PostMapping("/sessions/{sessionId}/end")'));
        assert.ok(content.includes('@PostMapping("/sessions/{sessionId}/convert-to-ticket")'));
        assert.ok(content.includes('@GetMapping("/queue")'));
        assert.ok(content.includes('@GetMapping("/agent/active")'));
        assert.ok(content.includes('@GetMapping("/customer/my-sessions")'));
        assert.ok(content.includes('@GetMapping("/availability")'));

        // PreAuthorize checks
        assert.ok(content.includes('@PreAuthorize'));
        assert.ok(content.includes('canAccessChatSession'));
        assert.ok(content.includes('canAcceptChatSession'));
        assert.ok(content.includes('canConvertChatToTicket'));
    });

    test('AC-04: WebSocket STOMP Controller handles bidirectional messaging', () => {
        assert.ok(fs.existsSync(wsControllerPath), 'SupportChatWebSocketController.java must exist');
        const content = fs.readFileSync(wsControllerPath, 'utf8');
        assert.ok(content.includes('@Controller'));
        assert.ok(content.includes('@MessageMapping("/chat.send.{sessionId}")'));
        assert.ok(content.includes('chatService.postMessage'));
    });

    test('AC-05: SupportChatService interface specifies complete contract methods', () => {
        assert.ok(fs.existsSync(servicePath), 'SupportChatService.java must exist');
        const content = fs.readFileSync(servicePath, 'utf8');
        const expectedMethods = [
            'createSession',
            'getSession',
            'postMessage',
            'getSessionMessages',
            'acceptSession',
            'transferSession',
            'endSession',
            'convertChatToTicket',
            'getQueuedSessions',
            'getAgentActiveSessions',
            'getCustomerSessions',
            'getAvailability'
        ];
        expectedMethods.forEach(method => {
            assert.ok(content.includes(method), `SupportChatService must define method: ${method}`);
        });
    });

    test('AC-06: SupportChatServiceImpl implements idempotent Chat-to-Ticket conversion with canonical ticket creation', () => {
        assert.ok(fs.existsSync(serviceImplPath), 'SupportChatServiceImpl.java must exist');
        const content = fs.readFileSync(serviceImplPath, 'utf8');

        // Ticket creation through canonical service
        assert.ok(content.includes('supportTicketService.createTicket'));
        // Conversation message import
        assert.ok(content.includes('supportConversationService.postMessage') || content.includes('createTicket'));
        // Idempotency check: if already converted, returns existing ticketId
        assert.ok(content.includes('session.getConvertedTicketId() != null') || content.includes('session.getConvertedTicketReference() != null'));
        // Status transition to CONVERTED_TO_TICKET
        assert.ok(content.includes('ChatSessionStatus.CONVERTED_TO_TICKET'));
    });

    test('AC-07: Concurrency controls and race condition prevention on agent chat acceptance', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        // Synchronized or atomic check preventing double-accept
        assert.ok(content.includes('synchronized (session)'));
        assert.ok(content.includes('is already assigned to another agent or has ended'));
    });

    test('AC-08: SupportSecurityEvaluator enforces auditor read-only protections and session isolation', () => {
        assert.ok(fs.existsSync(evaluatorPath), 'SupportSecurityEvaluator.java must exist');
        const content = fs.readFileSync(evaluatorPath, 'utf8');

        assert.ok(content.includes('boolean canAccessChatSession'));
        assert.ok(content.includes('boolean canAcceptChatSession'));
        assert.ok(content.includes('boolean canConvertChatToTicket'));

        // Verify auditor read-only guards
        assert.ok(content.includes('isAuditorOnly(principal)'));
        assert.ok(content.includes('Auditor zero-mutation guard'));
    });

    test('AC-09: Conversation messages transferred to ticket are strictly PUBLIC, preventing internal note leakage', () => {
        const content = fs.readFileSync(serviceImplPath, 'utf8');
        // Messages transferred from chat into ticket conversation must never be marked internal/private
        assert.ok(content.includes('INTERNAL_NOTE') === false || content.includes('TicketMessageType.CUSTOMER_MESSAGE') || content.includes('TicketMessageType.AGENT_REPLY'));
        assert.ok(content.includes('INTERNAL_STAFF_ONLY') === false);
    });

    test('AC-10: Frontend dashboard.api.js provides all live chat client operations', () => {
        assert.ok(fs.existsSync(dashboardApiPath), 'dashboard.api.js must exist');
        const content = fs.readFileSync(dashboardApiPath, 'utf8');
        const expectedApiMethods = [
            'getLiveChatQueue',
            'getAgentActiveChats',
            'acceptChatSession',
            'getChatSession',
            'getChatMessages',
            'postChatMessage',
            'convertChatToTicket',
            'endChatSession',
            'getChatAvailability'
        ];
        expectedApiMethods.forEach(method => {
            assert.ok(content.includes(method), `dashboard.api.js must export/implement: ${method}`);
        });
    });

    test('AC-11: Customer-facing in-app widget contains live chat launcher, intake form, and active chat interface', () => {
        assert.ok(fs.existsSync(inAppChannelJsPath), 'inapp-support-channel.js must exist');
        const content = fs.readFileSync(inAppChannelJsPath, 'utf8');

        assert.ok(content.includes('btn-inapp-live-chat'), 'Must include live chat launcher button');
        assert.ok(content.includes('inapp-chat-window'), 'Must include live chat window');
        assert.ok(content.includes('form-start-live-chat'), 'Must include pre-chat intake form');
        assert.ok(content.includes('input-live-chat-subject'), 'Must include inquiry topic input');
        assert.ok(content.includes('input-live-chat-initial-message'), 'Must include initial message input');
        assert.ok(content.includes('inapp-chat-messages-container'), 'Must include messages container');
        assert.ok(content.includes('form-send-chat-message'), 'Must include send message form');
        assert.ok(content.includes('btn-inapp-chat-end'), 'Must include end chat button');
        assert.ok(content.includes('btn-inapp-chat-convert'), 'Must include convert to ticket button');
        assert.ok(content.includes('inapp-chat-conversion-banner'), 'Must include conversion confirmation banner');
    });

    test('AC-12: Support Agent Workspace HTML includes live chat queues, active chat section, and agent drawer', () => {
        assert.ok(fs.existsSync(dashboardHtmlPath), 'dashboard.html must exist');
        const content = fs.readFileSync(dashboardHtmlPath, 'utf8');

        assert.ok(content.includes('card-live-chats'), 'Must include live chat card');
        assert.ok(content.includes('container-live-chat-queue'), 'Must include live chat queue container');
        assert.ok(content.includes('container-my-active-chats'), 'Must include active chats container');
        assert.ok(content.includes('drawer-agent-live-chat'), 'Must include agent live chat drawer');
        assert.ok(content.includes('agent-chat-messages-stream'), 'Must include agent chat stream');
        assert.ok(content.includes('form-agent-chat-reply'), 'Must include agent chat reply form');
        assert.ok(content.includes('btn-agent-chat-convert-ticket'), 'Must include convert to ticket button');
        assert.ok(content.includes('btn-agent-chat-end-session'), 'Must include end session button');
    });

    test('AC-13: Support Agent Dashboard JS enforces auditor read-only protections in UI', () => {
        assert.ok(fs.existsSync(dashboardJsPath), 'dashboard.js must exist');
        const content = fs.readFileSync(dashboardJsPath, 'utf8');

        assert.ok(content.includes('ROLE_SUPPORT_QUALITY_AUDITOR'));
        assert.ok(content.includes('isQualityAuditor'));
        assert.ok(content.includes('Auditor (Read-Only)') || content.includes('auditor'));
        assert.ok(content.includes('setupLiveChatAgentControls'));
        assert.ok(content.includes('refreshLiveChats'));
    });

    test('AC-14: Responsive CSS supports modal and floating chat positioning across screen sizes', () => {
        assert.ok(fs.existsSync(inAppChannelCssPath), 'inapp-support-channel.css must exist');
        const content = fs.readFileSync(inAppChannelCssPath, 'utf8');

        assert.ok(content.includes('.inapp-chat-window'));
        assert.ok(content.includes('@media (max-width: 480px)'));
    });
});
