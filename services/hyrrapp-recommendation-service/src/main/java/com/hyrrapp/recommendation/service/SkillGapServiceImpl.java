package com.hyrrapp.recommendation.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.recommendation.dto.SkillGapAnalysisResponseDto;
import com.hyrrapp.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.recommendation.entity.UserLearningObjective;
import com.hyrrapp.recommendation.enums.LearningObjectiveStatus;
import com.hyrrapp.recommendation.enums.SkillPriority;
import com.hyrrapp.recommendation.repository.UserLearningObjectiveRepository;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SkillGapServiceImpl implements SkillGapService {

    private final UserLearningObjectiveRepository objectiveRepository;
    private final com.hyrrapp.recommendation.repository.CandidateSkillRepository candidateSkillRepository;

    @Override
    @Transactional(readOnly = true)
    public SkillGapAnalysisResponseDto analyzeSkillGap(RecommendationPrincipal principal, String targetRole) {
        String role = targetRole != null && !targetRole.isBlank() ? targetRole : "Senior Software Engineer";

        List<com.hyrrapp.recommendation.entity.CandidateSkill> storedSkills =
                candidateSkillRepository.findByCandidateIdOrderByPrimaryDescSkillNameAsc(principal.getId());

        List<String> currentSkills = !storedSkills.isEmpty()
                ? storedSkills.stream().map(com.hyrrapp.recommendation.entity.CandidateSkill::getSkillName).collect(Collectors.toList())
                : List.of("Java", "Spring Boot", "SQL", "Git", "REST APIs");

        List<String> missingCritical = List.of("Kubernetes", "Apache Kafka", "Docker", "Distributed Systems");
        List<String> recommendedNext = List.of("Kubernetes", "Apache Kafka");

        return SkillGapAnalysisResponseDto.builder()
                .userId(principal.getId())
                .targetRole(role)
                .careerReadinessScore(78.5)
                .readinessLevel("ADVANCING")
                .currentSkills(currentSkills)
                .missingCriticalSkills(missingCritical)
                .recommendedNextSkills(recommendedNext)
                .keyStrengths(List.of("Strong enterprise Java foundation", "Production Spring Boot design"))
                .advice("Focusing on Kubernetes and Kafka will bridge your target seniority gap.")
                .build();
    }

    @Override
    public List<String> getPrioritizedSkillRecommendations(RecommendationPrincipal principal, String targetRole, int limit) {
        List<String> recommended = List.of("Kubernetes", "Apache Kafka", "Docker", "Distributed Systems", "AWS");
        return recommended.stream().limit(Math.max(1, limit)).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserLearningObjectiveDto> getUserLearningObjectives(RecommendationPrincipal principal) {
        return objectiveRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserLearningObjectiveDto createLearningObjective(RecommendationPrincipal principal, UserLearningObjectiveDto request) {
        Long userId = principal.getId();
        UserLearningObjective entity = UserLearningObjective.builder()
                .userId(userId)
                .skillId(request.getSkillId())
                .skillName(request.getSkillName())
                .targetRole(request.getTargetRole())
                .status(request.getStatus() != null ? request.getStatus() : LearningObjectiveStatus.PLANNED)
                .priority(request.getPriority() != null ? request.getPriority() : SkillPriority.HIGH)
                .notes(request.getNotes())
                .targetCompletionDate(request.getTargetCompletionDate())
                .build();

        UserLearningObjective saved = objectiveRepository.save(entity);
        return toDto(saved);
    }

    @Override
    @Transactional
    public UserLearningObjectiveDto updateLearningObjective(RecommendationPrincipal principal, Long id, UserLearningObjectiveDto request) {
        UserLearningObjective entity = objectiveRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Learning objective not found with id: " + id));

        if (request.getSkillName() != null) entity.setSkillName(request.getSkillName());
        if (request.getTargetRole() != null) entity.setTargetRole(request.getTargetRole());
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        if (request.getPriority() != null) entity.setPriority(request.getPriority());
        if (request.getNotes() != null) entity.setNotes(request.getNotes());
        if (request.getTargetCompletionDate() != null) entity.setTargetCompletionDate(request.getTargetCompletionDate());

        UserLearningObjective saved = objectiveRepository.save(entity);
        return toDto(saved);
    }

    @Override
    @Transactional
    public void deleteLearningObjective(RecommendationPrincipal principal, Long id) {
        objectiveRepository.deleteByIdAndUserId(id, principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.recommendation.dto.LearningProgressSummaryDto getLearningProgress(RecommendationPrincipal principal) {
        List<UserLearningObjective> objectives = objectiveRepository.findByUserIdOrderByCreatedAtDesc(principal.getId());
        long total = objectives.size();
        long planned = objectives.stream().filter(o -> o.getStatus() == LearningObjectiveStatus.PLANNED).count();
        long inProgress = objectives.stream().filter(o -> o.getStatus() == LearningObjectiveStatus.IN_PROGRESS).count();
        long completed = objectives.stream().filter(o -> o.getStatus() == LearningObjectiveStatus.COMPLETED).count();
        long dismissed = objectives.stream().filter(o -> o.getStatus() == LearningObjectiveStatus.DISMISSED).count();

        double completionRate = total > 0
                ? Math.round(((double) completed / total) * 1000.0) / 10.0
                : 0.0;

        return com.hyrrapp.recommendation.dto.LearningProgressSummaryDto.builder()
                .totalObjectives(total)
                .plannedCount(planned)
                .inProgressCount(inProgress)
                .completedCount(completed)
                .dismissedCount(dismissed)
                .completionRate(completionRate)
                .build();
    }

    private UserLearningObjectiveDto toDto(UserLearningObjective entity) {
        return UserLearningObjectiveDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .skillId(entity.getSkillId())
                .skillName(entity.getSkillName())
                .targetRole(entity.getTargetRole())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .notes(entity.getNotes())
                .targetCompletionDate(entity.getTargetCompletionDate())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
