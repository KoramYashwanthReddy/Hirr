package com.hyrrapp.modules.support.workload;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.workload.entity.AgentAvailabilityEntity;
import com.hyrrapp.modules.support.workload.entity.AgentAvailabilityHistoryEntity;
import com.hyrrapp.modules.support.workload.repository.AgentAvailabilityHistoryRepository;
import com.hyrrapp.modules.support.workload.repository.AgentAvailabilityRepository;
import com.hyrrapp.modules.support.workload.service.impl.AgentAvailabilityServiceImpl;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DataJpaTest
@ContextConfiguration(classes = AgentAvailabilityPersistenceJpaTest.JpaTestApplication.class)
class AgentAvailabilityPersistenceJpaTest {
    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {AgentAvailabilityEntity.class, AgentAvailabilityHistoryEntity.class})
    @EnableJpaRepositories(basePackageClasses = {AgentAvailabilityRepository.class, AgentAvailabilityHistoryRepository.class})
    static class JpaTestApplication { }

    @Autowired private AgentAvailabilityRepository availabilityRepository;
    @Autowired private AgentAvailabilityHistoryRepository historyRepository;
    @Autowired private EntityManager entityManager;
    private AgentAvailabilityServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AgentAvailabilityServiceImpl(new ObjectMapper(), mock(SupportTicketService.class),
                availabilityRepository, historyRepository);
        service.init();
    }

    @Test
    void livePresenceIsOptInAndAvailabilityChangesSurviveReloadWithHistory() {
        assertTrue(service.getAllAgentAvailabilities(null).isEmpty(), "Catalog examples must not be treated as live agents");
        assertEquals("OFFLINE", service.getAgentAvailability(901L).getStatus());

        service.updateMyAvailability(901L,
                new com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest("AVAILABLE", "Shift started"));
        entityManager.flush();
        entityManager.clear();

        AgentAvailabilityServiceImpl restarted = new AgentAvailabilityServiceImpl(new ObjectMapper(),
                mock(SupportTicketService.class), availabilityRepository, historyRepository);
        assertEquals("AVAILABLE", restarted.getAgentAvailability(901L).getStatus());
        assertEquals(1, availabilityRepository.count());
        assertEquals(1, historyRepository.count());
    }
}
