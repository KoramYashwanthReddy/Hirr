package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.recommendation.dto.CandidateSkillCreateRequest;
import com.hyrrapp.recommendation.dto.CandidateSkillDto;
import com.hyrrapp.recommendation.dto.CandidateSkillUpdateRequest;
import com.hyrrapp.recommendation.entity.CandidateSkill;
import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import com.hyrrapp.recommendation.enums.SkillVerificationStatus;
import com.hyrrapp.recommendation.repository.CandidateSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CandidateSkillInventoryService {

    private final CandidateSkillRepository skillRepository;
    private final CandidateSkillNormalizationService normalizationService;

    @Transactional(readOnly = true)
    public List<CandidateSkillDto> getCandidateSkills(Long candidateId) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID cannot be null");
        }
        return skillRepository.findByCandidateIdOrderByPrimaryDescSkillNameAsc(candidateId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public CandidateSkillDto addSkill(Long candidateId, CandidateSkillCreateRequest request) {
        if (candidateId == null) {
            throw new IllegalArgumentException("Candidate ID cannot be null");
        }
        if (request == null || request.getSkillName() == null || request.getSkillName().isBlank()) {
            throw new IllegalArgumentException("Skill name is mandatory");
        }

        String rawName = request.getSkillName().trim();
        String normalized = normalizationService.normalize(rawName);
        String canonicalDisplay = normalizationService.toCanonicalDisplayName(rawName);

        if (skillRepository.existsByCandidateIdAndNormalizedName(candidateId, normalized)) {
            throw new IllegalArgumentException("Skill '" + canonicalDisplay + "' is already recorded in candidate inventory");
        }

        SkillCategory category = request.getCategory() != null
                ? request.getCategory()
                : normalizationService.inferCategory(rawName);

        SkillProficiencyLevel proficiency = request.getProficiencyLevel() != null
                ? request.getProficiencyLevel()
                : SkillProficiencyLevel.INTERMEDIATE;

        SkillVerificationStatus verification = (request.getEvidenceSource() != null && !request.getEvidenceSource().isBlank())
                ? SkillVerificationStatus.EVIDENCE_SUPPORTED
                : SkillVerificationStatus.DECLARED;

        CandidateSkill entity = CandidateSkill.builder()
                .candidateId(candidateId)
                .skillName(canonicalDisplay)
                .normalizedName(normalized)
                .category(category)
                .proficiencyLevel(proficiency)
                .yearsOfExperience(request.getYearsOfExperience() != null ? request.getYearsOfExperience() : 1.0)
                .primary(request.isPrimary())
                .verificationStatus(verification)
                .evidenceSource(request.getEvidenceSource())
                .lastUsedYear(request.getLastUsedYear())
                .build();

        CandidateSkill saved = skillRepository.save(entity);
        log.info("Recorded skill '{}' (norm: '{}') for candidate #{} with status {}",
                saved.getSkillName(), saved.getNormalizedName(), candidateId, saved.getVerificationStatus());
        return toDto(saved);
    }

    @Transactional
    public CandidateSkillDto updateSkill(Long candidateId, Long skillId, CandidateSkillUpdateRequest request) {
        if (candidateId == null || skillId == null) {
            throw new IllegalArgumentException("Candidate ID and Skill ID cannot be null");
        }
        CandidateSkill entity = skillRepository.findByIdAndCandidateId(skillId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("CandidateSkill", "id", skillId));

        if (request.getCategory() != null) entity.setCategory(request.getCategory());
        if (request.getProficiencyLevel() != null) entity.setProficiencyLevel(request.getProficiencyLevel());
        if (request.getYearsOfExperience() != null) entity.setYearsOfExperience(request.getYearsOfExperience());
        if (request.getPrimary() != null) entity.setPrimary(request.getPrimary());
        if (request.getEvidenceSource() != null) {
            entity.setEvidenceSource(request.getEvidenceSource());
            if (!request.getEvidenceSource().isBlank() && entity.getVerificationStatus() == SkillVerificationStatus.DECLARED) {
                entity.setVerificationStatus(SkillVerificationStatus.EVIDENCE_SUPPORTED);
            }
        }
        if (request.getLastUsedYear() != null) entity.setLastUsedYear(request.getLastUsedYear());

        CandidateSkill updated = skillRepository.save(entity);
        log.info("Updated skill #{} for candidate #{}", skillId, candidateId);
        return toDto(updated);
    }

    @Transactional
    public void deleteSkill(Long candidateId, Long skillId) {
        if (candidateId == null || skillId == null) {
            throw new IllegalArgumentException("Candidate ID and Skill ID cannot be null");
        }
        if (!skillRepository.findByIdAndCandidateId(skillId, candidateId).isPresent()) {
            throw new ResourceNotFoundException("CandidateSkill", "id", skillId);
        }
        skillRepository.deleteByIdAndCandidateId(skillId, candidateId);
        log.info("Removed skill #{} for candidate #{}", skillId, candidateId);
    }

    public CandidateSkillDto toDto(CandidateSkill entity) {
        return CandidateSkillDto.builder()
                .id(entity.getId())
                .candidateId(entity.getCandidateId())
                .skillName(entity.getSkillName())
                .normalizedName(entity.getNormalizedName())
                .category(entity.getCategory())
                .proficiencyLevel(entity.getProficiencyLevel())
                .yearsOfExperience(entity.getYearsOfExperience())
                .primary(entity.isPrimary())
                .verificationStatus(entity.getVerificationStatus())
                .evidenceSource(entity.getEvidenceSource())
                .lastUsedYear(entity.getLastUsedYear())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
