package com.hyrrapp.modules.support.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.queue.dto.AddQueueMemberRequest;
import com.hyrrapp.modules.support.queue.dto.CreateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.dto.UpdateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.service.impl.SupportQueueServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SupportQueueService Tests - Queue Management & Membership Isolation")
class SupportQueueServiceTest {

    private SupportQueueServiceImpl queueService;

    @BeforeEach
    void setUp() {
        queueService = new SupportQueueServiceImpl(new ObjectMapper());
        queueService.init();
    }

    @Test
    @DisplayName("Should load standard queues from catalog successfully on startup")
    void testStandardCatalogInitialization() {
        List<SupportQueueDto> queues = queueService.getAllQueues(null, false);
        assertNotNull(queues);
        assertTrue(queues.size() >= 6, "Expected at least 6 standard queues from catalog");

        Optional<SupportQueueDto> generalIntake = queueService.getQueueById("QUEUE-GENERAL-INTAKE");
        assertTrue(generalIntake.isPresent());
        assertTrue(generalIntake.get().isDefault());
        assertTrue(generalIntake.get().isEnabled());
        assertEquals("GLOBAL", generalIntake.get().getScopeType());

        SupportQueueDto defaultQueue = queueService.getDefaultQueue();
        assertNotNull(defaultQueue);
        assertEquals("QUEUE-GENERAL-INTAKE", defaultQueue.getQueueId());
    }

    @Test
    @DisplayName("Should create queue with valid scoped metadata and enforce unique ID")
    void testCreateQueue() {
        CreateSupportQueueRequest req = new CreateSupportQueueRequest();
        req.setQueueId("QUEUE-TIER-3-DEV");
        req.setName("Tier 3 Engineering Escalations");
        req.setDescription("Direct escalation path to core development team");
        req.setScopeType("GLOBAL");
        req.setEnabled(true);
        req.setIsDefault(false);
        req.setSupportedCategories(List.of("BUG_DEFECT", "SYSTEM_OUTAGE"));

        SupportQueueDto created = queueService.createQueue(req, 100L);
        assertNotNull(created);
        assertEquals("QUEUE-TIER-3-DEV", created.getQueueId());
        assertEquals(1L, created.getVersion());

        // Duplicate ID should fail
        assertThrows(IllegalArgumentException.class, () -> queueService.createQueue(req, 100L));
    }

    @Test
    @DisplayName("Should validate companyId requirement for COMPANY scoped queues")
    void testCompanyScopedValidation() {
        CreateSupportQueueRequest req = new CreateSupportQueueRequest();
        req.setQueueId("QUEUE-TEST-COMP");
        req.setName("Company Queue");
        req.setScopeType("COMPANY");
        req.setCompanyId(null); // Missing companyId

        assertThrows(IllegalArgumentException.class, () -> queueService.createQueue(req, 100L));
    }

    @Test
    @DisplayName("Should manage queue members and prevent duplicate active membership")
    void testQueueMembershipLifecycle() {
        AddQueueMemberRequest req = new AddQueueMemberRequest();
        req.setUserId(205L);
        req.setUserEmail("david.agent@hyrrapp.com");
        req.setUserName("David Agent");
        req.setRole("SPECIALIST");

        QueueMembershipDto membership = queueService.addQueueMember("QUEUE-TECHNICAL-ESCALATIONS", req, 100L);
        assertNotNull(membership);
        assertTrue(membership.isActive());
        assertEquals("QUEUE-TECHNICAL-ESCALATIONS", membership.getQueueId());
        assertEquals(205L, membership.getUserId());

        assertTrue(queueService.isUserMemberOfQueue("QUEUE-TECHNICAL-ESCALATIONS", 205L));

        // Duplicate active membership should fail
        assertThrows(IllegalArgumentException.class, () -> queueService.addQueueMember("QUEUE-TECHNICAL-ESCALATIONS", req, 100L));

        // Remove membership
        queueService.removeQueueMember("QUEUE-TECHNICAL-ESCALATIONS", 205L, 100L);
        assertFalse(queueService.isUserMemberOfQueue("QUEUE-TECHNICAL-ESCALATIONS", 205L));
    }

    @Test
    @DisplayName("Should prevent disabling default queue without replacement")
    void testPreventDisablingDefaultQueue() {
        UpdateSupportQueueRequest req = new UpdateSupportQueueRequest();
        req.setEnabled(false);

        assertThrows(IllegalStateException.class, () ->
                queueService.updateQueue("QUEUE-GENERAL-INTAKE", req, 100L));

        assertThrows(IllegalStateException.class, () ->
                queueService.deleteOrDisableQueue("QUEUE-GENERAL-INTAKE", 100L));
    }

    @Test
    @DisplayName("Should filter queues by company scope isolating tenant queues")
    void testCompanyScopeFiltering() {
        List<SupportQueueDto> acmeQueues = queueService.getAllQueues("COMP-ACME-CORP", true);
        boolean hasAcmeQueue = acmeQueues.stream().anyMatch(q -> "QUEUE-ENTERPRISE-ACME".equals(q.getQueueId()));
        boolean hasGlobalQueue = acmeQueues.stream().anyMatch(q -> "QUEUE-GENERAL-INTAKE".equals(q.getQueueId()));
        assertTrue(hasAcmeQueue);
        assertTrue(hasGlobalQueue);

        List<SupportQueueDto> otherCompanyQueues = queueService.getAllQueues("COMP-OTHER-CORP", true);
        boolean hasAcmeInOther = otherCompanyQueues.stream().anyMatch(q -> "QUEUE-ENTERPRISE-ACME".equals(q.getQueueId()));
        assertFalse(hasAcmeInOther, "Other company should not see Acme Corp dedicated queue");
    }
}

