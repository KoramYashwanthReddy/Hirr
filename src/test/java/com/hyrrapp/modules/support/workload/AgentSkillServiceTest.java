package com.hyrrapp.modules.support.workload;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.workload.dto.AddAgentSkillRequest;
import com.hyrrapp.modules.support.workload.dto.AgentSkillDto;
import com.hyrrapp.modules.support.workload.dto.SupportSkillDto;
import com.hyrrapp.modules.support.workload.dto.VerifySkillRequest;
import com.hyrrapp.modules.support.workload.service.impl.AgentSkillServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentSkillServiceTest {

    private ObjectMapper objectMapper;
    private AgentSkillServiceImpl skillService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        skillService = new AgentSkillServiceImpl(objectMapper);
        skillService.init();
    }

    @Test
    @DisplayName("Loads global skills catalogue from catalog resource")
    void testLoadsSkillsCatalogue() {
        List<SupportSkillDto> skills = skillService.getAllSkills("GLOBAL");
        assertTrue(skills.size() >= 6);
        assertTrue(skills.stream().anyMatch(s -> "SKILL-BILLING-PAYMENTS".equals(s.getSkillCode())));
        assertTrue(skills.stream().anyMatch(s -> "SKILL-AUTH-SECURITY".equals(s.getSkillCode())));
        assertTrue(skills.stream().anyMatch(s -> "SKILL-API-INTEGRATIONS".equals(s.getSkillCode())));
        assertTrue(skills.stream().anyMatch(s -> "SKILL-DATABASE-PERF".equals(s.getSkillCode())));
        assertTrue(skills.stream().anyMatch(s -> "SKILL-VIP-ENTERPRISE".equals(s.getSkillCode())));
        assertTrue(skills.stream().anyMatch(s -> "SKILL-GENERAL-TRIAGE".equals(s.getSkillCode())));
    }

    @Test
    @DisplayName("Agent can propose a new skill which defaults to PROPOSED verification status")
    void testAgentAddSkill() {
        AddAgentSkillRequest req = new AddAgentSkillRequest("SKILL-DATABASE-PERF", "INTERMEDIATE");
        AgentSkillDto added = skillService.addAgentSkill(101L, req);

        assertNotNull(added);
        assertEquals("SKILL-DATABASE-PERF", added.getSkillCode());
        assertEquals("INTERMEDIATE", added.getProficiencyLevel());
        assertEquals("PROPOSED", added.getVerificationStatus());
        assertNull(added.getVerifiedByUserId());
    }

    @Test
    @DisplayName("Throws ResourceNotFoundException when proposing unknown skill code")
    void testAddUnknownSkillCodeThrows() {
        AddAgentSkillRequest req = new AddAgentSkillRequest("SKILL-NON-EXISTENT", "EXPERT");
        assertThrows(ResourceNotFoundException.class, () -> skillService.addAgentSkill(101L, req));
    }

    @Test
    @DisplayName("Supervisor can verify an agent's proposed skill")
    void testSupervisorVerifySkill() {
        // First agent proposes
        skillService.addAgentSkill(101L, new AddAgentSkillRequest("SKILL-API-INTEGRATIONS", "EXPERT"));

        // Supervisor verifies
        VerifySkillRequest verifyReq = new VerifySkillRequest("VERIFIED", "Confirmed through REST troubleshooting certifications");
        AgentSkillDto verified = skillService.verifyAgentSkill(101L, "SKILL-API-INTEGRATIONS", verifyReq, 103L);

        assertEquals("VERIFIED", verified.getVerificationStatus());
        assertEquals(103L, verified.getVerifiedByUserId());
        assertNotNull(verified.getVerifiedAt());
    }

    @Test
    @DisplayName("Supervisor can reject an unverified skill")
    void testSupervisorRejectSkill() {
        skillService.addAgentSkill(101L, new AddAgentSkillRequest("SKILL-DATABASE-PERF", "EXPERT"));

        VerifySkillRequest rejectReq = new VerifySkillRequest("REJECTED", "Requires advanced DBA track completion");
        AgentSkillDto rejected = skillService.verifyAgentSkill(101L, "SKILL-DATABASE-PERF", rejectReq, 103L);

        assertEquals("REJECTED", rejected.getVerificationStatus());
    }

    @Test
    @DisplayName("Throws BadRequestException for invalid verification status")
    void testInvalidVerificationStatusThrows() {
        assertThrows(BadRequestException.class, () ->
                skillService.verifyAgentSkill(101L, "SKILL-GENERAL-TRIAGE", new VerifySkillRequest("PENDING", "Invalid"), 103L));
    }

    @Test
    @DisplayName("Can remove skill from agent profile")
    void testRemoveAgentSkill() {
        skillService.removeAgentSkill(101L, "SKILL-BILLING-PAYMENTS");
        List<AgentSkillDto> remaining = skillService.getAgentSkills(101L);
        assertFalse(remaining.stream().anyMatch(s -> "SKILL-BILLING-PAYMENTS".equals(s.getSkillCode())));
    }
}

