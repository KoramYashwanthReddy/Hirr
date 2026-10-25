package com.hyrrapp.interview.controller;

import com.hyrrapp.interview.dto.InterviewResponse;
import com.hyrrapp.interview.service.InterviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/v1/interviews")
@RequiredArgsConstructor
public class InternalInterviewController {

    private final InterviewService interviewService;

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getInterviewInternal(@PathVariable Long id) {
        InterviewResponse response = interviewService.getInterviewInternal(id);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", response
        ));
    }

    @GetMapping("/application/{applicationId}")
    public ResponseEntity<Map<String, Object>> getInterviewsForApplication(@PathVariable Long applicationId) {
        List<InterviewResponse> responses = interviewService.getInterviewsForApplicationInternal(applicationId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", responses
        ));
    }
}
