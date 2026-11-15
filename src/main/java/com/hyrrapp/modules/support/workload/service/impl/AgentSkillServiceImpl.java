package com.hyrrapp.modules.support.workload.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.workload.dto.AddAgentSkillRequest;
import com.hyrrapp.modules.support.workload.dto.AgentSkillDto;
import com.hyrrapp.modules.support.workload.dto.SupportSkillDto;
import com.hyrrapp.modules.support.workload.dto.VerifySkillRequest;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class AgentSkillServiceImpl implements AgentSkillService {

    private static final Logger log = LoggerFactory.getLogger(AgentSkillServiceImpl.class);

    private final ObjectMapper objectMapper;

    private final Map<String, SupportSkillDto> skillsByCode = new ConcurrentHashMap<>();
    private final Map<Long, List<AgentSkillDto>> skillsByAgent = new ConcurrentHashMap<>();
    private final AtomicLong skillIdSeq = new AtomicLong(100);

    public AgentSkillServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-workload-availability-skills-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("skillsCatalogue")) {
                        for (JsonNode s : root.get("skillsCatalogue")) {
                            SupportSkillDto dto = new SupportSkillDto(
                                    s.get("id").asLong(),
                                    s.get("skillCode").asText(),
                                    s.get("skillName").asText(),
                                    s.has("description") ? s.get("description").asText() : "",
                                    s.has("companyScope") ? s.get("companyScope").asText() : "GLOBAL",
                                    s.has("active") ? s.get("active").asBoolean() : true
                            );
                            skillsByCode.put(dto.getSkillCode(), dto);
                        }
                    }

                    if (root.has("initialAgentProfiles")) {
                        for (JsonNode profile : root.get("initialAgentProfiles")) {
                            Long userId = profile.get("userId").asLong();
                            if (profile.has("skills")) {
                                List<AgentSkillDto> agentSkills = new ArrayList<>();
                                for (JsonNode sk : profile.get("skills")) {
                                    String code = sk.get("skillCode").asText();
                                    String prof = sk.has("proficiencyLevel") ? sk.get("proficiencyLevel").asText() : "INTERMEDIATE";
                                    String verStatus = sk.has("verificationStatus") ? sk.get("verificationStatus").asText() : "VERIFIED";

                                    SupportSkillDto base = skillsByCode.get(code);
                                    String name = base != null ? base.getSkillName() : code;
                                    String desc = base != null ? base.getDescription() : "";

                                    AgentSkillDto asDto = new AgentSkillDto(
                                            skillIdSeq.incrementAndGet(),
                                            userId,
                                            code,
                                            name,
                                            desc,
                                            prof,
                                            verStatus,
                                            103L, // verified by manager David
                                            Instant.now(),
                                            Instant.now()
                                    );
                                    agentSkills.add(asDto);
                                }
                                skillsByAgent.put(userId, agentSkills);
                            }
                        }
                    }
                }
            }
            log.info("Initialized AgentSkillService with {} global skills and agent skill profiles", skillsByCode.size());
        } catch (Exception e) {
            log.error("Failed to load skills catalog", e);
        }
    }

    @Override
    public List<SupportSkillDto> getAllSkills(String companyScope) {
        return skillsByCode.values().stream()
                .filter(SupportSkillDto::isActive)
                .filter(s -> {
                    if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                        return true;
                    }
                    return "GLOBAL".equalsIgnoreCase(s.getCompanyScope()) || companyScope.equalsIgnoreCase(s.getCompanyScope());
                })
                .sorted(Comparator.comparing(SupportSkillDto::getSkillName))
                .collect(Collectors.toList());
    }

    @Override
    public List<AgentSkillDto> getAgentSkills(Long agentUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        return skillsByAgent.getOrDefault(agentUserId, Collections.emptyList());
    }

    @Override
    public synchronized AgentSkillDto addAgentSkill(Long agentUserId, AddAgentSkillRequest request) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        if (request == null || request.getSkillCode() == null || request.getSkillCode().isBlank()) {
            throw new BadRequestException("Skill code is required");
        }

        String code = request.getSkillCode().trim().toUpperCase();
        SupportSkillDto base = skillsByCode.get(code);
        if (base == null) {
            throw new ResourceNotFoundException("SupportSkill", "skillCode", code);
        }

        String prof = request.getProficiencyLevel() != null && !request.getProficiencyLevel().isBlank()
                ? request.getProficiencyLevel().trim().toUpperCase() : "INTERMEDIATE";

        List<AgentSkillDto> list = skillsByAgent.computeIfAbsent(agentUserId, k -> new ArrayList<>());
        for (AgentSkillDto existing : list) {
            if (existing.getSkillCode().equalsIgnoreCase(code)) {
                existing.setProficiencyLevel(prof);
                existing.setVerificationStatus("PROPOSED"); // Re-submitting resets to PROPOSED
                existing.setVerifiedByUserId(null);
                existing.setVerifiedAt(null);
                return existing;
            }
        }

        AgentSkillDto newSkill = new AgentSkillDto(
                skillIdSeq.incrementAndGet(),
                agentUserId,
                code,
                base.getSkillName(),
                base.getDescription(),
                prof,
                "PROPOSED",
                null,
                null,
                Instant.now()
        );
        list.add(newSkill);
        return newSkill;
    }

    @Override
    public synchronized AgentSkillDto verifyAgentSkill(Long agentUserId, String skillCode, VerifySkillRequest request, Long managerUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        if (skillCode == null || skillCode.isBlank()) {
            throw new BadRequestException("Skill code is required");
        }
        if (request == null || request.getVerificationStatus() == null || request.getVerificationStatus().isBlank()) {
            throw new BadRequestException("Verification status is required");
        }

        String status = request.getVerificationStatus().trim().toUpperCase();
        if (!"VERIFIED".equals(status) && !"REJECTED".equals(status)) {
            throw new BadRequestException("Verification status must be VERIFIED or REJECTED");
        }

        List<AgentSkillDto> list = skillsByAgent.get(agentUserId);
        if (list == null || list.isEmpty()) {
            throw new ResourceNotFoundException("AgentSkill", "agentUserId", agentUserId);
        }

        for (AgentSkillDto skill : list) {
            if (skill.getSkillCode().equalsIgnoreCase(skillCode.trim())) {
                skill.setVerificationStatus(status);
                skill.setVerifiedByUserId(managerUserId);
                skill.setVerifiedAt(Instant.now());
                return skill;
            }
        }

        throw new ResourceNotFoundException("AgentSkill", "skillCode", skillCode);
    }

    @Override
    public synchronized void removeAgentSkill(Long agentUserId, String skillCode) {
        if (agentUserId == null || skillCode == null) return;
        List<AgentSkillDto> list = skillsByAgent.get(agentUserId);
        if (list != null) {
            list.removeIf(s -> s.getSkillCode().equalsIgnoreCase(skillCode.trim()));
        }
    }
}

