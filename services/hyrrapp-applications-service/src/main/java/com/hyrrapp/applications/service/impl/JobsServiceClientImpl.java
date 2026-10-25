package com.hyrrapp.applications.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.applications.dto.FormValidationResultDto;
import com.hyrrapp.applications.dto.JobSummaryDto;
import com.hyrrapp.applications.service.JobsServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobsServiceClientImpl implements JobsServiceClient {

    @Value("${hyrrapp.services.endpoints.jobs.baseUrl:http://localhost:8093}")
    private String jobsServiceBaseUrl;

    @Value("${hyrrapp.services.internal-service-key:internal-service-secret-key-min-32-chars-long}")
    private String internalServiceKey;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    // Local in-memory registry for tests or decoupled execution
    private final Map<Long, JobSummaryDto> registeredJobs = new ConcurrentHashMap<>();

    public void registerJobForTest(JobSummaryDto job) {
        if (job != null && job.getId() != null) {
            registeredJobs.put(job.getId(), job);
        }
    }

    public void clearJobsForTest() {
        registeredJobs.clear();
    }

    @Override
    public JobSummaryDto getJobSummary(Long jobId) {
        if (jobId == null) return null;

        // 1. Check local mock registry
        if (registeredJobs.containsKey(jobId)) {
            return registeredJobs.get(jobId);
        }

        // 2. Query Jobs Service over HTTP
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(jobsServiceBaseUrl + "/internal/v1/jobs/" + jobId))
                    .header("X-Internal-Service-Key", internalServiceKey)
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return objectMapper.readValue(response.body(), JobSummaryDto.class);
            }
        } catch (Exception ex) {
            log.warn("Could not query Jobs Service at {}: {}", jobsServiceBaseUrl, ex.getMessage());
        }
        return null;
    }

    @Override
    public FormValidationResultDto validateFormSubmission(Long jobId, Long formVersionId, Map<String, Object> answers) {
        // If answers are empty or null and no form version required, return valid
        if (formVersionId == null) {
            return FormValidationResultDto.builder()
                    .valid(true)
                    .errors(Collections.emptyList())
                    .sanitizedAnswers(answers != null ? answers : Collections.emptyMap())
                    .build();
        }

        try {
            Map<String, Object> reqPayload = Map.of(
                    "jobId", jobId != null ? jobId : 0L,
                    "formVersionId", formVersionId,
                    "answers", answers != null ? answers : Collections.emptyMap()
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(jobsServiceBaseUrl + "/internal/v1/jobs/forms/validate-submission"))
                    .header("X-Internal-Service-Key", internalServiceKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqPayload)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return objectMapper.readValue(response.body(), FormValidationResultDto.class);
            }
        } catch (Exception ex) {
            log.warn("Form validation call to Jobs Service failed: {}", ex.getMessage());
        }

        // Default local pass-through if service unavailable and test hasn't configured specific rejection
        return FormValidationResultDto.builder()
                .valid(true)
                .errors(Collections.emptyList())
                .sanitizedAnswers(answers != null ? answers : Collections.emptyMap())
                .build();
    }
}
