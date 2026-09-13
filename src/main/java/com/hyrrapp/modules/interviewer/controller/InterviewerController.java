package com.hyrrapp.modules.interviewer.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/interviewer")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
public class InterviewerController {

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInterviewerDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        long myInterviewsCount = interviewRepository.findAll().stream()
                .filter(i -> i.getInterviewer() != null && i.getInterviewer().getId().equals(currentUser.getId()))
                .count();

        long pendingEvaluations = interviewRepository.findAll().stream()
                .filter(i -> i.getInterviewer() != null && i.getInterviewer().getId().equals(currentUser.getId()) && i.getStatus() == InterviewStatus.SCHEDULED)
                .count();

        Map<String, Object> stats = new HashMap<>();
        stats.put("assignedInterviews", myInterviewsCount);
        stats.put("pendingEvaluations", pendingEvaluations);

        return ResponseEntity.ok(ApiResponse.success("Interviewer dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<PageResponse<Interview>>> getMyInterviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));
        Page<Interview> interviews = interviewRepository.findAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Assigned interviews retrieved successfully", PageResponse.of(interviews)));
    }

    @GetMapping("/interviews/{id}")
    public ResponseEntity<ApiResponse<Interview>> getInterviewDetails(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Interview details retrieved successfully", interview));
    }

    @PostMapping("/interviews/{id}/evaluation")
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> submitEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody InterviewEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);

        if (interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(id, currentUser.getId())) {
            throw new DuplicateResourceException("You have already submitted an evaluation for this interview");
        }

        double avgScore = (request.getTechnicalScore() + request.getCommunicationScore() + request.getProblemSolvingScore()) / 3.0;
        BigDecimal overallScore = BigDecimal.valueOf(avgScore).setScale(1, RoundingMode.HALF_UP);

        InterviewEvaluation evaluation = InterviewEvaluation.builder()
                .interview(interview)
                .interviewer(currentUser)
                .technicalScore(request.getTechnicalScore())
                .communicationScore(request.getCommunicationScore())
                .problemSolvingScore(request.getProblemSolvingScore())
                .overallScore(overallScore)
                .recommendation(request.getRecommendation())
                .feedback(request.getFeedback())
                .build();

        InterviewEvaluation saved = interviewEvaluationRepository.save(evaluation);

        // Mark interview status as COMPLETED
        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);

        InterviewEvaluationResponse response = InterviewEvaluationResponse.builder()
                .id(saved.getId())
                .interviewId(interview.getId())
                .interviewerId(currentUser.getId())
                .interviewerName(currentUser.getName())
                .technicalScore(saved.getTechnicalScore())
                .communicationScore(saved.getCommunicationScore())
                .problemSolvingScore(saved.getProblemSolvingScore())
                .overallScore(saved.getOverallScore())
                .recommendation(saved.getRecommendation())
                .feedback(saved.getFeedback())
                .submittedAt(saved.getSubmittedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluation submitted successfully", response));
    }

    @GetMapping("/interviews/{id}/evaluation")
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> getEvaluation(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);

        InterviewEvaluation evaluation = interviewEvaluationRepository.findByInterviewIdAndInterviewerId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for interview id: " + id));

        InterviewEvaluationResponse response = InterviewEvaluationResponse.builder()
                .id(evaluation.getId())
                .interviewId(interview.getId())
                .interviewerId(evaluation.getInterviewer().getId())
                .interviewerName(evaluation.getInterviewer().getName())
                .technicalScore(evaluation.getTechnicalScore())
                .communicationScore(evaluation.getCommunicationScore())
                .problemSolvingScore(evaluation.getProblemSolvingScore())
                .overallScore(evaluation.getOverallScore())
                .recommendation(evaluation.getRecommendation())
                .feedback(evaluation.getFeedback())
                .submittedAt(evaluation.getSubmittedAt())
                .updatedAt(evaluation.getUpdatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluation retrieved successfully", response));
    }

    private void verifyInterviewerAccess(Interview interview, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN ||
            currentUser.getRole() == Role.COMPANY_OWNER || currentUser.getRole() == Role.COMPANY_ADMIN ||
            currentUser.getRole() == Role.RECRUITER) {
            return;
        }

        if (interview.getInterviewer() == null || !interview.getInterviewer().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Access denied: You are not assigned as the interviewer for interview ID " + interview.getId());
        }
    }
}
